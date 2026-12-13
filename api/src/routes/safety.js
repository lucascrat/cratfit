const { Router } = require('express');
const rateLimit = require('express-rate-limit');
const { query } = require('../config/database');
const { requireAuth } = require('../middleware/auth');
const moderation = require('../services/moderation');

const router = Router();

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const REASONS = new Set(['spam', 'ofensivo', 'nudez', 'violencia', 'assedio', 'perigoso', 'errado', 'outro']);

const reportLimiter = rateLimit({
    windowMs: 60 * 60 * 1000, max: 30, standardHeaders: true, legacyHeaders: false,
    keyGenerator: (req) => req.user?.id || 'anon',
    message: { error: 'Muitas denúncias em pouco tempo. Tente mais tarde.' },
});

// POST /safety/report { target_type: post|comment|user|ai, target_id, reason, details? }
router.post('/report', requireAuth, reportLimiter, async (req, res, next) => {
    try {
        const { target_type: type, target_id: id, reason } = req.body || {};
        const details = typeof req.body?.details === 'string' ? req.body.details.slice(0, 2000) : null;
        if (!['post', 'comment', 'user', 'ai'].includes(type)) return res.status(400).json({ error: 'Tipo inválido' });
        if (!REASONS.has(reason)) return res.status(400).json({ error: 'Motivo inválido' });
        const okId = type === 'ai' ? typeof id === 'string' && /^[a-z_]{1,40}$/.test(id) : UUID_RE.test(id || '');
        if (!okId) return res.status(400).json({ error: 'Item inválido' });

        // Resposta de IA: cada denúncia é um registro próprio (o texto vai em details).
        const targetId = type === 'ai' ? `${id}:${Date.now()}` : id;
        await query(
            `INSERT INTO reports (reporter_id, target_type, target_id, reason, details)
             VALUES ($1, $2, $3, $4, $5) ON CONFLICT DO NOTHING`,
            [req.user.id, type, targetId, reason, details]
        );
        await moderation.autoHide(type, id);
        res.json({ data: { reported: true }, error: null });
    } catch (err) { next(err); }
});

// POST /safety/block/:id — bloqueia / desbloqueia (bloquear também desfaz o seguir, nos dois sentidos)
router.post('/block/:id', requireAuth, async (req, res, next) => {
    try {
        const target = req.params.id;
        if (!UUID_RE.test(target) || target === req.user.id) return res.status(400).json({ error: 'Pessoa inválida' });
        const del = await query('DELETE FROM user_blocks WHERE blocker_id = $1 AND blocked_id = $2', [req.user.id, target]);
        let blocked = false;
        if (del.rowCount === 0) {
            const exists = await query('SELECT 1 FROM users WHERE id = $1', [target]);
            if (!exists.rows[0]) return res.status(404).json({ error: 'User not found' });
            await query('INSERT INTO user_blocks (blocker_id, blocked_id) VALUES ($1, $2) ON CONFLICT DO NOTHING', [req.user.id, target]);
            await query(
                'DELETE FROM user_follows WHERE (follower_id = $1 AND following_id = $2) OR (follower_id = $2 AND following_id = $1)',
                [req.user.id, target]
            );
            blocked = true;
        }
        res.json({ data: { blocked }, error: null });
    } catch (err) { next(err); }
});

module.exports = router;
