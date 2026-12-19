const crypto = require('crypto');
const jwt = require('jsonwebtoken');
const { query } = require('../config/database');

// ─── Regras do freemium ─────────────────────────────────────────────────────
const REWARD_COINS = parseInt(process.env.REWARD_COINS || '3', 10);          // intersticial premiado (e app antigo)
const REWARD_COINS_FULL = parseInt(process.env.REWARD_COINS_FULL || '5', 10); // vídeo premiado completo
// Blocos do AdMob (número depois da barra; não é segredo): dizem quanto vale o vídeo que o Google confirmou.
const FULL_AD_UNIT = process.env.ADMOB_REWARDED_UNIT || '4511138683';
/** Moedas por formato. Formato ausente ou desconhecido vale o menor prêmio. */
const rewardFor = (kind) => (kind === 'rewarded' ? REWARD_COINS_FULL : REWARD_COINS);
const kindOfAdUnit = (adUnit) => (String(adUnit || '').split('/').pop() === FULL_AD_UNIT ? 'rewarded' : 'rewarded_interstitial');
const REWARD_DAILY_MAX = parseInt(process.env.REWARD_DAILY_MAX || '15', 10);  // vídeos pagos por dia
// Com '1', só o AdMob (verificação do lado do servidor) dá moedas; o aviso do app não vale.
const REQUIRE_SSV = process.env.REWARD_REQUIRE_SSV === '1';
// '1' libera a IA sem moedas (ex.: app publicado mas ainda sem anúncios ativos).
const FREE_AI = process.env.FREE_AI === '1';
const PACKAGE_NAME = process.env.ANDROID_PACKAGE_NAME || 'com.fitcrat.app';
const PREMIUM_PRODUCT_ID = process.env.PREMIUM_PRODUCT_ID || 'fitcrat_premium';

const httpError = (status, message, code) => Object.assign(new Error(message), { status, code });

async function getWallet(userId) {
    const r = await query('SELECT coins, premium_until FROM users WHERE id = $1', [userId]);
    const u = r.rows[0];
    if (!u) throw httpError(404, 'User not found');
    const premium = !!u.premium_until && new Date(u.premium_until) > new Date();
    return {
        coins: u.coins,
        premium,
        premium_until: u.premium_until,
        reward_amount: REWARD_COINS,
        reward_amount_full: REWARD_COINS_FULL,
        product_id: PREMIUM_PRODUCT_ID,
        require_ssv: REQUIRE_SSV,
        free_ai: FREE_AI,
    };
}

function setWalletHeaders(res, w) {
    if (res.headersSent) return;
    res.setHeader('X-Coins', String(w.coins));
    res.setHeader('X-Premium', w.premium ? '1' : '0');
}

/**
 * Cobra 1 moeda por um recurso de IA. Premium não paga.
 * Sem moedas: responde 402 { code: 'no_coins' } e devolve false (a rota deve parar).
 * Se a rota falhar depois (status >= 400), a moeda volta.
 */
async function chargeCoin(req, res, reason) {
    if (FREE_AI) return true;
    const userId = req.user.id;
    const r = await query(
        `UPDATE users SET coins = coins - 1
         WHERE id = $1 AND coins > 0 AND (premium_until IS NULL OR premium_until <= NOW())
         RETURNING coins`,
        [userId]
    );
    if (!r.rows[0]) {
        const w = await getWallet(userId);
        if (w.premium) { setWalletHeaders(res, w); return true; }
        setWalletHeaders(res, w);
        res.status(402).json({
            error: `Você está sem moedas. Assista um vídeo premiado para ganhar até ${REWARD_COINS_FULL} moedas ou assine o Premium.`,
            code: 'no_coins',
            data: w,
        });
        return false;
    }
    const coins = r.rows[0].coins;
    setWalletHeaders(res, { coins, premium: false });
    query('INSERT INTO coin_ledger (user_id, delta, reason) VALUES ($1, -1, $2)', [userId, reason]).catch(() => {});
    res.on('finish', () => {
        if (res.statusCode < 400) return;
        query('UPDATE users SET coins = coins + 1 WHERE id = $1', [userId])
            .then(() => query('INSERT INTO coin_ledger (user_id, delta, reason) VALUES ($1, 1, $2)', [userId, `refund:${reason}`]))
            .catch((e) => console.error('[coins] estorno falhou:', e.message));
    });
    return true;
}

/** Credita um vídeo premiado uma única vez por nonce. Retorna true se creditou agora. */
async function grantReward(userId, nonce, source, kind, transactionId = null) {
    const amount = rewardFor(kind);
    const ins = await query(
        `INSERT INTO coin_rewards (user_id, nonce, transaction_id, source, amount)
         VALUES ($1, $2, $3, $4, $5) ON CONFLICT DO NOTHING RETURNING id`,
        [userId, nonce, transactionId, source, amount]
    );
    if (!ins.rows[0]) return false;
    await query('UPDATE users SET coins = coins + $2 WHERE id = $1', [userId, amount]);
    await query('INSERT INTO coin_ledger (user_id, delta, reason) VALUES ($1, $2, $3)', [userId, amount, `reward:${source}`]);
    return true;
}

/** Quanto este vídeo já pagou a este usuário (null se ainda não pagou). */
async function rewardPaid(userId, nonce) {
    const r = await query('SELECT amount FROM coin_rewards WHERE nonce = $1 AND user_id = $2', [nonce, userId]);
    return r.rows[0] ? r.rows[0].amount : null;
}

async function rewardsToday(userId) {
    const r = await query(
        `SELECT COUNT(*)::int AS n FROM coin_rewards
         WHERE user_id = $1 AND created_at >= date_trunc('day', NOW() AT TIME ZONE 'America/Sao_Paulo') AT TIME ZONE 'America/Sao_Paulo'`,
        [userId]
    );
    return r.rows[0].n;
}

// ─── Verificação do AdMob (Server-Side Verification) ────────────────────────
// O AdMob chama nossa URL com a recompensa assinada (ECDSA). As chaves públicas ficam no Google.
let adKeys = { at: 0, keys: new Map() };
async function admobKeys(force = false) {
    if (!force && Date.now() - adKeys.at < 12 * 3600 * 1000 && adKeys.keys.size) return adKeys.keys;
    const r = await fetch('https://www.gstatic.com/admob/reward/verifier-keys.json', { signal: AbortSignal.timeout(10_000) });
    if (!r.ok) throw new Error(`verifier-keys HTTP ${r.status}`);
    const data = await r.json();
    const keys = new Map((data.keys || []).map((k) => [String(k.keyId), k.pem]));
    adKeys = { at: Date.now(), keys };
    return keys;
}

/** rawQuery: a query string exatamente como chegou. Retorna os parâmetros se a assinatura confere. */
async function verifyAdmobCallback(rawQuery) {
    const idx = rawQuery.indexOf('&signature=');
    if (idx < 0) throw httpError(400, 'missing signature');
    const message = rawQuery.slice(0, idx);
    const params = new URLSearchParams(rawQuery);
    const signature = params.get('signature');
    const keyId = params.get('key_id');
    if (!signature || !keyId) throw httpError(400, 'missing signature');
    let pem = (await admobKeys()).get(keyId);
    if (!pem) pem = (await admobKeys(true)).get(keyId);
    if (!pem) throw httpError(400, 'unknown key');
    const sig = Buffer.from(signature.replace(/-/g, '+').replace(/_/g, '/'), 'base64');
    const ok = crypto.createVerify('sha256').update(message).verify(pem, sig);
    if (!ok) throw httpError(400, 'bad signature');
    return params;
}

// ─── Google Play: assinatura Premium ────────────────────────────────────────
// Conta de serviço com acesso à Google Play Developer API (JSON puro ou em base64) na variável de ambiente.
function serviceAccount() {
    const raw = process.env.GOOGLE_PLAY_SERVICE_ACCOUNT;
    if (!raw) return null;
    try {
        const text = raw.trim().startsWith('{') ? raw : Buffer.from(raw, 'base64').toString('utf-8');
        const sa = JSON.parse(text);
        return sa.client_email && sa.private_key ? sa : null;
    } catch (_) {
        console.error('[billing] GOOGLE_PLAY_SERVICE_ACCOUNT inválida');
        return null;
    }
}

let gToken = { value: null, exp: 0 };
async function googleAccessToken(sa) {
    if (gToken.value && Date.now() < gToken.exp - 60_000) return gToken.value;
    const now = Math.floor(Date.now() / 1000);
    const assertion = jwt.sign(
        { iss: sa.client_email, scope: 'https://www.googleapis.com/auth/androidpublisher', aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3600 },
        sa.private_key,
        { algorithm: 'RS256' }
    );
    const r = await fetch('https://oauth2.googleapis.com/token', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion }),
        signal: AbortSignal.timeout(15_000),
    });
    if (!r.ok) {
        console.error('[billing] token Google HTTP', r.status, (await r.text().catch(() => '')).slice(0, 200));
        throw httpError(502, 'Não foi possível falar com o Google Play.');
    }
    const data = await r.json();
    gToken = { value: data.access_token, exp: Date.now() + (data.expires_in || 3600) * 1000 };
    return gToken.value;
}

const ACTIVE_STATES = new Set(['SUBSCRIPTION_STATE_ACTIVE', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD', 'SUBSCRIPTION_STATE_CANCELED']);

/** Id da conta enviado na compra (obfuscatedAccountId): o mesmo cálculo é feito no app. */
const accountHash = (userId) => crypto.createHash('sha256').update(String(userId)).digest('hex');

/**
 * Confere o token de compra na API do Google, guarda a assinatura e atualiza premium_until.
 * Também reconhece (acknowledge) a compra; sem isso o Google estorna em 3 dias.
 */
async function verifySubscription(userId, purchaseToken) {
    const sa = serviceAccount();
    if (!sa) throw httpError(503, 'Verificação de assinatura ainda não configurada no servidor.', 'billing_unconfigured');
    if (typeof purchaseToken !== 'string' || purchaseToken.length < 10 || purchaseToken.length > 1000) throw httpError(400, 'purchase_token inválido');

    const owner = await query('SELECT user_id FROM subscriptions WHERE purchase_token = $1', [purchaseToken]);
    if (owner.rows[0] && owner.rows[0].user_id !== userId) throw httpError(409, 'Esta assinatura pertence a outra conta.', 'token_in_use');

    const token = await googleAccessToken(sa);
    const base = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${PACKAGE_NAME}/purchases`;
    const r = await fetch(`${base}/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`, {
        headers: { Authorization: `Bearer ${token}` },
        signal: AbortSignal.timeout(15_000),
    });
    if (r.status === 404 || r.status === 410 || r.status === 400) throw httpError(400, 'Compra não encontrada no Google Play.', 'invalid_token');
    if (!r.ok) {
        console.error('[billing] subscriptionsv2 HTTP', r.status, (await r.text().catch(() => '')).slice(0, 300));
        throw httpError(502, 'Não foi possível conferir a assinatura agora.');
    }
    const sub = await r.json();

    const accountId = sub.externalAccountIdentifiers?.obfuscatedExternalAccountId;
    if (accountId && accountId !== accountHash(userId)) throw httpError(409, 'Esta assinatura pertence a outra conta.', 'token_in_use');

    const item = (sub.lineItems || []).find((li) => li.productId === PREMIUM_PRODUCT_ID) || (sub.lineItems || [])[0];
    if (!item) throw httpError(400, 'Compra sem produto.', 'invalid_token');
    const expiry = item.expiryTime ? new Date(item.expiryTime) : null;
    const active = ACTIVE_STATES.has(sub.subscriptionState) && expiry && expiry > new Date();
    const autoRenewing = !!item.autoRenewingPlan?.autoRenewEnabled;

    await query(
        `INSERT INTO subscriptions (purchase_token, user_id, product_id, state, expiry_time, auto_renewing, verified_at)
         VALUES ($1, $2, $3, $4, $5, $6, NOW())
         ON CONFLICT (purchase_token) DO UPDATE SET state = $4, expiry_time = $5, auto_renewing = $6, verified_at = NOW()`,
        [purchaseToken, userId, item.productId, sub.subscriptionState, expiry, autoRenewing]
    );
    // Upgrade/renovação gera token novo que aponta para o antigo: o antigo deixa de valer.
    if (sub.linkedPurchaseToken) {
        await query(`UPDATE subscriptions SET state = 'REPLACED' WHERE purchase_token = $1 AND user_id = $2`, [sub.linkedPurchaseToken, userId]);
    }
    await query(
        `UPDATE users SET premium_until = (
            SELECT MAX(expiry_time) FROM subscriptions
            WHERE user_id = $1 AND state IN ('SUBSCRIPTION_STATE_ACTIVE','SUBSCRIPTION_STATE_IN_GRACE_PERIOD','SUBSCRIPTION_STATE_CANCELED')
        ) WHERE id = $1`,
        [userId]
    );

    if (active && sub.acknowledgementState === 'ACKNOWLEDGEMENT_STATE_PENDING') {
        const ack = await fetch(`${base}/subscriptions/${encodeURIComponent(item.productId)}/tokens/${encodeURIComponent(purchaseToken)}:acknowledge`, {
            method: 'POST',
            headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
            body: '{}',
            signal: AbortSignal.timeout(15_000),
        }).catch((e) => ({ ok: false, status: e.message }));
        if (!ack.ok) console.error('[billing] acknowledge falhou:', ack.status);
    }
    return { active, state: sub.subscriptionState, expiry_time: expiry, auto_renewing: autoRenewing };
}

/** Premium venceu mas a assinatura renova sozinha: confere de novo no Google (no máximo 1x por hora). */
async function refreshExpired(userId) {
    if (!serviceAccount()) return;
    const r = await query(
        `SELECT purchase_token FROM subscriptions
         WHERE user_id = $1 AND auto_renewing AND state <> 'REPLACED' AND verified_at < NOW() - INTERVAL '1 hour'
         ORDER BY expiry_time DESC NULLS LAST LIMIT 1`,
        [userId]
    );
    if (!r.rows[0]) return;
    try { await verifySubscription(userId, r.rows[0].purchase_token); } catch (e) { console.error('[billing] renovação:', e.message); }
}

module.exports = {
    REWARD_COINS, REWARD_DAILY_MAX, REQUIRE_SSV,
    getWallet, setWalletHeaders, chargeCoin, grantReward, rewardPaid, rewardsToday, kindOfAdUnit,
    verifyAdmobCallback, verifySubscription, refreshExpired, accountHash,
};
