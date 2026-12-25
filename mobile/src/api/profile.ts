/** Perfil de condicionamento (training/profile) e dados da conta (users/me). */
import { File } from 'expo-file-system';

import { api } from './client';
import type { User } from './types';

export type FitnessProfile = {
  fitness_level?: string | null; primary_goal?: string | null; weight_kg?: unknown; height_cm?: unknown;
  birth_date?: string | null; gender?: string | null; weekly_training_days?: number | null;
};

export const getFitnessProfile = () => api<FitnessProfile | null>('training/profile');
export const saveFitnessProfile = (p: Record<string, unknown>) => api<FitnessProfile>('training/profile', { method: 'PUT', body: p });
export const updateMe = (body: Partial<User>) => api<User>('users/me', { method: 'PUT', body });

/** Envia a foto e grava o endereço dela na conta. O servidor responde o link em `data`. */
export async function uploadAvatar(uri: string) {
  const form = new FormData();
  form.append('file', new File(uri) as unknown as Blob, 'avatar.jpg');
  const url = await api<string>('upload/avatar', { method: 'POST', body: form });
  return updateMe({ avatar_url: url });
}
