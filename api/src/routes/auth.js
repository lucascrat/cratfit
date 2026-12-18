const { Router } = require('express');
const { query } = require('../config/database');
const { hashPassword, comparePassword, generateTokens, verifyRefreshToken } = require('../services/authService');
const {
    validate,
    registerSchema,
    loginSchema,
    googleAuthSchema,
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

// POST /auth/apple — desativado: o token da Apple não é verificado e o app é só Android.
router.post('/apple', (req, res) => {
    res.status(501).json({ error: 'Apple sign-in is not supported' });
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
