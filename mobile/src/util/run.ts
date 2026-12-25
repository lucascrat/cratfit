/** Contas da atividade (METs, parciais) e frases faladas, como no app Android. */
import { tr } from '@/i18n';
import { haversineM } from '@/util/gps';

export type ActivityType = 'running' | 'walking' | 'cycling';
type Point = { lat: number; lng: number; elapsedMs?: number; d?: number };

export function mets(speedKmh: number, type: ActivityType) {
  if (type === 'cycling') return speedKmh < 16 ? 4 : speedKmh < 20 ? 6 : speedKmh < 24 ? 8 : speedKmh < 30 ? 10 : 12;
  const table = [[1, 1], [4, 2.5], [6, 3.5], [8, 6], [10, 9], [12, 10.5], [14, 11.8], [16, 12.8]];
  return table.find(([limit]) => speedKmh < limit)?.[1] ?? 14.5;
}

/** Taxa metabólica basal (Harris-Benedict). */
export const bmr = (weightKg: number, heightCm: number, age: number, male: boolean) =>
  male ? 66 + 13.7 * weightKg + 5 * heightCm - 6.8 * age : 655 + 9.6 * weightKg + 1.8 * heightCm - 4.7 * age;

/** Tempo (s) de cada parcial completa, interpolado no ponto exato da marca. */
export function splitsFrom(route: Point[], splitM: number): number[] {
  const splits: number[] = [];
  let distance = 0, lastMark = 0;
  for (let i = 1; i < route.length; i++) {
    const a = route[i - 1], b = route[i];
    if (a.elapsedMs == null || b.elapsedMs == null) continue;
    const before = distance;
    // atividades antigas não guardam a distância acumulada no ponto
    distance = b.d ?? distance + haversineM(a, b);
    while (splitM > 0 && distance >= (splits.length + 1) * splitM) {
      const frac = distance > before ? ((splits.length + 1) * splitM - before) / (distance - before) : 1;
      const at = a.elapsedMs + (b.elapsedMs - a.elapsedMs) * Math.min(1, Math.max(0, frac));
      splits.push(Math.max(1, Math.round((at - lastMark) / 1000)));
      lastMark = at;
    }
  }
  return splits;
}

function spoken(sec: number) {
  const h = Math.floor(sec / 3600), m = Math.floor((sec % 3600) / 60), s = Math.floor(sec % 60);
  const parts: string[] = [];
  if (h > 0) parts.push(h === 1 ? tr('1 hora') : tr('{0} horas', h));
  if (m > 0) parts.push(m === 1 ? tr('1 minuto') : tr('{0} minutos', m));
  if (s > 0 || parts.length === 0) parts.push(s === 1 ? tr('1 segundo') : tr('{0} segundos', s));
  return parts.join(tr(' e '));
}

/** "3 quilômetros. Tempo: 16 minutos e 20 segundos. Último quilômetro: ... Ritmo médio: ... por quilômetro." */
export function splitCue(count: number, splitM: number, splitSec: number, totalSec: number, distanceM: number) {
  const average = spoken(Math.round(totalSec / Math.max(0.001, distanceM / 1000)));
  if (splitM !== 1000) {
    const dist = splitM < 1000 ? tr('{0} metros', splitM) : tr('{0} quilômetros', splitM / 1000);
    return tr('Parcial {0}, {1}: {2}. Ritmo {3} por quilômetro.', count, dist, spoken(splitSec), spoken(Math.round(splitSec / (splitM / 1000))));
  }
  return [
    count === 1 ? tr('1 quilômetro. ') : tr('{0} quilômetros. ', count),
    tr('Tempo: {0}. ', spoken(totalSec)),
    tr('Último quilômetro: {0}. ', spoken(splitSec)),
    tr('Ritmo médio: {0} por quilômetro.', average),
  ].join('').trim();
}
