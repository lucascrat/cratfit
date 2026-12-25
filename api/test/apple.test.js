/** npm test. "Entrar com Apple": só aceita token assinado pela Apple para o FitCrat e liga a conta certa. */
const test = require('node:test');
const assert = require('node:assert');
const crypto = require('node:crypto');
const Module = require('node:module');
const jwt = require('jsonwebtoken');

process.env.JWT_SECRET ||= 'teste-segredo-local';
process.env.JWT_REFRESH_SECRET ||= 'teste-segredo-local-2';

// chave de mentira no lugar da Apple
const { privateKey, publicKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
const jwk = { ...publicKey.export({ format: 'jwk' }), kid: 'k1', alg: 'RS256', use: 'sig' };
const realFetch = global.fetch;
global.fetch = (url, opts) => String(url).startsWith('https://appleid.apple.com/auth/keys')
    ? Promise.resolve(new Response(JSON.stringify({ keys: [jwk] })))
    : realFetch(url, opts);
const sign = (claims, opts = {}) => jwt.sign(
    { iss: 'https://appleid.apple.com', aud: 'com.fitcrat.app', sub: 'apple-1', email: 'ana@exemplo.com', email_verified: 'true', exp: Math.floor(Date.now() / 1000) + 300, ...claims },
    opts.key || privateKey, { algorithm: 'RS256', keyid: 'k1' },
);

// banco de mentira: uma lista de usuários
let users = [];
const db = {
    query: async (sql, p) => {
        if (/^INSERT INTO users/.test(sql)) { const u = { id: 'u' + (users.length + 1), email: p[0], name: p[1], apple_id: p[2] }; users.push(u); return { rows: [{ ...u }] }; }
        if (/WHERE apple_id = \$1/.test(sql)) return { rows: users.filter(u => u.apple_id === p[0]).map(u => ({ ...u })) };
        if (/WHERE LOWER\(email\) = \$1/.test(sql)) return { rows: users.filter(u => u.email === p[0]).map(u => ({ ...u })) };
        if (/SET apple_id = \$1, password_hash = NULL/.test(sql)) { const u = users.find(x => x.id === p[1]); u.apple_id = p[0]; delete u.password_hash; }
        return { rows: [] };
    },
};
const load = Module._load;
Module._load = function (id, ...rest) { return /config\/database$/.test(id) ? db : load.call(this, id, ...rest); };

test('entrar com Apple', async () => {
    const app = require('express')();
    app.use(require('express').json());
    app.use(require('../src/i18n').language);
    app.use('/auth', require('../src/routes/auth'));
    const server = app.listen(0);
    const post = async (body) => {
        const r = await realFetch(`http://127.0.0.1:${server.address().port}/auth/apple`, {
            method: 'POST', headers: { 'Content-Type': 'application/json', 'X-App-Language': 'pt' }, body: JSON.stringify(body),
        });
        return [r.status, await r.json()];
    };
    try {
        // primeira vez: cria a conta com o nome que o app mandou
        let [status, body] = await post({ identity_token: sign({}), name: 'Ana' });
        assert.strictEqual(status, 200);
        assert.deepStrictEqual([body.data.user.email, body.data.user.name, users.length], ['ana@exemplo.com', 'Ana', 1]);
        assert.ok(body.data.session.access_token && body.data.session.refresh_token);

        // depois a Apple pode não mandar o e-mail: acha pela conta Apple
        [status, body] = await post({ identity_token: sign({ email: undefined }) });
        assert.deepStrictEqual([status, body.data.user.id, users.length], [200, 'u1', 1]);

        // conta antiga com senha e o mesmo e-mail: liga a Apple e a senha deixa de valer
        users.push({ id: 'u2', email: 'bia@exemplo.com', password_hash: 'x' });
        [status, body] = await post({ identity_token: sign({ sub: 'apple-2', email: 'bia@exemplo.com' }) });
        assert.deepStrictEqual([status, body.data.user.id, users[1].apple_id, 'password_hash' in users[1]], [200, 'u2', 'apple-2', false]);

        // recusados: outra chave, outro app, vencido, sem token, e-mail de outra conta Apple
        const other = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 }).privateKey;
        for (const token of [sign({}, { key: other }), sign({ aud: 'com.outro.app' }), sign({ exp: Math.floor(Date.now() / 1000) - 60 })]) {
            [status, body] = await post({ identity_token: token });
            assert.deepStrictEqual([status, body.error], [401, 'A Apple não confirmou este login. Tente de novo.']);
        }
        [status] = await post({});
        assert.strictEqual(status, 400);
        [status, body] = await post({ identity_token: sign({ sub: 'apple-3', email: 'ana@exemplo.com' }) });
        assert.deepStrictEqual([status, body.error], [409, 'Este e-mail já está ligado a outra conta Apple.']);
        // conta nova sem e-mail
        [status, body] = await post({ identity_token: sign({ sub: 'apple-4', email: undefined }) });
        assert.deepStrictEqual([status, body.error], [400, 'A Apple não enviou seu e-mail. Tente de novo.']);
    } finally { server.close(); }
});
