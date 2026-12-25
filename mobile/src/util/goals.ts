/** Metas de nutrição pelo perfil (mesmas regras do app Android: Mifflin-St Jeor + atividade + objetivo). */
export type Objective = 'weight_loss' | 'maintenance' | 'muscle_gain';

/** O banco pode ter o objetivo escrito de formas antigas. */
export function objectiveOf(value: string | null | undefined): Objective {
  const v = (value ?? '').toLowerCase();
  if (/(loss|lose|emag|perd)/.test(v)) return 'weight_loss';
  if (/(muscle|gain|massa|hipert)/.test(v)) return 'muscle_gain';
  return 'maintenance';
}

export function goalsFor(weightKg: number, heightCm: number, age: number, male: boolean, days: number, goal: Objective) {
  const bmr = 10 * weightKg + 6.25 * heightCm - 5 * age + (male ? 5 : -161);
  const mult = days <= 1 ? 1.2 : days <= 3 ? 1.375 : days <= 5 ? 1.55 : 1.725;
  const tdee = Math.round(bmr * mult);
  const calories = goal === 'weight_loss' ? Math.round(tdee * 0.8) : goal === 'muscle_gain' ? Math.round(tdee * 1.1) : tdee;
  const protein = Math.round(weightKg * (goal === 'weight_loss' ? 2.4 : goal === 'muscle_gain' ? 2.2 : 1.8));
  const fats = Math.round((calories * (goal === 'weight_loss' ? 0.25 : 0.3)) / 9);
  const carbs = Math.max(50, Math.round((calories - protein * 4 - fats * 9) / 4));
  return {
    daily_calories_target: calories, daily_protein_g: protein, daily_carbs_g: carbs, daily_fats_g: fats,
    water_target_ml: Math.round(weightKg * 35) + (days >= 4 ? 500 : 0),
  };
}

export const decimal = (s: string) => Number(s.trim().replace(',', '.'));
