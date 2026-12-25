/** Serviço de treino (mesmo backend do app web). */
import { api } from './client';

export async function getFitnessProfile() { return api<any>('training/profile'); }
export async function getAssignedPlan() { return api<any>('training/assigned'); }
export async function getDailyWorkouts(date: string) { return api<any>(`training/log/daily?date=${date}`); }
export async function logTrainingSession(payload: any) { return api<any>('training/log', { method: 'POST', body: payload }); }
export async function getTrainingPlansByCategory(category: string) { return api<any>(`training/plans?category=${encodeURIComponent(category)}`); }
export async function getWorkoutsRange(start: string, end: string) { return api<any[]>(`training/log/range?start=${encodeURIComponent(start)}&end=${encodeURIComponent(end)}`); }
