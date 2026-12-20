/**
 * Idioma da pessoa no servidor. O app manda o idioma em uso no cabeçalho X-App-Language (pt, en, es).
 * Sem o cabeçalho (app antigo, site, painel), nada muda: req.lang fica null e as respostas saem como sempre.
 */
const MESSAGES = require('./messages');
const EXERCISES = require('./exercises.json'); // { "nome em português": [inglês, espanhol] }
const FOODS = require('./foods.json');         // { names: { pt: espanhol }, servings: { pt: [inglês, espanhol] } }

const LANGS = ['pt', 'en', 'es'];
/** Nome do idioma usado nas instruções da IA. */
const LANG_NAMES = { pt: 'português brasileiro', en: 'inglês', es: 'espanhol latino-americano neutro' };

// Mensagens com parte variável viram um padrão: "até 5 moedas" encontra "até {0} moedas".
const escape = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const PATTERNS = Object.keys(MESSAGES).filter((k) => k.includes('{0}')).map((k) => ({
    re: new RegExp(`^${k.split('{0}').map(escape).join('(.+?)')}$`), texts: MESSAGES[k],
}));

function message(text, lang) {
    const i = LANGS.indexOf(lang);
    if (i < 0 || typeof text !== 'string') return text;
    if (Object.hasOwn(MESSAGES, text)) return MESSAGES[text][i];
    for (const p of PATTERNS) {
        const m = text.match(p.re);
        if (m) return p.texts[i].replace('{0}', () => m[1]);
    }
    return text;
}

/** Descobre o idioma e traduz o campo "error" de qualquer resposta. Vem antes das rotas e dos limites de uso. */
function language(req, res, next) {
    const raw = String(req.headers['x-app-language'] || '').slice(0, 2).toLowerCase();
    req.lang = LANGS.includes(raw) ? raw : raw ? 'en' : null;
    if (req.lang) {
        const json = res.json.bind(res);
        res.json = (body) => json(body && typeof body.error === 'string' ? { ...body, error: message(body.error, req.lang) } : body);
    }
    next();
}

// ---- exercícios ----
const MUSCLES = {
    abdomen: ['Abdômen', 'Abs', 'Abdomen'],
    alongamentos: ['Alongamentos', 'Stretching', 'Estiramientos'],
    antebraco: ['Antebraço', 'Forearms', 'Antebrazo'],
    biceps: ['Bíceps', 'Biceps', 'Bíceps'],
    cardio: ['Cardio', 'Cardio', 'Cardio'],
    costas: ['Costas', 'Back', 'Espalda'],
    eretores: ['Eretores da Espinha', 'Spinal Erectors', 'Erectores de la columna'],
    gluteos: ['Glúteos', 'Glutes', 'Glúteos'],
    membros_inf: ['Membros Inferiores', 'Lower Body', 'Tren inferior'],
    ombros: ['Ombros', 'Shoulders', 'Hombros'],
    panturrilhas: ['Panturrilhas', 'Calves', 'Pantorrillas'],
    peitoral: ['Peitoral', 'Chest', 'Pecho'],
    pernas: ['Pernas', 'Legs', 'Piernas'],
    trapezio: ['Trapézio', 'Traps', 'Trapecio'],
    triceps: ['Tríceps', 'Triceps', 'Tríceps'],
};
const EQUIPMENT = {
    'vários': ['Vários', 'Various', 'Varios'],
    maquina: ['Máquina', 'Machine', 'Máquina'],
    halteres: ['Halteres', 'Dumbbells', 'Mancuernas'],
    banco: ['Banco', 'Bench', 'Banco'],
    corpo: ['Peso do corpo', 'Bodyweight', 'Peso corporal'],
    cabo: ['Cabo', 'Cable', 'Cable'],
    barra: ['Barra', 'Barbell', 'Barra'],
};
const DIFFICULTY = {
    iniciante: ['Iniciante', 'Beginner', 'Principiante'],
    intermediario: ['Intermediário', 'Intermediate', 'Intermedio'],
    avancado: ['Avançado', 'Advanced', 'Avanzado'],
};
const pick = (table, key, i) => (Object.hasOwn(table, key ?? '') ? table[key][i] : key);

function exerciseName(name, lang) {
    if (lang !== 'en' && lang !== 'es') return name;
    const t = Object.hasOwn(EXERCISES, name) ? EXERCISES[name] : null;
    if (t) return t[lang === 'en' ? 0 : 1];
    const n = /^ALONGAMENTO (\d+)$/.exec(name); // nomes numerados da biblioteca
    return n ? `${lang === 'en' ? 'Stretch' : 'Estiramiento'} ${n[1]}` : name;
}

function exercise(row, lang) {
    const i = LANGS.indexOf(lang);
    if (i < 0 || !row) return row;
    const group = pick(MUSCLES, row.muscle_group_id, i);
    return {
        ...row,
        name: exerciseName(row.name, lang),
        primary_muscle: pick(MUSCLES, row.primary_muscle, i),
        equipment: pick(EQUIPMENT, row.equipment, i),
        difficulty: pick(DIFFICULTY, row.difficulty, i),
        // a descrição da biblioteca é só "Exercício de <grupo>."; outra escrita à mão fica como está
        description: i > 0 && /^Exercício de [^.]+\.$/.test(row.description || '')
            ? (lang === 'en' ? `Muscle group: ${group}.` : `Grupo muscular: ${group}.`) : row.description,
    };
}

const muscleGroup = (row, lang) => {
    const i = LANGS.indexOf(lang);
    return i < 0 || !row ? row : { ...row, name: Object.hasOwn(MUSCLES, row.id) ? MUSCLES[row.id][i] : row.name };
};

// ---- alimentos ----
function food(row, lang) {
    if ((lang !== 'en' && lang !== 'es') || !row) return row;
    const serving = Object.hasOwn(FOODS.servings, row.serving_desc ?? '') ? FOODS.servings[row.serving_desc] : null;
    return {
        ...row,
        name: lang === 'en' ? row.name_en || row.name : FOODS.names[row.name] || row.name_en || row.name,
        serving_desc: serving ? serving[lang === 'en' ? 0 : 1] : row.serving_desc,
    };
}

// ---- busca nos textos traduzidos ----
const plain = (s) => String(s ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

/** Itens cujo texto tem todas as palavras buscadas (sem ligar para acentos); os que começam com a busca vêm primeiro. */
function search(rows, q, lang, textOf) {
    const words = plain(q).split(/\s+/).filter(Boolean);
    const found = words.length ? rows.filter((r) => { const t = plain(textOf(r)); return words.every((w) => t.includes(w)); }) : rows;
    const first = words.join(' ');
    const rank = (r) => (first && plain(r.name).startsWith(first) ? 0 : 1);
    return [...found].sort((a, b) => rank(a) - rank(b) || a.name.localeCompare(b.name, lang, { numeric: true }));
}

// ---- IA ----
const languageName = (lang) => LANG_NAMES[lang] || LANG_NAMES.pt;

module.exports = { LANGS, language, message, exercise, exerciseName, muscleGroup, food, search, languageName };
