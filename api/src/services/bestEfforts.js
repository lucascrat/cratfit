/**
 * Melhores esforços (como no Strava): o menor tempo para cobrir cada distância em
 * qualquer trecho da rota. Mesmo algoritmo de RunMath.bestEffortSec no app Android.
 */
const { query } = require('../config/database');

// Chaves iguais ao enum Effort do app.
const EFFORTS = {
    M400: 400,
    K1: 1000,
    Mile: 1609.344,
    K5: 5000,
    K10: 10000,
    Half: 21097.5,
    Marathon: 42195,
};
const TYPES_WITH_EFFORTS = ['running', 'walking'];

const toRad = (d) => (d * Math.PI) / 180;
function haversineM(lat1, lon1, lat2, lon2) {
    const dLat = toRad(lat2 - lat1);
    const dLon = toRad(lon2 - lon1);
    const a = Math.sin(dLat / 2) ** 2 + Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
    return 6371000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

/** Melhor tempo (s) para `meters` dentro da rota; null se a rota for mais curta. */
function bestEffortSec(route, meters) {
    if (!Array.isArray(route) || route.length < 2) return null;
    const cum = new Array(route.length).fill(0);
    for (let k = 1; k < route.length; k++) {
        cum[k] = cum[k - 1] + haversineM(route[k - 1].lat, route[k - 1].lng, route[k].lat, route[k].lng);
    }
    const target = meters - 0.5;
    if (cum[cum.length - 1] < target) return null;
    const t0 = route[0].timestamp;
    const t = (k) => (route[k].elapsedMs != null ? route[k].elapsedMs : route[k].timestamp - t0) / 1000;
    let best = Infinity;
    let j = 0;
    for (let i = 0; i < route.length; i++) {
        if (j < i) j = i;
        while (j < route.length - 1 && cum[j] - cum[i] < target) j++;
        const covered = cum[j] - cum[i];
        if (covered < target) break;
        const prev = cum[j - 1] - cum[i];
        const frac = covered - prev > 0 ? Math.min(1, Math.max(0, (meters - prev) / (covered - prev))) : 1;
        const sec = t(j - 1) - t(i) + frac * (t(j) - t(j - 1));
        if (sec > 0 && sec < best) best = sec;
    }
    return best === Infinity ? null : Math.floor(best);
}

function computeEfforts(route) {
    const pts = (Array.isArray(route) ? route : [])
        .filter((p) => p && Number.isFinite(p.lat) && Number.isFinite(p.lng) && Number.isFinite(p.timestamp));
    const out = {};
    for (const [key, m] of Object.entries(EFFORTS)) {
        const s = bestEffortSec(pts, m);
        if (s != null) out[key] = s;
    }
    return out;
}

/** Tempo (s) de cada parcial completa (padrão 1 km), mais o trecho final se tiver 100 m ou mais. */
function kmSplits(route, splitM = 1000) {
    const pts = (Array.isArray(route) ? route : [])
        .filter((p) => p && Number.isFinite(p.lat) && Number.isFinite(p.lng) && Number.isFinite(p.timestamp));
    if (pts.length < 2) return [];
    const t0 = pts[0].timestamp;
    const t = (p) => (p.elapsedMs != null ? p.elapsedMs : p.timestamp - t0) / 1000;
    const out = [];
    let dist = 0;
    let lastMarkT = 0;
    for (let k = 1; k < pts.length; k++) {
        const d = haversineM(pts[k - 1].lat, pts[k - 1].lng, pts[k].lat, pts[k].lng);
        const before = dist;
        dist += d;
        while (dist >= (out.length + 1) * splitM) {
            const mark = (out.length + 1) * splitM;
            const frac = d > 0 ? (mark - before) / d : 1;
            const atT = t(pts[k - 1]) + frac * (t(pts[k]) - t(pts[k - 1]));
            out.push({ m: splitM, sec: Math.max(1, Math.round(atT - lastMarkT)) });
            lastMarkT = atT;
        }
    }
    const rest = dist - out.length * splitM;
    if (rest >= 100) out.push({ m: Math.round(rest), sec: Math.max(1, Math.round(t(pts[pts.length - 1]) - lastMarkT)) });
    return out;
}

/** Valida o que o app manda: só chaves conhecidas e segundos plausíveis. */
function sanitizeEfforts(input) {
    if (!input || typeof input !== 'object' || Array.isArray(input)) return null;
    const out = {};
    for (const [key, m] of Object.entries(EFFORTS)) {
        const v = Number(input[key]);
        // mais rápido que ~2 min/km ou mais lento que 30 min/km é erro de GPS
        if (Number.isFinite(v) && v >= (m / 1000) * 100 && v <= (m / 1000) * 1800) out[key] = Math.round(v);
    }
    return out;
}

/** Preenche best_efforts das atividades antigas (em lotes; não trava a API). */
async function backfillBestEfforts({ batch = 50, maxBatches = 200 } = {}) {
    let done = 0;
    for (let b = 0; b < maxBatches; b++) {
        const r = await query(
            `SELECT id, type, route_data FROM activities
             WHERE best_efforts IS NULL ORDER BY created_at DESC LIMIT $1`,
            [batch]
        );
        if (r.rows.length === 0) break;
        for (const row of r.rows) {
            let efforts = {};
            if (TYPES_WITH_EFFORTS.includes(row.type) && row.route_data) {
                try {
                    const route = typeof row.route_data === 'string' ? JSON.parse(row.route_data) : row.route_data;
                    efforts = computeEfforts(route);
                } catch { efforts = {}; } // rota corrompida: marca como calculada, sem esforços
            }
            await query('UPDATE activities SET best_efforts = $2 WHERE id = $1', [row.id, JSON.stringify(efforts)]);
            done++;
        }
    }
    if (done) console.log(`[efforts] calculados para ${done} atividades`);
    return done;
}

module.exports = { haversineM, EFFORTS, TYPES_WITH_EFFORTS, bestEffortSec, computeEfforts, kmSplits, sanitizeEfforts, backfillBestEfforts };
