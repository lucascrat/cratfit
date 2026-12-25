/**
 * Filtro das leituras do GPS nativo (Android: provedor combinado do Google; iPhone: Core Location).
 * Sem importações, para o teste rodar direto no Node.
 */
export type Fix = { lat: number; lng: number; timestamp: number; accuracy: number; speed?: number };

export function haversineM(a: { lat: number; lng: number }, b: { lat: number; lng: number }) {
  const rad = Math.PI / 180;
  const x = Math.sin(((b.lat - a.lat) * rad) / 2) ** 2 +
    Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(((b.lng - a.lng) * rad) / 2) ** 2;
  return 2 * 6371000 * Math.asin(Math.sqrt(x));
}

/**
 * Decide se a leitura entra no percurso. Devolve null quando deve ser ignorada, ou a distância (m) e o
 * tempo (s) desde o último ponto aceito. `gap`: primeiro ponto depois de uma pausa (não soma distância).
 */
export function acceptFix(last: { lat: number; lng: number; timestamp: number } | undefined, fix: Fix, cycling: boolean, gap: boolean) {
  // sinal fraco; o primeiro ponto tolera um pouco mais
  if (fix.accuracy > (last ? 35 : 40)) return null;
  if (!last || gap) return { step: 0, dt: 0 };
  const step = haversineM(last, fix);
  const dt = (fix.timestamp - last.timestamp) / 1000;
  // andou menos que o ruído da própria leitura
  if (dt <= 0 || step < Math.min(10, Math.max(3, fix.accuracy * 0.8))) return null;
  // o chip mede a velocidade pelo efeito Doppler: se diz que está parado, é deriva
  if (fix.speed != null && fix.speed < 0.4 && step < Math.max(15, fix.accuracy * 1.5)) return null;
  // salto impossível
  if (step / dt > (cycling ? 25 : 12.5)) return null;
  return { step, dt };
}
