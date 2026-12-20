/** Páginas públicas (termos, privacidade, exclusão, suporte) em português, inglês e espanhol. */
const test = require('node:test');
const assert = require('node:assert');
const TEXTS = require('../src/i18n/legal');

const PATHS = ['/', '/privacidade', '/termos', '/excluir-conta', '/excluir-dados', '/suporte'];

const keys = (o) => Object.entries(o).map(([k, v]) => (v && typeof v === 'object' ? [k, keys(v)] : k));
test('os três idiomas têm os mesmos textos', () => {
    assert.deepStrictEqual(keys(TEXTS.en), keys(TEXTS.pt));
    assert.deepStrictEqual(keys(TEXTS.es), keys(TEXTS.pt));
});

test('páginas no idioma certo, com a mesma estrutura e links que funcionam', async () => {
    const app = require('express')();
    app.use(require('express').urlencoded({ extended: true }));
    app.use(require('../src/routes/legal'));
    const server = app.listen(0);
    const base = `http://127.0.0.1:${server.address().port}`;
    const get = async (url, accept) => {
        // '*' = navegador que não informa idioma
        const r = await fetch(base + url, { headers: { 'Accept-Language': accept || '*' } });
        assert.strictEqual(r.status, 200, url);
        return r.text();
    };
    const langOf = (html) => /<html lang="([^"]+)"/.exec(html)[1];
    const shape = (html) => (html.match(/<(h1|h2|p|li|b|form|input|textarea|button)\b/g) || []).join('');
    try {
        for (const p of PATHS) {
            const [pt, en, es] = await Promise.all(['pt', 'en', 'es'].map((l) => get(`${p}?lang=${l}`)));
            assert.deepStrictEqual([langOf(pt), langOf(en), langOf(es)], ['pt-BR', 'en', 'es']);
            assert.strictEqual(shape(en), shape(pt), `estrutura en ${p}`);
            assert.strictEqual(shape(es), shape(pt), `estrutura es ${p}`);
            for (const html of [pt, en, es]) assert.doesNotMatch(html, /undefined|\[object|=>/);
            for (const [, href] of en.matchAll(/(?:href|action)="(\/[^"#]*)/g)) {
                assert.match(href, /\?lang=/);
                if (!href.includes('/pedido')) await get(href);
            }
        }
        assert.strictEqual(langOf(await get('/termos')), 'pt-BR');
        assert.strictEqual(langOf(await get('/termos', 'es-MX,es;q=0.9,en;q=0.8')), 'es');
        assert.strictEqual(langOf(await get('/termos', 'fr-FR,fr;q=0.9')), 'en');
        assert.strictEqual(langOf(await get('/termos?lang=constructor')), 'pt-BR');
        for (const l of ['pt', 'en', 'es']) assert.match(await get(`/termos?lang=${l}`), /R\$ 22[.,]99/);

        const post = await fetch(`${base}/excluir-conta?lang=en`, { method: 'POST', body: new URLSearchParams({ email: 'a@b.co' }) });
        assert.strictEqual(post.status, 400);
        assert.match(await post.text(), /check the confirmation box/);
        const bad = await fetch(`${base}/excluir-conta/pedido?lang=es`, { method: 'POST', body: new URLSearchParams({ email: 'x' }) });
        assert.strictEqual(bad.status, 400);
        assert.match(await bad.text(), /Escribe un correo válido/);
    } finally { server.close(); }
});
