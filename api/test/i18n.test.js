/** npm test. Garante que toda mensagem de erro das rotas tem tradução e que as respostas saem no idioma pedido. */
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');
const Module = require('node:module');

const SRC = path.join(__dirname, '..', 'src');
const MESSAGES = require('../src/i18n/messages');
const i18n = require('../src/i18n');

// Banco de mentira: as rotas de exercícios e alimentos só leem.
const EX = [
    { id: 1, name: 'Supino', muscle_group_id: 'peitoral', primary_muscle: 'peitoral', equipment: 'barra', difficulty: 'intermediario', description: 'Exercício de Peitoral.' },
    { id: 2, name: 'ALONGAMENTO 12', muscle_group_id: 'alongamentos', primary_muscle: 'alongamentos', equipment: 'corpo', difficulty: 'iniciante', description: 'Escrita à mão' },
    { id: 3, name: 'Nome novo', muscle_group_id: 'costas', primary_muscle: 'costas', equipment: 'vários', difficulty: 'avancado', description: null },
];
const FOODS = [
    { id: 1, name: 'Feijão cozido', name_en: 'Cooked beans', serving_desc: '1 concha (86g)' },
    { id: 2, name: 'Alimento novo', name_en: null, serving_desc: '80g' },
];
const db = {
    query: async (sql) => ({
        rows: /FROM muscle_groups/.test(sql) ? [{ id: 'peitoral', name: 'Peitoral' }, { id: 'costas', name: 'Costas' }]
            : /WHERE id = \$1/.test(sql) ? [] : /FROM exercises/.test(sql) ? EX : FOODS,
    }),
};
const load = Module._load;
Module._load = function (id, ...rest) { return /config\/database$/.test(id) ? db : load.call(this, id, ...rest); };

test('toda mensagem de erro do código tem tradução', () => {
    const files = fs.readdirSync(SRC, { recursive: true }).filter((f) => f.endsWith('.js') && !/admin|i18n|config|db[\\/]/.test(f));
    const missing = [];
    // não chegam ao app: conexão em tempo real, página do site e detalhes que só vão para o log
    const internal = /^(Authentication required|Muitas tentativas\. Aguarde alguns minutos\.|GEMINI_API_KEY not configured|verifier-keys HTTP \{0\}|missing signature|unknown key|bad signature)$/;
    for (const f of files) {
        const code = fs.readFileSync(path.join(SRC, f), 'utf8').replace(/^\s*(\/\/|\*).*$/gm, '');
        const found = [
            ...code.matchAll(/\b(?:error|message|required_error|invalid_type_error):\s*(['"`])((?:\\.|(?!\1).)+)\1/g),
            ...code.matchAll(/\b(?:Error|httpError)\((?:\d+,\s*)?(['"`])((?:\\.|(?!\1).)+)\1/g),
            ...code.matchAll(/\.(?:email|min|max)\((?:\d+,\s*)?(['"`])((?:\\.|(?!\1).)+)\1/g),
        ].map((m) => m[2].replace(/\$\{[^}]+\}/g, '{0}'));
        for (const m of found) if (!MESSAGES[m] && !internal.test(m)) missing.push(`${f}: ${m}`);
    }
    assert.deepStrictEqual(missing, []);
});

test('traduções completas e com as mesmas partes variáveis', () => {
    for (const [k, t] of Object.entries(MESSAGES)) {
        assert.strictEqual(t.length, 3, k);
        for (const s of t) { assert.ok(s, k); assert.strictEqual(s.includes('{0}'), k.includes('{0}'), k); }
    }
    for (const [k, t] of Object.entries(require('../src/i18n/exercises.json'))) assert.ok(t.length === 2 && t[0] && t[1], k);
    assert.match(i18n.message('Fotos inválidas (até 6, enviadas pelo app)', 'en'), /up to 6,/);
});

test('respostas no idioma do cabeçalho X-App-Language', async () => {
    const app = require('express')();
    app.use(i18n.language);
    app.use('/exercises', require('../src/routes/exercises'));
    app.use('/nutrition', require('../src/routes/nutrition'));
    const server = app.listen(0);
    const get = async (url, lang) => (await fetch(`http://127.0.0.1:${server.address().port}${url}`, { headers: lang ? { 'X-App-Language': lang } : {} })).json();
    try {
        // app antigo: tudo como antes
        assert.deepStrictEqual((await get('/exercises')).data.map((e) => [e.name, e.equipment]), EX.map((e) => [e.name, e.equipment]));
        assert.strictEqual((await get('/exercises/x')).error, 'Exercise not found');

        const en = (await get('/exercises?search=bench', 'en')).data;
        assert.deepStrictEqual([en.length, en[0].id, en[0].name, en[0].primary_muscle, en[0].description], [1, 1, 'Bench Press', 'Chest', 'Muscle group: Chest.']);
        const es = (await get('/exercises', 'es')).data;
        assert.deepStrictEqual(es.map((e) => e.name), ['Estiramiento 12', 'Nome novo', 'Press de banca']);
        assert.strictEqual(es[0].description, 'Escrita à mão');
        assert.strictEqual((await get('/exercises', 'pt')).data[0].difficulty, 'Intermediário');
        assert.deepStrictEqual((await get('/exercises/muscle-groups', 'en')).data.map((g) => g.name), ['Back', 'Chest']);

        assert.strictEqual((await get('/exercises/x', 'pt')).error, 'Exercício não encontrado.');
        assert.strictEqual((await get('/exercises/x', 'es')).error, 'Ejercicio no encontrado.');
        assert.strictEqual((await get('/exercises/x', 'fr')).error, 'Exercise not found.'); // idioma sem tradução: inglês

        const beans = (await get('/nutrition/foods/search?q=frijoles', 'es')).data;
        assert.deepStrictEqual([beans.length, beans[0].name, beans[0].serving_desc, 'pt' in beans[0]], [1, 'Frijoles cocidos', '1 cucharón (86 g)', false]);
        assert.strictEqual((await get('/nutrition/foods/search?q=feijao', 'en')).data[0].name, 'Cooked beans');
    } finally { server.close(); }
});

test('a IA recebe o idioma da pessoa', () => {
    const { system } = require('../src/routes/personal').__test;
    assert.match(system('en'), /Responde em inglês/);
    assert.match(system('es'), /Responde em espanhol/);
    assert.match(system(null), /Responde em português brasileiro/);
});
