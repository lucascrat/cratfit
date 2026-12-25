/** Painel admin: login por senha (ADMIN_PASS no servidor) e leitura de dados. */
import { API_URL } from './client';
import { language, tr } from '@/i18n';

export async function adminLogin(password: string): Promise<string> {
  const resp = await fetch(API_URL + 'admin/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'X-App-Language': language() },
    body: JSON.stringify({ password }),
  });
  const json = await resp.json().catch(() => null);
  if (!resp.ok) throw new Error(json?.error || tr('Erro inesperado'));
  const token = json?.data?.access_token;
  if (!token) throw new Error(tr('Erro inesperado'));
  return token;
}

async function adminGet<T>(path: string, token: string): Promise<T> {
  const resp = await fetch(API_URL + 'admin/' + path, {
    headers: { Accept: 'application/json', 'X-App-Language': language(), Authorization: `Bearer ${token}` },
  });
  const json = await resp.json().catch(() => null);
  if (!resp.ok) throw new Error(json?.error || tr('Erro inesperado'));
  return json?.data as T;
}

export async function getAdminUsers(token: string) { return adminGet<any[]>('users?limit=50', token); }
export async function getAdminExercises(token: string) { return adminGet<any[]>('exercises', token); }
export async function getAdminSponsors(token: string) { return adminGet<any[]>('sponsors', token); }
export async function getAdminVideos(token: string) { return adminGet<any[]>('videos?limit=50', token); }
export async function getAdminTrainingPlans(token: string) { return adminGet<any[]>('training-plans', token); }
