const { Router } = require('express');
const { query } = require('../config/database');
const { requireAuth, optionalAuth } = require('../middleware/auth');

const router = Router();

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

// Colunas de uma atividade no feed (sem route_data, que é pesado).
const FEED_COLS = `f.id, f.user_id, f.title, f.type, f.distance_km, f.duration_seconds, f.pace, f.calories,
    f.elevation_gain_m, f.map_image_url, f.description, f.created_at,
    (SELECT a2.video_url FROM activities a2 WHERE a2.id = f.id) AS video_url,
    (SELECT COALESCE(a2.photo_urls, '[]'::jsonb) FROM activities a2 WHERE a2.id = f.id) AS photo_urls,
    (SELECT COALESCE(a2.best_efforts, '{}'::jsonb) FROM activities a2 WHERE a2.id = f.id) AS best_efforts,
    f.user_name, f.user_avatar_url, f.user_level, f.likes_count, f.comments_count`;

/** SQL: esconde quem foi bloqueado por mim (ou me bloqueou). Com visitante (null) não filtra nada. */
const notBlocked = (column, me) => `NOT EXISTS (SELECT 1 FROM user_blocks ub
    WHERE (ub.blocker_id = ${me}::uuid AND ub.blocked_id = ${column}) OR (ub.blocked_id = ${me}::uuid AND ub.blocker_id = ${column}))`;

// GET /users/me
router.get('/me', requireAuth, async (req, res, next) => {
    try {
        const result = await query(
            'SELECT * FROM users WHERE id = $1',
            [req.user.id]
        );
        const user = result.rows[0];
        if (!user) return res.status(404).json({ error: 'User not found' });

        delete user.password_hash;
        delete user.refresh_token;

        res.json({ data: user, error: null });
    } catch (err) { next(err); }
});

// PUT /users/me
router.put('/me', requireAuth, async (req, res, next) => {
    try {
        // Apenas colunas reais da tabela `users` — campos de fitness (gender/weight/height/age/goal)
        // ficam em user_fitness_profiles e são atualizados via /training/profile.
        const allowed = ['name', 'avatar_url', 'bio', 'location', 'level', 'total_distance_km',
            'total_time_seconds', 'total_activities', 'average_pace', 'country',
            'onboarding_completed'];
        const updates = {};
        for (const key of allowed) {
            if (req.body[key] !== undefined) updates[key] = req.body[key];
        }

        if (Object.keys(updates).length === 0) {
            return res.status(400).json({ error: 'No valid fields to update' });
        }

        const setClauses = Object.keys(updates).map((k, i) => `${k} = $${i + 2}`);
        const values = [req.user.id, ...Object.values(updates)];

        const result = await query(
            `UPDATE users SET ${setClauses.join(', ')} WHERE id = $1 RETURNING *`,
            values
        );

        const user = result.rows[0];
        delete user.password_hash;
        delete user.refresh_token;

        res.json({ data: user, error: null });
    } catch (err) { next(err); }
});

// POST /users/me/delete { confirm: 'EXCLUIR' } — apaga a conta e todos os dados
router.post('/me/delete', requireAuth, async (req, res, next) => {
    try {
        if (req.body?.confirm !== 'EXCLUIR') return res.status(400).json({ error: 'Confirmação inválida' });
        await require('../services/accountService').deleteAccount(req.user.id);
        res.json({ data: { deleted: true }, error: null });
    } catch (err) { next(err); }
});

// GET /users/search?q=nome — pessoas para seguir
router.get('/search', optionalAuth, async (req, res, next) => {
    try {
        const q = typeof req.query.q === 'string' ? req.query.q.trim().slice(0, 60) : '';
        const me = req.user?.id || null;
        const params = [me];
        let where = 'u.id <> COALESCE($1::uuid, \'00000000-0000-0000-0000-000000000000\')';
        where += ' AND ' + notBlocked('u.id', '$1');
        if (q) { params.push(`%${q.replace(/[%_\\]/g, '\\$&')}%`); where += ` AND u.name ILIKE $${params.length}`; }
        const result = await query(
            `SELECT u.id, u.name, u.avatar_url, u.level,
                    (SELECT COUNT(*) FROM user_follows x WHERE x.following_id = u.id) AS followers_count,
                    EXISTS (SELECT 1 FROM user_follows x WHERE x.follower_id = $1::uuid AND x.following_id = u.id) AS is_following
             FROM users u
             WHERE ${where} AND u.name IS NOT NULL
             ORDER BY followers_count DESC, u.created_at DESC
             LIMIT 30`,
            params
        );
        res.json({ data: result.rows, error: null });
    } catch (err) { next(err); }
});

// GET /users/:id — perfil público com contadores
router.get('/:id', optionalAuth, async (req, res, next) => {
    try {
        if (!UUID_RE.test(req.params.id)) return res.status(404).json({ error: 'User not found' });
        const me = req.user?.id || null;
        const result = await query(
            `SELECT id, name, avatar_url, bio, location, level, total_distance_km,
                    total_time_seconds, total_activities, average_pace, is_vip, created_at,
                    (SELECT COUNT(*) FROM user_follows x WHERE x.following_id = u.id) AS followers_count,
                    (SELECT COUNT(*) FROM user_follows x WHERE x.follower_id = u.id) AS following_count,
                    (SELECT COUNT(*) FROM activities a WHERE a.user_id = u.id AND a.is_public = TRUE) AS posts_count,
                    (SELECT COALESCE(SUM(a.distance_km), 0) FROM activities a WHERE a.user_id = u.id AND a.is_public = TRUE) AS posts_km,
                    EXISTS (SELECT 1 FROM user_follows x WHERE x.follower_id = $2::uuid AND x.following_id = u.id) AS is_following,
                    (u.id = $2::uuid) AS is_me,
                    EXISTS (SELECT 1 FROM user_blocks ub WHERE ub.blocker_id = $2::uuid AND ub.blocked_id = u.id) AS is_blocked
             FROM users u WHERE id = $1`,
            [req.params.id, me]
        );
        const user = result.rows[0];
        if (!user) return res.status(404).json({ error: 'User not found' });
        res.json({ data: user, error: null });
    } catch (err) { next(err); }
});

// GET /users/:id/activities?limit=&before= — postagens públicas da pessoa
router.get('/:id/activities', optionalAuth, async (req, res, next) => {
    try {
        if (!UUID_RE.test(req.params.id)) return res.json({ data: [], error: null });
        const limit = Math.min(parseInt(req.query.limit) || 30, 60);
        const before = req.query.before && !isNaN(Date.parse(req.query.before)) ? req.query.before : null;
        const result = await query(
            `SELECT ${FEED_COLS},
                    EXISTS (SELECT 1 FROM activity_likes al WHERE al.activity_id = f.id AND al.user_id = $2::uuid) AS liked_by_me
             FROM feed_activities f
             WHERE f.user_id = $1 AND ($3::timestamptz IS NULL OR f.created_at < $3::timestamptz)
               AND ${notBlocked('f.user_id', '$2')}
             ORDER BY f.created_at DESC LIMIT $4`,
            [req.params.id, req.user?.id || null, before, limit]
        );
        await require('../services/activityAnalysis').attachAchievements(result.rows);
        res.json({ data: result.rows, error: null });
    } catch (err) { next(err); }
});

// POST /users/:id/follow — seguir / deixar de seguir
router.post('/:id/follow', requireAuth, async (req, res, next) => {
    try {
        const target = req.params.id;
        if (!UUID_RE.test(target)) return res.status(404).json({ error: 'User not found' });
        if (target === req.user.id) return res.status(400).json({ error: 'Você não pode seguir a si mesmo' });
        const exists = await query('SELECT 1 FROM users WHERE id = $1', [target]);
        if (!exists.rows[0]) return res.status(404).json({ error: 'User not found' });

        const blocked = await query(`SELECT 1 WHERE ${notBlocked('$2::uuid', '$1')}`, [req.user.id, target]);
        if (!blocked.rows[0]) return res.status(403).json({ error: 'Não é possível seguir esta pessoa' });

        const del = await query('DELETE FROM user_follows WHERE follower_id = $1 AND following_id = $2', [req.user.id, target]);
        let following = false;
        if (del.rowCount === 0) {
            await query('INSERT INTO user_follows (follower_id, following_id) VALUES ($1, $2) ON CONFLICT DO NOTHING', [req.user.id, target]);
            following = true;
        }
        const c = await query('SELECT COUNT(*) AS n FROM user_follows WHERE following_id = $1', [target]);
        res.json({ data: { following, followers_count: parseInt(c.rows[0].n) }, error: null });
    } catch (err) { next(err); }
});

async function followList(req, res, next, mode) {
    try {
        if (!UUID_RE.test(req.params.id)) return res.json({ data: [], error: null });
        // followers: quem segue :id ; following: quem :id segue
        const join = mode === 'followers' ? 'x.follower_id = u.id AND x.following_id = $1' : 'x.following_id = u.id AND x.follower_id = $1';
        const result = await query(
            `SELECT u.id, u.name, u.avatar_url, u.level,
                    EXISTS (SELECT 1 FROM user_follows y WHERE y.follower_id = $2::uuid AND y.following_id = u.id) AS is_following
             FROM user_follows x JOIN users u ON ${join}
             WHERE ${notBlocked('u.id', '$2')}
             ORDER BY x.created_at DESC LIMIT 200`,
            [req.params.id, req.user?.id || null]
        );
        res.json({ data: result.rows, error: null });
    } catch (err) { next(err); }
}

// GET /users/:id/followers e /users/:id/following
router.get('/:id/followers', optionalAuth, (req, res, next) => followList(req, res, next, 'followers'));
router.get('/:id/following', optionalAuth, (req, res, next) => followList(req, res, next, 'following'));

module.exports = router;
module.exports.FEED_COLS = FEED_COLS;
module.exports.notBlocked = notBlocked;
