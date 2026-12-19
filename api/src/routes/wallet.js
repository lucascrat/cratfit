const { Router } = require('express');
const rateLimit = require('express-rate-limit');
const { query } = require('../config/database');
const { requireAuth } = require('../middleware/auth');
const wallet = require('../services/wallet');

const router = Router();

const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const NONCE_RE = /^[A-Za-z0-9_-]{16,64}$/;

const sendError = (res, next, err) => {
    if (err.status) return res.status(err.status).json({ error: err.message, code: err.code || null });
    next(err);
};

// GET /wallet — moedas e plano do usuário
router.get('/', requireAuth, async (req, res, next) => {
    try {
        let w = await wallet.getWallet(req.user.id);
        if (!w.premium && w.premium_until) {
            await wallet.refreshExpired(req.user.id);
            w = await wallet.getWallet(req.user.id);
        }
        wallet.setWalletHeaders(res, w);
        res.json({ data: w, error: null });
    } catch (err) { sendError(res, next, err); }
});

const claimLimiter = rateLimit({
    windowMs: 60 * 1000, max: 10, standardHeaders: true, legacyHeaders: false,
    keyGenerator: (req) => req.user?.id || 'anon',
    message: { error: 'Muitas tentativas. Aguarde um pouco.' },
});

// POST /wallet/reward/claim { nonce, kind } — o app terminou um vídeo premiado.
// kind: 'rewarded' (vídeo completo) ou 'rewarded_interstitial' (curto; também o padrão do app antigo).
// Sem REWARD_REQUIRE_SSV: credita na hora (até o limite diário).
// Com REWARD_REQUIRE_SSV=1: só confirma se o AdMob já avisou o servidor (o app repete até chegar).
router.post('/reward/claim', requireAuth, claimLimiter, async (req, res, next) => {
    try {
        const nonce = req.body?.nonce;
        if (typeof nonce !== 'string' || !NONCE_RE.test(nonce)) return res.status(400).json({ error: 'nonce inválido' });

        if (wallet.REQUIRE_SSV) {
            const earned = await wallet.rewardPaid(req.user.id, nonce);
            const w = await wallet.getWallet(req.user.id);
            wallet.setWalletHeaders(res, w);
            if (earned === null) return res.status(202).json({ data: { ...w, pending: true }, error: null });
            return res.json({ data: { ...w, granted: true, earned }, error: null });
        }

        // O aviso do Google pode ter chegado antes: este vídeo já pagou e não conta de novo no limite.
        if (await wallet.rewardPaid(req.user.id, nonce) === null && await wallet.rewardsToday(req.user.id) >= wallet.REWARD_DAILY_MAX) {
            return res.status(429).json({ error: 'Você já ganhou o máximo de moedas por vídeo hoje. Volte amanhã ou assine o Premium.', code: 'daily_limit' });
        }
        const granted = await wallet.grantReward(req.user.id, nonce, 'client', req.body?.kind);
        const earned = await wallet.rewardPaid(req.user.id, nonce);
        const w = await wallet.getWallet(req.user.id);
        wallet.setWalletHeaders(res, w);
        res.json({ data: { ...w, granted, earned }, error: null });
    } catch (err) { sendError(res, next, err); }
});

// GET /wallet/reward/ssv — chamada do próprio AdMob (sem login), com a recompensa assinada.
router.get('/reward/ssv', async (req, res) => {
    const raw = (req.originalUrl.split('?')[1]) || '';
    // O console do AdMob testa a URL sem parâmetros: responde 200.
    if (!raw) return res.status(200).send('ok');
    try {
        const p = await wallet.verifyAdmobCallback(raw);
        const userId = p.get('user_id');
        const nonce = p.get('custom_data');
        const tx = p.get('transaction_id');
        if (!UUID_RE.test(userId || '') || !NONCE_RE.test(nonce || '') || !tx) {
            console.warn('[ssv] parâmetros inválidos');
            return res.status(200).send('ignored'); // 200 para o AdMob não repetir
        }
        const u = await query('SELECT 1 FROM users WHERE id = $1', [userId]);
        if (!u.rows[0]) return res.status(200).send('ignored');
        if (await wallet.rewardsToday(userId) >= wallet.REWARD_DAILY_MAX) return res.status(200).send('limit');
        await wallet.grantReward(userId, nonce, 'ssv', wallet.kindOfAdUnit(p.get('ad_unit')), tx.slice(0, 128));
        res.status(200).send('ok');
    } catch (err) {
        console.error('[ssv]', err.message);
        res.status(err.status === 400 ? 400 : 500).send('error');
    }
});

const billingLimiter = rateLimit({
    windowMs: 60 * 1000, max: 20, standardHeaders: true, legacyHeaders: false,
    keyGenerator: (req) => req.user?.id || 'anon',
});

// POST /wallet/subscription/verify { purchase_token } — o app comprou (ou reabriu com assinatura ativa).
router.post('/subscription/verify', requireAuth, billingLimiter, async (req, res, next) => {
    try {
        const sub = await wallet.verifySubscription(req.user.id, req.body?.purchase_token);
        const w = await wallet.getWallet(req.user.id);
        wallet.setWalletHeaders(res, w);
        res.json({ data: { ...w, subscription: sub }, error: null });
    } catch (err) { sendError(res, next, err); }
});

module.exports = router;
