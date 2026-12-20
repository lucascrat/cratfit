const { Router } = require('express');
const { query } = require('../config/database');
const { requireAuth, optionalAuth } = require('../middleware/auth');

const router = Router();
const { FEED_COLS, notBlocked } = require('./users');
const { TYPES_WITH_EFFORTS, sanitizeEfforts, computeEfforts } = require('../services/bestEfforts');
const { achievements, attachAchievements, generateAnalysis } = require('../services/activityAnalysis');
const { keyFromPublicUrl } = require('../config/r2api');
const { hideRouteEnds } = require('../services/routePrivacy');

const MAX_PHOTOS = 6;

/**
 * Lista de fotos válida para a atividade: só links nossos do R2, enviados por este
 * usuário pela rota de imagem de post (posts/<userId>/...). Null se a lista for inválida.
 */
function cleanPhotoUrls(list, userId) {
    if (!Array.isArray(list) || list.length > MAX_PHOTOS) return null;
    const out = [];
    for (const url of list) {
        const key = keyFromPublicUrl(url);
        if (!key || !key.startsWith(`posts/${userId}/`)) return null;
        if (!out.includes(url)) out.push(url);
    }
    return out;
}

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Atividade visível ao usuário (pública ou dele). Null se não existir, for privada de outro ou o id for inválido. */
async function visibleActivity(id, userId) {
    if (!UUID_RE.test(id)) return null;
    const r = await query(
        `SELECT a.user_id, a.is_public FROM activities a WHERE a.id = $1 AND ${notBlocked('a.user_id', '$2')}`,
        [id, userId || null]
    );
    const a = r.rows[0];
    return a && (a.is_public || a.user_id === userId) ? a : null;
}

// POST /activities
router.post('/', requireAuth, async (req, res, next) => {
    try {
        const { title, type, distance_km, duration_seconds, pace, calories, elevation_gain_m,
            route_data, map_image_url, is_public, description, effort_level, notes, best_efforts, performed_at, client_id } = req.body;

        // Exercício esquecido lançado depois: aceita uma data passada (até 1 ano).
        const when = typeof performed_at === 'string' ? Date.parse(performed_at) : NaN;
        const backdated = when < Date.now() && when > Date.now() - 366 * 86_400_000 ? new Date(when).toISOString() : null;

        // Melhores esforços: os do app (usam o tempo em movimento) ou calculados aqui pela rota.
        let efforts = {};
        if (TYPES_WITH_EFFORTS.includes(type)) {
            efforts = sanitizeEfforts(best_efforts) ?? computeEfforts(route_data);
        }

        const result = await query(
            `INSERT INTO activities (user_id, title, type, distance_km, duration_seconds, pace, calories,
             elevation_gain_m, route_data, map_image_url, is_public, description, effort_level, notes, best_efforts, created_at, client_id)
             VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,COALESCE($16::timestamptz, NOW()), $17)
             ON CONFLICT (user_id, client_id) DO UPDATE SET client_id = EXCLUDED.client_id -- reenvio: devolve a que já existe
             RETURNING *`,
            [req.user.id, title, type, distance_km, duration_seconds, pace, calories,
             elevation_gain_m, route_data ? JSON.stringify(route_data) : null,
             map_image_url, is_public ?? true, description, effort_level, notes, JSON.stringify(efforts), backdated,
             typeof client_id === 'string' && UUID_RE.test(client_id) ? client_id : null]
        );

        res.status(201).json({ data: result.rows[0], error: null });
    } catch (err) { next(err); }
});

// GET /activities/mine
router.get('/mine', requireAuth, async (req, res, next) => {
    try {
        const limit = parseInt(req.query.limit) || 10;
        const result = await query(
            'SELECT * FROM activities WHERE user_id = $1 ORDER BY created_at DESC LIMIT $2',
            [req.user.id, limit]
        );
        res.json({ data: result.rows, error: null });
    } catch (err) { next(err); }
});

// GET /activities/stats?type=running — histórico enxuto (sem a rota) para a tela de Progresso:
// semanas, sequência, meta, previsões e ranking das melhores marcas são calculados no app.
router.get('/stats', requireAuth, async (req, res, next) => {
    try {
        const type = ['running', 'walking', 'cycling'].includes(req.query.type) ? req.query.type : 'running';
        const result = await query(
            `SELECT id, title, type, distance_km, duration_seconds, elevation_gain_m, created_at,
                    COALESCE(best_efforts, '{}'::jsonb) AS best_efforts
             FROM activities WHERE user_id = $1 AND type = $2
             ORDER BY created_at DESC LIMIT 2000`,
            [req.user.id, type]
        );
        res.json({ data: result.rows, error: null });
    } catch (err) { next(err); }
});

// GET /activities/feed?limit=&before=&scope=all|following
// Rolagem infinita: "before" é o created_at do último item recebido.
router.get('/feed', optionalAuth, async (req, res, next) => {
    try {
        const limit = Math.min(parseInt(req.query.limit) || 20, 100);
        const before = req.query.before && !isNaN(Date.parse(req.query.before)) ? req.query.before : null;
        const me = req.user?.id || null;
        const following = req.query.scope === 'following' && me;
        // liked_by_me / author_followed: o app precisa saber se o usuário logado já curtiu e já segue o autor.
        const result = await query(
            `SELECT ${FEED_COLS},
                    EXISTS (SELECT 1 FROM activity_likes al WHERE al.activity_id = f.id AND al.user_id = $2::uuid) AS liked_by_me,
                    EXISTS (SELECT 1 FROM user_follows uf WHERE uf.follower_id = $2::uuid AND uf.following_id = f.user_id) AS author_followed
             FROM feed_activities f
             WHERE ($3::timestamptz IS NULL OR f.created_at < $3::timestamptz)
               AND ${notBlocked('f.user_id', '$2')}
               ${following ? 'AND (f.user_id = $2::uuid OR f.user_id IN (SELECT following_id FROM user_follows WHERE follower_id = $2::uuid))' : ''}
             ORDER BY f.created_at DESC LIMIT $1`,
            [limit, me, before]
        );
        await attachAchievements(result.rows);
        res.json({ data: result.rows, error: null });
    } catch (err) { next(err); }
});

// PATCH /activities/:id — o dono publica no feed (ou tira), com legenda e imagem do mapa
router.patch('/:id', requireAuth, async (req, res, next) => {
    try {
        if (!UUID_RE.test(req.params.id)) return res.status(404).json({ error: 'Activity not found' });
        const updates = {};
        if (typeof req.body.is_public === 'boolean') updates.is_public = req.body.is_public;
        if (typeof req.body.description === 'string') updates.description = req.body.description.trim().slice(0, 1000);
        if (typeof req.body.title === 'string' && req.body.title.trim()) updates.title = req.body.title.trim().slice(0, 255);
        if (typeof req.body.map_image_url === 'string' && /^https:\/\//.test(req.body.map_image_url)) updates.map_image_url = req.body.map_image_url;
        if (typeof req.body.video_url === 'string' && /^https:\/\//.test(req.body.video_url)) updates.video_url = req.body.video_url;
        let oldPhotos = null;
        if (req.body.photo_urls !== undefined) {
            const photos = cleanPhotoUrls(req.body.photo_urls, req.user.id);
            if (!photos) return res.status(400).json({ error: `Fotos inválidas (até ${MAX_PHOTOS}, enviadas pelo app)` });
            const cur = await query('SELECT photo_urls FROM activities WHERE id = $1 AND user_id = $2', [req.params.id, req.user.id]);
            if (!cur.rows[0]) return res.status(404).json({ error: 'Activity not found' });
            oldPhotos = cur.rows[0].photo_urls || [];
            updates.photo_urls = JSON.stringify(photos);
        }
        if (updates.is_public === true) {
            const m = await query('SELECT moderated FROM activities WHERE id = $1', [req.params.id]);
            if (m.rows[0]?.moderated) return res.status(403).json({ error: 'Esta publicação foi removida pela moderação.' });
        }
        if (Object.keys(updates).length === 0) return res.status(400).json({ error: 'Nada para atualizar' });

        const sets = Object.keys(updates).map((k, i) => `${k} = $${i + 3}${k === 'photo_urls' ? '::jsonb' : ''}`);
        const result = await query(
            `UPDATE activities SET ${sets.join(', ')} WHERE id = $1 AND user_id = $2
             RETURNING id, is_public, description, title, map_image_url, video_url, photo_urls`,
            [req.params.id, req.user.id, ...Object.values(updates)]
        );
        if (!result.rows[0]) return res.status(404).json({ error: 'Activity not found' });
        // fotos tiradas do carrossel saem também do R2 (sem travar a resposta)
        if (oldPhotos) {
            const { deleteByUrl } = require('../services/storageService');
            const kept = new Set(result.rows[0].photo_urls || []);
            Promise.all(oldPhotos.filter((u) => !kept.has(u)).map(deleteByUrl)).catch(() => {});
        }
        res.json({ data: result.rows[0], error: null });
    } catch (err) { next(err); }
});

// DELETE /activities/:id — o dono apaga a atividade
router.delete('/:id', requireAuth, async (req, res, next) => {
    try {
        if (!UUID_RE.test(req.params.id)) return res.status(404).json({ error: 'Activity not found' });
        const r = await query('DELETE FROM activities WHERE id = $1 AND user_id = $2 RETURNING map_image_url, video_url, photo_urls', [req.params.id, req.user.id]);
        if (r.rowCount === 0) return res.status(404).json({ error: 'Activity not found' });
        // Apaga do R2 a imagem, as fotos e o vídeo da atividade (sem travar a resposta)
        const { deleteByUrl } = require('../services/storageService');
        const row = r.rows[0];
        Promise.all([row.map_image_url, row.video_url, ...(row.photo_urls || [])].map(deleteByUrl)).catch(() => {});
        res.json({ data: { deleted: true }, error: null });
    } catch (err) { next(err); }
});
// GET /activities/range
router.get('/range', requireAuth, async (req, res, next) => {
    try {
        const { start, end } = req.query;
        const result = await query(
            `SELECT * FROM activities WHERE user_id = $1
             AND created_at >= $2 AND created_at <= $3
             ORDER BY created_at DESC`,
            [req.user.id, start, end]
        );
        res.json({ data: result.rows, error: null });
    } catch (err) { next(err); }
});

// GET /activities/:id/detail — página da atividade: números, rota, mídia, autor, curtidas,
// conquistas (posição dos melhores esforços até aquele dia) e a análise do Crati já gerada.
router.get('/:id/detail', optionalAuth, async (req, res, next) => {
    try {
        if (!UUID_RE.test(req.params.id)) return res.status(404).json({ error: 'Activity not found' });
        const me = req.user?.id || null;
        const r = await query(
            `SELECT a.id, a.user_id, a.title, a.type, a.distance_km, a.duration_seconds, a.pace, a.calories,
                    a.elevation_gain_m, a.route_data, a.map_image_url, a.video_url,
                    COALESCE(a.photo_urls, '[]'::jsonb) AS photo_urls, a.is_public, a.description,
                    a.effort_level, a.notes, a.created_at, COALESCE(a.best_efforts, '{}'::jsonb) AS best_efforts,
                    a.ai_analysis, u.name AS user_name, u.avatar_url AS user_avatar_url,
                    (SELECT COUNT(*) FROM activity_likes l WHERE l.activity_id = a.id)::int AS likes_count,
                    (SELECT COUNT(*) FROM activity_comments c WHERE c.activity_id = a.id)::int AS comments_count,
                    EXISTS (SELECT 1 FROM activity_likes l WHERE l.activity_id = a.id AND l.user_id = $2) AS liked_by_me
             FROM activities a JOIN users u ON u.id = a.user_id
             WHERE a.id = $1 AND ${notBlocked('a.user_id', '$2')}`,
            [req.params.id, me]
        );
        const act = r.rows[0];
        if (!act || (!act.is_public && act.user_id !== me)) return res.status(404).json({ error: 'Activity not found' });
        const isMine = act.user_id === me;
        if (!isMine) {
            act.notes = null; // anotações são só do dono
            hideRouteEnds(act);
        }
        act.is_mine = isMine;
        act.achievements = await achievements(act);
        res.json({ data: act, error: null });
    } catch (err) { next(err); }
});

// POST /activities/:id/analysis[?refresh=1] — o dono pede a análise do Crati (fica guardada)
const analysisLimiter = require('express-rate-limit')({
    windowMs: 60 * 60 * 1000, max: 20, standardHeaders: true, legacyHeaders: false,
    keyGenerator: (req) => req.user?.id || 'anon',
    message: { error: 'Limite de análises por hora atingido. Tente mais tarde.' },
});
router.post('/:id/analysis', requireAuth, analysisLimiter, async (req, res, next) => {
    try {
        if (!UUID_RE.test(req.params.id)) return res.status(404).json({ error: 'Activity not found' });
        const r = await query(
            `SELECT a.*, COALESCE(a.best_efforts, '{}'::jsonb) AS best_efforts, u.name AS user_name
             FROM activities a JOIN users u ON u.id = a.user_id WHERE a.id = $1 AND a.user_id = $2`,
            [req.params.id, req.user.id]
        );
        const act = r.rows[0];
        if (!act) return res.status(404).json({ error: 'Activity not found' });
        if (act.ai_analysis && req.query.refresh !== '1') return res.json({ data: { analysis: act.ai_analysis }, error: null });
        if (!(await require('../services/wallet').chargeCoin(req, res, 'activity_analysis'))) return;
        const text = await generateAnalysis(act, await achievements(act), (act.user_name || '').split(' ')[0], req.lang);
        await query('UPDATE activities SET ai_analysis = $2, ai_analysis_at = NOW() WHERE id = $1', [act.id, text]);
        res.json({ data: { analysis: text }, error: null });
    } catch (err) {
        if (err.status) return res.status(err.status).json({ error: err.message });
        next(err);
    }
});

// GET /activities/:id
router.get('/:id', optionalAuth, async (req, res, next) => {
    try {
        if (!UUID_RE.test(req.params.id)) return res.status(404).json({ error: 'Activity not found' });
        const result = await query(
            `SELECT * FROM activities a WHERE a.id = $1 AND ${notBlocked('a.user_id', '$2')}`,
            [req.params.id, req.user?.id || null]
        );
        if (!result.rows[0]) return res.status(404).json({ error: 'Activity not found' });
        const act = result.rows[0];
        if (!act.is_public && act.user_id !== req.user?.id) return res.status(404).json({ error: 'Activity not found' });
        if (act.user_id !== req.user?.id) {
            act.notes = null;
            hideRouteEnds(act);
        }
        res.json({ data: act, error: null });
    } catch (err) { next(err); }
});

// POST /activities/:id/like (toggle)
router.post('/:id/like', requireAuth, async (req, res, next) => {
    try {
        const { id } = req.params;
        if (!(await visibleActivity(id, req.user.id))) return res.status(404).json({ error: 'Activity not found' });
        const existing = await query(
            'SELECT id FROM activity_likes WHERE activity_id = $1 AND user_id = $2',
            [id, req.user.id]
        );

        if (existing.rows.length > 0) {
            await query('DELETE FROM activity_likes WHERE id = $1', [existing.rows[0].id]);
            res.json({ data: { liked: false }, error: null });
        } else {
            await query(
                'INSERT INTO activity_likes (activity_id, user_id) VALUES ($1, $2)',
                [id, req.user.id]
            );
            res.json({ data: { liked: true }, error: null });
        }
    } catch (err) { next(err); }
});

// GET /activities/:id/likes/count
router.get('/:id/likes/count', async (req, res, next) => {
    try {
        const result = await query(
            'SELECT COUNT(*) as count FROM activity_likes WHERE activity_id = $1',
            [req.params.id]
        );
        res.json({ count: parseInt(result.rows[0].count), error: null });
    } catch (err) { next(err); }
});

// GET /activities/:id/comments
router.get('/:id/comments', optionalAuth, async (req, res, next) => {
    try {
        if (!(await visibleActivity(req.params.id, req.user?.id))) return res.status(404).json({ error: 'Activity not found' });
        const result = await query(
            `SELECT ac.*, u.id as user_id, u.name, u.avatar_url
             FROM activity_comments ac
             JOIN users u ON u.id = ac.user_id
             WHERE ac.activity_id = $1 AND NOT ac.moderated AND ${notBlocked('ac.user_id', '$2')}
             ORDER BY ac.created_at ASC`,
            [req.params.id, req.user?.id || null]
        );

        // Transform to match Supabase nested format
        const comments = result.rows.map(r => ({
            id: r.id,
            activity_id: r.activity_id,
            user_id: r.user_id,
            content: r.content,
            created_at: r.created_at,
            users: { id: r.user_id, name: r.name, avatar_url: r.avatar_url },
        }));

        res.json({ data: comments, error: null });
    } catch (err) { next(err); }
});

// POST /activities/:id/comments
router.post('/:id/comments', requireAuth, async (req, res, next) => {
    try {
        const content = typeof req.body?.content === 'string' ? req.body.content.trim() : '';
        if (!content || content.length > 500) return res.status(400).json({ error: 'Comentário deve ter de 1 a 500 caracteres' });
        if (!(await visibleActivity(req.params.id, req.user.id))) return res.status(404).json({ error: 'Activity not found' });
        const result = await query(
            'INSERT INTO activity_comments (activity_id, user_id, content) VALUES ($1, $2, $3) RETURNING *',
            [req.params.id, req.user.id, content]
        );
        res.status(201).json({ data: result.rows[0], error: null });
    } catch (err) { next(err); }
});

module.exports = router;
