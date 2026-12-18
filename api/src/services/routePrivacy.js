/**
 * Privacidade do mapa: quem não é o dono não vê os primeiros nem os últimos 200 m do
 * percurso, para a rota pública não mostrar onde a pessoa mora.
 * Mesma regra de RoutePrivacy no app Android (imagem e vídeo do post).
 */
const { haversineM, kmSplits } = require('./bestEfforts');

const HIDDEN_M = 200;

const validPoints = (route) => (Array.isArray(route) ? route : [])
    .filter((p) => p && Number.isFinite(p.lat) && Number.isFinite(p.lng) && Number.isFinite(p.timestamp));

/** Rota sem as pontas. Vazia se o percurso for curto demais para esconder as duas. */
function publicRoute(route) {
    const pts = validPoints(route);
    if (pts.length < 2) return [];
    const cum = [0];
    for (let k = 1; k < pts.length; k++) {
        cum.push(cum[k - 1] + haversineM(pts[k - 1].lat, pts[k - 1].lng, pts[k].lat, pts[k].lng));
    }
    const total = cum[cum.length - 1];
    const visible = pts.filter((_, k) => cum[k] >= HIDDEN_M && cum[k] <= total - HIDDEN_M);
    return visible.length >= 2 ? visible : [];
}

/** Parciais pela rota inteira (a rota cortada daria números errados), ajustadas ao cronômetro. */
function publicSplits(route, type, durationSec) {
    const pts = validPoints(route);
    if (pts.length < 2) return [];
    const last = pts[pts.length - 1];
    const end = (last.elapsedMs != null ? last.elapsedMs : last.timestamp - pts[0].timestamp) / 1000;
    const f = end > 0 && durationSec > 0 ? durationSec / end : 1;
    const scale = f >= 0.5 && f <= 2 ? f : 1;
    return kmSplits(pts, type === 'cycling' ? 5000 : 1000)
        .map((s) => ({ m: s.m, sec: Math.max(1, Math.round(s.sec * scale)) }));
}

/** Troca a rota da atividade pela versão que os outros podem ver. */
function hideRouteEnds(act) {
    act.splits = publicSplits(act.route_data, act.type, act.duration_seconds);
    if (act.route_data) act.route_data = publicRoute(act.route_data);
    return act;
}

module.exports = { HIDDEN_M, publicRoute, publicSplits, hideRouteEnds };
