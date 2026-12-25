/** Feed: curtir, comentar, denunciar e bloquear. */
import { api } from './client';
import type { Activity } from './activities';

export type FeedItem = Activity & {
  user_id: string; user_name?: string; user_avatar_url?: string | null; description?: string | null;
  likes_count?: unknown; comments_count?: unknown; liked_by_me?: boolean; photo_urls?: string[];
};
export type Comment = { id: string; content: string; created_at?: string; users?: { id: string; name?: string } };

export const getFeedPage = (before?: string) =>
  api<FeedItem[]>(`activities/feed?limit=20${before ? `&before=${encodeURIComponent(before)}` : ''}`);
export const like = (id: string) => api<{ liked: boolean }>(`activities/${id}/like`, { method: 'POST' });
export const getComments = (id: string) => api<Comment[]>(`activities/${id}/comments`);
export const addComment = (id: string, content: string) => api(`activities/${id}/comments`, { method: 'POST', body: { content } });
export const report = (type: 'post' | 'comment' | 'user', id: string, reason: string) =>
  api('safety/report', { method: 'POST', body: { target_type: type, target_id: id, reason } });
/** A mesma rota bloqueia e desbloqueia. */
export const block = (userId: string) => api(`safety/block/${userId}`, { method: 'POST' });
