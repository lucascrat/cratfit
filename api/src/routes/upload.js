const { Router } = require('express');
const { requireAuth } = require('../middleware/auth');
const { imageUpload, videoUpload, mediaUpload, single } = require('../middleware/upload');
const storage = require('../services/storageService');

const router = Router();

/**
 * Todas as rotas guardam no R2 e respondem { url, data, publicUrl } com o mesmo link
 * (data/publicUrl mantêm compatibilidade com clientes antigos).
 * Se o R2 falhar, respondem 503 — nunca "ok" com link vazio.
 */
const handler = (fn) => async (req, res, next) => {
    try {
        if (!req.file) return res.status(400).json({ error: 'Nenhum arquivo enviado' });
        const url = await fn(req);
        res.status(201).json({ url, data: url, publicUrl: url, error: null });
    } catch (err) { next(err); }
};

// Usuário
router.post('/avatar', requireAuth, single(imageUpload), handler((req) => storage.uploadAvatar(req.user.id, req.file)));
router.post('/activity-image', requireAuth, single(imageUpload), handler((req) => storage.uploadActivityImage(req.user.id, req.file)));
router.post('/meal-photo', requireAuth, single(imageUpload), handler((req) => storage.uploadMealPhoto(req.user.id, req.file)));
router.post('/activity-video', requireAuth, single(videoUpload), handler((req) => storage.uploadActivityVideo(req.user.id, req.file)));

// Admin / conteúdo do app
router.post('/exercise-gif', requireAuth, single(mediaUpload), handler((req) => storage.uploadGeneric('exercises', req.file)));
router.post('/sponsor-image', requireAuth, single(imageUpload), handler((req) => storage.uploadGeneric('sponsors', req.file)));
router.post('/gym-image', requireAuth, single(imageUpload), handler((req) => storage.uploadGeneric('gym', req.file)));

module.exports = router;
