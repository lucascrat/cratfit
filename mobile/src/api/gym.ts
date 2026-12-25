/** Serviço de academia/exercícios (mesmo backend do app web). */
import { api } from './client';

export async function getMuscleGroups() { return api<any[]>('exercises/muscle-groups'); }
export async function getExercises(limit = 30) { return api<any[]>(`exercises?limit=${limit}`); }
export async function searchExercises(query: string, muscleGroupId?: string) {
  const params = new URLSearchParams();
  if (query?.trim()) params.set('search', query.trim());
  if (muscleGroupId) params.set('muscle_group_id', muscleGroupId);
  params.set('limit', '30');
  const qs = params.toString();
  return api<any[]>(`exercises${qs ? '?' + qs : ''}`);
}
