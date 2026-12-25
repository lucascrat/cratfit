/** O banco devolve NUMERIC como texto ("5.20"): sempre converter antes de somar ou formatar. */
export const num = (v: unknown): number => {
  const n = Number(v);
  return Number.isFinite(n) ? n : 0;
};

/** Data do celular (AAAA-MM-DD). toISOString daria o dia em UTC, que no Brasil vira às 21h. */
export const localDate = (d: Date = new Date()) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

export function fmtDuration(seconds: number) {
  const s = Math.floor(num(seconds));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const sec = String(s % 60).padStart(2, '0');
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${sec}` : `${m}:${sec}`;
}

export function formatPace(seconds: number, km: number) {
  if (km < 0.01) return '--:--';
  const s = Math.round(seconds / km);
  if (s >= 3600) return '--:--';
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
}

type MealLike = { meal_items?: { calories?: unknown }[] | null };
export const mealCalories = (m: MealLike) => Math.round((m.meal_items ?? []).reduce((s, i) => s + num(i?.calories), 0));
