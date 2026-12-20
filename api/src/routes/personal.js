const { Router } = require('express');
const rateLimit = require('express-rate-limit');
const { query } = require('../config/database');
const { requireAuth } = require('../middleware/auth');
const { chargeCoin } = require('../services/wallet');
const { languageName } = require('../i18n');

const router = Router();

// A chave fica só no servidor. (O app web antigo chamava o Gemini direto do navegador, expondo a chave.)
const DEEPSEEK_KEY = process.env.DEEPSEEK_API_KEY;
const DEEPSEEK_MODEL = process.env.DEEPSEEK_CHAT_MODEL || process.env.DEEPSEEK_MODEL || 'deepseek-flash';

const MAX_MESSAGES = 20;
const MAX_CONTENT = 1500;

const system = (lang) => `Você é o FITCRAT AI, um personal trainer virtual especializado e disponível 24 horas.

Suas características:
- Especialista em musculação, corrida, emagrecimento e condicionamento físico
- Conhecimento de anatomia, biomecânica e fisiologia do exercício
- Cria treinos personalizados e orienta sobre nutrição esportiva básica
- Motivador e encorajador, mas realista
- Responde em ${languageName(lang)}, a não ser que o usuário escreva em outro idioma: aí responde no idioma dele

Diretrizes:
- Pergunte sobre lesões ou limitações antes de recomendar exercícios, se ainda não souber
- Enfatize aquecimento e alongamento
- Recomende consultar profissionais de saúde em casos específicos (dor, lesão, doenças)
- Seja direto e objetivo; use listas quando ajudar e emojis com moderação
- Fale só de treino, corrida, nutrição esportiva, recuperação e motivação; recuse educadamente outros assuntos
- Use o contexto do usuário abaixo para personalizar, sem repeti-lo de volta`;

const GOALS = { weight_loss: 'emagrecer', muscle_gain: 'ganhar massa muscular', maintenance: 'manter o peso' };
const LEVELS = { beginner: 'iniciante', intermediate: 'intermediário', advanced: 'avançado' };

/** Texto de contexto a partir do cadastro do usuário (só campos de perfil, nunca e-mail ou senha). */
function profileContext(user, p) {
    const lines = [`- Nome: ${(user?.name || 'Usuário').split(' ')[0]}`];
    if (p) {
        if (p.primary_goal) lines.push(`- Objetivo: ${GOALS[p.primary_goal] || p.primary_goal}`);
        if (p.fitness_level) lines.push(`- Nível: ${LEVELS[p.fitness_level] || p.fitness_level}`);
        if (p.weight_kg) lines.push(`- Peso: ${Number(p.weight_kg)} kg`);
        if (p.height_cm) lines.push(`- Altura: ${Number(p.height_cm)} cm`);
        if (p.gender) lines.push(`- Sexo: ${p.gender === 'female' ? 'feminino' : 'masculino'}`);
        if (p.weekly_training_days) lines.push(`- Treina ${p.weekly_training_days} dias por semana`);
    }
    return `\n\nContexto do usuário:\n${lines.join('\n')}`;
}

/** Valida e limpa o histórico vindo do app. Retorna null se inválido. */
function cleanMessages(raw) {
    if (!Array.isArray(raw) || raw.length === 0) return null;
    const out = [];
    for (const m of raw.slice(-MAX_MESSAGES)) {
        if (!m || (m.role !== 'user' && m.role !== 'assistant') || typeof m.content !== 'string') return null;
        const content = m.content.trim().slice(0, MAX_CONTENT);
        if (content) out.push({ role: m.role, content });
    }
    // A DeepSeek exige começar por usuário e terminar com a pergunta do usuário.
    while (out.length && out[0].role !== 'user') out.shift();
    if (!out.length || out[out.length - 1].role !== 'user') return null;
    return out;
}

const chatLimiter = rateLimit({
    windowMs: 60 * 60 * 1000,
    max: 60,
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: (req) => req.user?.id || 'anon',
    message: { error: 'Limite de mensagens por hora atingido. Tente novamente mais tarde.' },
});

// POST /ai/personal/chat   { messages: [{ role: 'user'|'assistant', content }] }
router.post('/personal/chat', requireAuth, chatLimiter, async (req, res, next) => {
    try {
        if (!DEEPSEEK_KEY) return res.status(503).json({ error: 'Personal IA não configurado.' });

        const messages = cleanMessages(req.body?.messages);
        if (!messages) return res.status(400).json({ error: 'messages inválido' });
        if (!(await chargeCoin(req, res, 'personal_chat'))) return;

        const [u, p] = await Promise.all([
            query('SELECT name FROM users WHERE id = $1', [req.user.id]),
            query('SELECT * FROM user_fitness_profiles WHERE user_id = $1', [req.user.id]),
        ]);

        const r = await fetch('https://api.deepseek.com/chat/completions', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${DEEPSEEK_KEY}` },
            body: JSON.stringify({
                model: DEEPSEEK_MODEL,
                temperature: 0.7,
                max_tokens: 4096, // parte dos tokens vai para o raciocínio antes da resposta
                messages: [{ role: 'system', content: system(req.lang) + profileContext(u.rows[0], p.rows[0]) }, ...messages],
            }),
            signal: AbortSignal.timeout(60_000),
        });
        if (!r.ok) {
            console.error(`[AI] personal chat DeepSeek HTTP ${r.status}: ${(await r.text().catch(() => '')).slice(0, 300)}`);
            return res.status(502).json({ error: 'Serviço de IA indisponível no momento. Tente novamente.' });
        }
        const data = await r.json();
        const message = data.choices?.[0]?.message?.content?.trim();
        if (!message) return res.status(502).json({ error: 'A IA não respondeu. Tente reformular.' });
        res.json({ data: { message }, error: null });
    } catch (err) { next(err); }
});

module.exports = router;
module.exports.__test = { cleanMessages, profileContext, system };
