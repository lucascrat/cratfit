/** Serviço de atividades (mesmo backend do app web). */
import { api } from './client';

export type Activity = {
  id: string;
  title?: string;
  distance_km?: number;
  calories?: number;
  duration_seconds?: number;
  pace?: string;
  created_at?: string;
  displayMapImage?: string;
  map_image_url?: string;
  isLiked?: boolean;
  likes?: number;
  user_name?: string;
  user?: { name?: string; avatar?: string };
  time?: string;
  location?: string;
  mapImage?: string;
};

export async function createActivity(payload: Record<string, unknown>): Promise<Activity> {
  return api<Activity>('activities', { method: 'POST', body: payload });
}

export async function getMyActivities(limit = 20): Promise<Activity[]> {
  return api<Activity[]>(`activities/mine?limit=${limit}`);
}

export async function getFeed(limit = 20): Promise<Activity[]> {
  return api<Activity[]>(`activities/feed?limit=${limit}`);
}

export async function getActivityDetail(id: string): Promise<any> {
  return api<any>(`activities/${id}/detail`);
}

export async function toggleLike(activityId: string): Promise<void> {
  await api(`activities/${activityId}/like`, { method: 'POST' });
}
