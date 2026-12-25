/** Serviço social/comunidades (mesmo backend do app web). */
import { api } from './client';
import type { FeedItem } from './feed';

export async function getCommunities(limit = 20) { return api<any[]>(`communities?limit=${limit}`); }
export async function getMyCommunities() { return api<any[]>('communities/mine'); }
export async function joinCommunity(id: string) { return api<any>(`communities/${id}/join`, { method: 'POST' }); }
export async function leaveCommunity(id: string) { return api<any>(`communities/${id}/leave`, { method: 'DELETE' }); }

export type Person = { id: string; name?: string; avatar_url?: string | null; level?: string | null; is_following?: boolean };
export type Profile = Person & {
  bio?: string | null; location?: string | null; followers_count?: unknown; following_count?: unknown;
  posts_count?: unknown; posts_km?: unknown; is_me?: boolean; is_blocked?: boolean;
};

export const searchPeople = (q: string) => api<Person[]>(`users/search?q=${encodeURIComponent(q)}`);
export const getProfile = (id: string) => api<Profile>(`users/${id}`);
export const getUserPosts = (id: string) => api<FeedItem[]>(`users/${id}/activities?limit=30`);
export const follow = (id: string) => api<{ following: boolean; followers_count: number }>(`users/${id}/follow`, { method: 'POST' });
export const getFollowList = (id: string, mode: 'followers' | 'following') => api<Person[]>(`users/${id}/${mode}`);

export type Event = {
  id: string; title: string; description?: string | null; event_date?: string | null; location?: string | null;
  cover_image?: string | null; max_participants?: number | null; participants_count?: unknown; joined_by_me?: boolean;
};
export const getEvents = () => api<Event[]>('events?limit=50');
export const joinEvent = (id: string) => api(`events/${id}/join`, { method: 'POST' });
export const leaveEvent = (id: string) => api(`events/${id}/leave`, { method: 'DELETE' });
