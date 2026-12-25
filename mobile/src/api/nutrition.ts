/** Serviço de nutrição (api/src/routes/nutrition.js). */
import { api, API_URL, ApiError } from './client';
import { tokens } from './tokens';
import { language, tr } from '@/i18n';
import { localDate, num } from '@/util/format';

export type Food = {
  id: string; name: string; serving_desc?: string | null; serving_g?: unknown;
  calories?: unknown; protein_g?: unknown; carbs_g?: unknown; fats_g?: unknown; fiber_g?: unknown;
};
export type MealItem = { id: string; name?: string; calories?: unknown; protein_g?: unknown; carbs_g?: unknown; fats_g?: unknown; portion_desc?: string | null };
export type Meal = { id: string; name?: string; date?: string; meal_items?: MealItem[] | null };
export type NewItem = { name: string; calories: number; protein: number; carbs: number; fats: number; fiber?: number; portion?: string; food_id?: string };
export type Goals = { daily_calories_target?: unknown; daily_protein_g?: unknown; daily_carbs_g?: unknown; daily_fats_g?: unknown; water_target_ml?: unknown };
export type Analysis = { items: NewItem[]; analysis_comment?: string };

export const getNutritionGoals = () => api<Goals | null>('nutrition/goals');
export const saveNutritionGoals = (g: Record<string, number>) => api<Goals>('nutrition/goals', { method: 'PUT', body: g });

/** A água vem ao lado de `data`, fora do envelope padrão. */
export async function getDay(date: string): Promise<{ meals: Meal[]; water: number }> {
  await api(`nutrition/goals`); // renova a sessão vencida antes da chamada direta
  const resp = await fetch(`${API_URL}nutrition/meals/daily?date=${date}`, {
    headers: { Accept: 'application/json', 'X-App-Language': language(), Authorization: `Bearer ${tokens.access()}` },
  }).catch(() => { throw new ApiError(tr('Sem conexão com o servidor. Verifique sua internet.'), 0); });
  const json = await resp.json().catch(() => null);
  if (!resp.ok) throw new ApiError(json?.error || tr('Erro inesperado'), resp.status);
  return { meals: json?.data ?? [], water: num(json?.water) };
}

export const logMeal = (name: string, items: NewItem[], date = localDate()) =>
  api('nutrition/meals', { method: 'POST', body: { name, items, date } });
export const deleteMealItem = (id: string) => api(`nutrition/meals/items/${id}`, { method: 'DELETE' });
export const saveWater = (amount_ml: number, date: string) => api('nutrition/water', { method: 'PUT', body: { amount_ml, date } });

export const searchFoods = (q: string) => api<Food[]>(`nutrition/foods/search?q=${encodeURIComponent(q)}&limit=20`);
export const popularFoods = () => api<Food[]>('nutrition/foods/popular?limit=12');
export const getMealsRange = (start: string, end: string) =>
  api<Meal[]>(`nutrition/meals/range?start=${encodeURIComponent(start)}&end=${encodeURIComponent(end)}`);

export const analyzeText = (description: string) => api<Analysis>('nutrition/analyze/text', { method: 'POST', body: { description } });
export const analyzeImage = (imageBase64: string) =>
  api<Analysis>('nutrition/analyze/image', { method: 'POST', body: { imageBase64, mimeType: 'image/jpeg' } });

/** Um alimento do banco como item de refeição (os valores do banco são por porção). */
export const fromFood = (f: Food): NewItem => ({
  food_id: f.id, name: f.name, calories: Math.round(num(f.calories)),
  protein: num(f.protein_g), carbs: num(f.carbs_g), fats: num(f.fats_g), fiber: num(f.fiber_g),
  portion: f.serving_desc ?? (f.serving_g ? `${num(f.serving_g)} g` : undefined),
});
