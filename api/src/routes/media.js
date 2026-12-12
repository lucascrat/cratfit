const { Router } = require('express');
const { getObject, isConfigured } = require('../config/r2api');

/**
 * GET /media/<chave> — entrega um arquivo do R2 (quando o bucket não tem endereço público).
 * Suporta Range (o player de vídeo pede pedaços) e cache longo (as chaves nunca mudam).
 */
const router = Router();

// Só as pastas que o app grava; nada de "..", nada de outras pastas do bucket.
const ALLOWED = /^(avatars|posts|meals|videos|exercises|sponsors|gym)\/[A-Za-z0-9._\-\/]+$/;

router.get(/^\/(.+)$/, async (req, res, next) => {
    try {
        const key = decodeURIComponent(req.params[0]);
        if (!ALLOWED.test(key) || key.includes('..')) return res.status(404).json({ error: 'Not found' });
        if (!isConfigured()) return res.status(503).json({ error: 'Armazenamento indisponível' });

        const range = typeof req.headers.range === 'string' && /^bytes=\d*-\d*$/.test(req.headers.range) ? req.headers.range : null;
        let obj;
        try {
            obj = await getObject(key, range);
        } catch (err) {
            const status = err.$metadata?.httpStatusCode;
            if (status === 404 || err.name === 'NoSuchKey') return res.status(404).json({ error: 'Not found' });
            if (status === 416) return res.status(416).end();
            throw err;
        }

        res.setHeader('Content-Type', obj.ContentType || 'application/octet-stream');
        res.setHeader('Cache-Control', 'public, max-age=31536000, immutable');
        res.setHeader('Accept-Ranges', 'bytes');
        if (obj.ETag) res.setHeader('ETag', obj.ETag);
        if (obj.ContentLength != null) res.setHeader('Content-Length', String(obj.ContentLength));
        if (range && obj.ContentRange) {
            res.status(206);
            res.setHeader('Content-Range', obj.ContentRange);
        }
        obj.Body.on('error', (e) => { console.error('[media] stream:', e.message); res.destroy(e); });
        obj.Body.pipe(res);
    } catch (err) { next(err); }
});

module.exports = router;
