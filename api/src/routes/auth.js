const { Router } = require('express');
const { query } = require('../config/database');
const { hashPassword, comparePassword, generateTokens, verifyRefreshToken } = require('../services/authService');
const {
    validate,
    registerSchema,
    loginSchema,
    googleAuthSchema,
    appleAuthSchema,
    refreshSchema,
} = require('../lib/schemas');

const router = Router();

// POST /auth/register
router.post('/register', validate(registerSchema), async (req, res, next) => {
    try {
        const { email, password, name, country } = req.body;

        const existing = await query('SELECT id FROM users WHERE email = $1', [email]);
        if (existing.rows.length > 0) {
            return res.status(409).json({ error: 'Email already registered' });
        }

        const password_hash = await hashPassword(password);
        const result = await query(
            `INSERT INTO users (email, password_hash, name, country)
             VALUES ($1, $2, $3, $4) RETURNING *`,
            [email, password_hash, name || null, country || 'BR']
        );

        const user = result.rows[0];
        delete user.password_hash;
        const tokens = generateTokens(user.id, user.email);

        await query('UPDATE users SET refresh_token = $1 WHERE id = $2', [tokens.refreshToken, user.id]);

        res.status(201).json({
            data: {
                user,
                session: {
                    access_token: tokens.accessToken,
                    refresh_token: tokens.refreshToken,
                },
            },
            error: null,
        });
    } catch (err) { next(err); }
});

// POST /auth/login
router.post('/login', validate(loginSchema), async (req, res, next) => {
    try {
        const { email, password } = req.body;

        const result = await query('SELECT * FROM users WHERE email = $1', [email]);
        const user = result.rows[0];

        if (user && !user.password_hash && user.google_id) {
            return res.status(401).json({ error: 'Esta conta entra com o Google. Use "Continuar com Google".' });
        }
        if (user && !user.password_hash && user.apple_id) {
            return res.status(401).json({ error: 'Esta conta entra com a Apple. Use "Entrar com Apple".' });
        }
        if (!user || !user.password_hash) {
            return res.status(401).json({ error: 'Invalid credentials' });
        }

        const valid = await comparePassword(password, user.password_hash);
        if (!valid) {
            return res.status(401).json({ error: 'Invalid credentials' });
        }

        const tokens = generateTokens(user.id, user.email);
        await query('UPDATE users SET refresh_token = $1 WHERE id = $2', [tokens.refreshToken, user.id]);

        delete user.password_hash;
        delete user.refresh_token;

        res.json({
            data: {
                user,
                session: {
                    access_token: tokens.accessToken,
                    refresh_token: tokens.refreshToken,
                },
            },
            error: null,
        });
    } catch (err) { next(err); }
});

// Verifica o id_token junto ao Google (tokeninfo) e confere audience e e-mail verificado.
// GOOGLE_CLIENT_IDS: lista separada por vírgula com os client IDs aceitos (Web/Android).
async function verifyGoogleIdToken(idToken) {
    const allowed = (process.env.GOOGLE_CLIENT_IDS || '').split(',').map(s => s.trim()).filter(Boolean);
    if (allowed.length === 0) throw Object.assign(new Error('Login com Google ainda não está disponível.'), { status: 503 });

    let resp;
    try {
        resp = await fetch(`https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`, { signal: AbortSignal.timeout(10000) });
    } catch { throw Object.assign(new Error('Não foi possível falar com o Google. Tente de novo.'), { status: 502 }); }
    if (!resp.ok) throw Object.assign(new Error('O Google não confirmou este login. Tente de novo.'), { status: 401 });
    const info = await resp.json();

    if (!info.sub || !allowed.includes(info.aud)) throw Object.assign(new Error('Este login do Google não é do FitCrat.'), { status: 401 });
    if (String(info.email_verified) !== 'true' || !info.email) {
        throw Object.assign(new Error('Confirme o e-mail da sua conta Google antes de entrar.'), { status: 401 });
    }
    return { email: String(info.email).toLowerCase(), sub: info.sub, name: info.name, picture: info.picture };
}

// POST /auth/google
router.post('/google', validate(googleAuthSchema), async (req, res, next) => {
    try {
        const { id_token } = req.body;
        if (!id_token) return res.status(400).json({ error: 'id_token is required' });

        let g;
        try { g = await verifyGoogleIdToken(id_token); }
        catch (e) { return res.status(e.status || 401).json({ error: e.message }); }

        // primeiro pela conta Google (o e-mail dela pode mudar), depois pelo e-mail
        let result = await query('SELECT * FROM users WHERE google_id = $1', [g.sub]);
        if (!result.rows[0]) result = await query('SELECT * FROM users WHERE LOWER(email) = $1', [g.email]);
        let user = result.rows[0];

        if (!user) {
            result = await query(
                `INSERT INTO users (email, name, avatar_url, google_id)
                 VALUES ($1, $2, $3, $4) RETURNING *`,
                [g.email, g.name || null, g.picture || null, g.sub]
            );
            user = result.rows[0];
        } else if (!user.google_id) {
            // O cadastro com senha não confirma o e-mail: outra pessoa pode ter criado a conta antes do dono.
            // Quem prova ser dono do e-mail é o login do Google, então a senha antiga deixa de valer.
            await query('UPDATE users SET google_id = $1, password_hash = NULL WHERE id = $2', [g.sub, user.id]);
        } else if (user.google_id !== g.sub) {
            return res.status(409).json({ error: 'Este e-mail já está ligado a outra conta Google.' });
        }

        const tokens = generateTokens(user.id, user.email);
        await query('UPDATE users SET refresh_token = $1 WHERE id = $2', [tokens.refreshToken, user.id]);

        delete user.password_hash;
        delete user.refresh_token;

        res.json({
            data: {
                user,
                session: {
                    access_token: tokens.accessToken,
                    refresh_token: tokens.refreshToken,
                },
            },
            error: null,
        });
    } catch (err) { next(err); }
});

// Chaves públicas da Apple, guardadas por 1 hora.
let appleKeys = { at: 0, keys: [] };
async function appleKey(kid) {
    const fresh = () => Date.now() - appleKeys.at < 3600_000;
    let key = fresh() ? appleKeys.keys.find(k => k.kid === kid) : null;
    if (!key) {
        let resp;
        try { resp = await fetch('https://appleid.apple.com/auth/keys', { signal: AbortSignal.timeout(10000) }); }
        catch { throw Object.assign(new Error('Não foi possível falar com a Apple. Tente de novo.'), { status: 502 }); }
        if (!resp.ok) throw Object.assign(new Error('Não foi possível falar com a Apple. Tente de novo.'), { status: 502 });
        appleKeys = { at: Date.now(), keys: (await resp.json()).keys || [] };
        key = appleKeys.keys.find(k => k.kid === kid);
    }
    if (!key) throw Object.assign(new Error('A Apple não confirmou este login. Tente de novo.'), { status: 401 });
    return require('node:crypto').createPublicKey({ key, format: 'jwk' });
}

// Confere o identity token do "Entrar com Apple": assinatura da Apple, emissor, app (audience) e validade.
// APPLE_CLIENT_IDS: lista separada por vírgula (padrão: com.fitcrat.app). Não aceitar o Expo Go: a Apple dá
// outro "sub" para a mesma pessoa em cada time de desenvolvedor, e a conta ficaria presa ao Expo.
async function verifyAppleIdentityToken(token) {
    const jwt = require('jsonwebtoken');
    const allowed = (process.env.APPLE_CLIENT_IDS || 'com.fitcrat.app').split(',').map(s => s.trim()).filter(Boolean);
    const header = jwt.decode(token, { complete: true })?.header;
    if (!header?.kid) throw Object.assign(new Error('A Apple não confirmou este login. Tente de novo.'), { status: 401 });
    const key = await appleKey(header.kid);
    let info;
    try {
        info = jwt.verify(token, key, { algorithms: ['RS256'], issuer: 'https://appleid.apple.com', audience: allowed });
    } catch { throw Object.assign(new Error('A Apple não confirmou este login. Tente de novo.'), { status: 401 }); }
    if (!info.sub) throw Object.assign(new Error('A Apple não confirmou este login. Tente de novo.'), { status: 401 });
    const email = info.email && String(info.email_verified) !== 'false' ? String(info.email).toLowerCase() : null;
    return { sub: info.sub, email };
}

// POST /auth/apple
router.post('/apple', validate(appleAuthSchema), async (req, res, next) => {
    try {
        let a;
        try { a = await verifyAppleIdentityToken(req.body.identity_token); }
        catch (e) { return res.status(e.status || 401).json({ error: e.message }); }

        // primeiro pela conta Apple, depois pelo e-mail confirmado pela Apple
        let result = await query('SELECT * FROM users WHERE apple_id = $1', [a.sub]);
        if (!result.rows[0] && a.email) result = await query('SELECT * FROM users WHERE LOWER(email) = $1', [a.email]);
        let user = result.rows[0];

        if (!user) {
            if (!a.email) return res.status(400).json({ error: 'A Apple não enviou seu e-mail. Tente de novo.' });
            result = await query(
                `INSERT INTO users (email, name, apple_id) VALUES ($1, $2, $3) RETURNING *`,
                [a.email, req.body.name || null, a.sub]
            );
            user = result.rows[0];
        } else if (!user.apple_id) {
            // Mesmo cuidado do Google: a Apple prova o dono do e-mail, então a senha antiga deixa de valer.
            await query('UPDATE users SET apple_id = $1, password_hash = NULL WHERE id = $2', [a.sub, user.id]);
        } else if (user.apple_id !== a.sub) {
            return res.status(409).json({ error: 'Este e-mail já está ligado a outra conta Apple.' });
        }

        const tokens = generateTokens(user.id, user.email);
        await query('UPDATE users SET refresh_token = $1 WHERE id = $2', [tokens.refreshToken, user.id]);

        delete user.password_hash;
        delete user.refresh_token;

        res.json({
            data: { user, session: { access_token: tokens.accessToken, refresh_token: tokens.refreshToken } },
            error: null,
        });
    } catch (err) { next(err); }
});
// POST /auth/refresh
router.post('/refresh', validate(refreshSchema), async (req, res, next) => {
    try {
        const { refresh_token } = req.body;

        const decoded = verifyRefreshToken(refresh_token);
        const result = await query('SELECT * FROM users WHERE id = $1 AND refresh_token = $2', [decoded.userId, refresh_token]);
        const user = result.rows[0];

        if (!user) {
            return res.status(401).json({ error: 'Invalid refresh token' });
        }

        const tokens = generateTokens(user.id, user.email);
        await query('UPDATE users SET refresh_token = $1 WHERE id = $2', [tokens.refreshToken, user.id]);

        res.json({
            data: { access_token: tokens.accessToken, refresh_token: tokens.refreshToken },
            error: null,
        });
    } catch (err) {
        if (err.name === 'JsonWebTokenError' || err.name === 'TokenExpiredError') {
            return res.status(401).json({ error: 'Invalid refresh token' });
        }
        next(err);
    }
});

// POST /auth/logout
router.post('/logout', async (req, res, next) => {
    try {
        const header = req.headers.authorization;
        if (header?.startsWith('Bearer ')) {
            const jwt = require('jsonwebtoken');
            try {
                const decoded = jwt.verify(header.slice(7), require('../config/auth').jwtSecret);
                await query('UPDATE users SET refresh_token = NULL WHERE id = $1', [decoded.userId]);
            } catch (_) {}
        }
        res.json({ error: null });
    } catch (err) { next(err); }
});

module.exports = router;
