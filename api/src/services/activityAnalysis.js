/**
 * Página da atividade: conquistas (posição de cada melhor esforço entre as atividades
 * do atleta até aquele dia, como no Strava) e a análise do Crati (DeepSeek).
 */
const { query } = require('../config/database');
const { EFFORTS, kmSplits } = require('./bestEfforts');
const { languageName } = require('../i18n');

const DEEPSEEK_KEY = process.env.DEEPSEEK_API_KEY;
const DEEPSEEK_MODEL = process.env.DEEPSEEK_CHAT_MODEL || process.env.DEEPSEEK_MODEL || 'deepseek-flash';

const EFFORT_LABELS = {
    M400: '400 m', K1: '1 km', Mile: '1 milha', K5: '5 km', K10: '10 km', Half: 'meia maratona', Marathon: 'maratona',
};
const TYPE_LABELS = { running: 'corrida', walking: 'caminhada', cycling: 'pedalada' };

/**
 * Posição de cada esforço desta atividade entre as do mesmo atleta e tipo feitas até ela.
 * Retorna só as 3 primeiras posições: [{ effort, sec, rank }], na ordem das distâncias.
 */
async function achievements(act) {
    const efforts = act.best_efforts || {};
    const keys = Object.keys(EFFORTS).filter((k) => Number.isFinite(Number(efforts[k])));
    if (keys.length === 0) return [];
    const r = await query(
        `SELECT k.key, 1 + COUNT(o.id) AS rank
         FROM jsonb_each_text($1::jsonb) k
         LEFT JOIN activities o
           ON o.user_id = $2 AND o.type = $3 AND o.id <> $4 AND o.created_at < $5
          AND o.best_efforts ? k.key AND (o.best_efforts->>k.key)::numeric < k.value::numeric
         GROUP BY k.key`,
        [JSON.stringify(Object.fromEntries(keys.map((k) => [k, Number(efforts[k])]))), act.user_id, act.type, act.id, act.created_at]
    );
    const rank = Object.fromEntries(r.rows.map((x) => [x.key, Number(x.rank)]));
    return keys
        .map((k) => ({ effort: k, sec: Number(efforts[k]), rank: rank[k] ?? 1 }))
        .filter((a) => a.rank <= 3);
}

function fmtTime(sec) {
    const s = Math.round(sec);
    const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), r = s % 60;
    return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${String(r).padStart(2, '0')}` : `${m}:${String(r).padStart(2, '0')}`;
}

/** Texto com os números da atividade e o histórico recente, para a IA. Sem dados pessoais além do primeiro nome. */
async function buildContext(act, achievementsList) {
    const km = Number(act.distance_km) || 0;
    const dur = Number(act.duration_seconds) || 0;
    const lines = [
        `Tipo: ${TYPE_LABELS[act.type] || act.type}`,
        `Distância: ${km.toFixed(2)} km`,
        `Tempo: ${fmtTime(dur)}`,
    ];
    if (km > 0 && dur > 0 && act.type !== 'cycling') lines.push(`Ritmo médio: ${fmtTime(dur / km)}/km`);
    if (km > 0 && dur > 0 && act.type === 'cycling') lines.push(`Velocidade média: ${(km / (dur / 3600)).toFixed(1)} km/h`);
    if (Number(act.elevation_gain_m) > 0) lines.push(`Subida acumulada: ${Math.round(act.elevation_gain_m)} m`);
    if (act.calories) lines.push(`Calorias: ${act.calories} kcal`);
    if (act.effort_level) lines.push(`Esforço percebido (1-10): ${act.effort_level}`);

    const splits = kmSplits(act.route_data);
    if (splits.length > 1) {
        lines.push('Parciais: ' + splits.map((s, i) =>
            s.m === 1000 ? `km ${i + 1} ${fmtTime(s.sec)}` : `final ${s.m} m em ${fmtTime(s.sec)}`).join('; '));
    }
    for (const a of achievementsList) {
        lines.push(`Conquista: ${a.rank === 1 ? 'recorde pessoal' : `${a.rank}º melhor tempo`} em ${EFFORT_LABELS[a.effort]} (${fmtTime(a.sec)})`);
    }

    const prev = await query(
        `SELECT distance_km, duration_seconds FROM activities
         WHERE user_id = $1 AND type = $2 AND id <> $3 AND created_at < $4 AND created_at > $4::timestamptz - interval '42 days'
         ORDER BY created_at DESC LIMIT 20`,
        [act.user_id, act.type, act.id, act.created_at]
    );
    if (prev.rows.length) {
        const totKm = prev.rows.reduce((s, x) => s + (Number(x.distance_km) || 0), 0);
        const totSec = prev.rows.reduce((s, x) => s + (Number(x.duration_seconds) || 0), 0);
        lines.push(`Nas 6 semanas anteriores: ${prev.rows.length} atividades, ${totKm.toFixed(1)} km no total` +
            (totKm > 0 && act.type !== 'cycling' ? `, ritmo médio ${fmtTime(totSec / totKm)}/km` : ''));
    } else {
        lines.push('Nas 6 semanas anteriores: nenhuma atividade desse tipo registrada');
    }
    return lines.join('\n');
}

const system = (lang) => `Você é o Crati, o treinador virtual do app FitCrat. Analise UMA atividade do atleta.
Responda em ${languageName(lang)}, em até 120 palavras, em 3 partes curtas separadas por linha em branco:
1) O que foi bom nesta atividade (cite números reais: ritmo, parciais, conquistas).
2) O que observar (ex.: ritmo que caiu no fim, saída rápida demais, volume em relação às semanas anteriores).
3) Uma dica prática para o próximo treino.
Use só os dados fornecidos; não invente números. Tom motivador e direto, no máximo 2 emojis.
Se a atividade for muito curta (menos de 1 km), diga isso com leveza e sugira uma meta simples.
Não dê diagnóstico médico.`;

/** Gera a análise (pode lançar Error com .status). */
async function generateAnalysis(act, achievementsList, firstName, lang) {
    if (!DEEPSEEK_KEY) { const e = new Error('Análise do Crati não configurada.'); e.status = 503; throw e; }
    const ctx = await buildContext(act, achievementsList);
    const r = await fetch('https://api.deepseek.com/chat/completions', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${DEEPSEEK_KEY}` },
        body: JSON.stringify({
            model: DEEPSEEK_MODEL,
            temperature: 0.6,
            max_tokens: 2048,
            messages: [
                { role: 'system', content: system(lang) },
                { role: 'user', content: `Atleta: ${firstName || 'atleta'}\n${ctx}` },
            ],
        }),
        signal: AbortSignal.timeout(60_000),
    });
    if (!r.ok) {
        console.error(`[AI] analise atividade DeepSeek HTTP ${r.status}: ${(await r.text().catch(() => '')).slice(0, 300)}`);
        const e = new Error('Serviço de IA indisponível no momento. Tente novamente.'); e.status = 502; throw e;
    }
    const data = await r.json();
    const text = data.choices?.[0]?.message?.content?.trim();
    if (!text) { const e = new Error('A IA não respondeu. Tente de novo.'); e.status = 502; throw e; }
    return text.slice(0, 2000);
}

/**
 * Selos do feed: troca o best_efforts de cada item pelas conquistas (RP/2º/3º) daquela
 * atividade. Uma consulta por item que tem esforços (as páginas têm até ~30 itens).
 */
async function attachAchievements(rows) {
    await Promise.all(rows.map(async (row) => {
        const efforts = row.best_efforts || {};
        row.achievements = Object.keys(efforts).length ? await achievements(row).catch(() => []) : [];
        delete row.best_efforts;
    }));
    return rows;
}

module.exports = { achievements, attachAchievements, buildContext, generateAnalysis, fmtTime };
