/** Personal trainer virtual (IA) — mesmo endpoint do app web. */
import { api } from './client';

export type ChatMessage = { role: 'user' | 'assistant'; content: string };

export async function chatWithPersonal(messages: ChatMessage[]): Promise<string> {
  const res = await api<{ message: string }>('ai/personal/chat', { method: 'POST', body: { messages } });
  return res.message;
}
