/**
 * Conversa com o servidor do FitCrat (o mesmo do app Android). Toda chamada leva o token da sessão e o idioma
 * (X-App-Language). Token vencido: renova uma vez com o refresh token e repete a chamada.
 */
import Constants from 'expo-constants';

import { language, tr } from '@/i18n';
import { tokens } from './tokens';

export const API_URL: string = (Constants.expoConfig?.extra?.apiUrl as string | undefined) ?? 'https://fitcrat-api.appbr.pro/api/v1/';
export const SITE_URL: string = (Constants.expoConfig?.extra?.siteUrl as string | undefined) ?? 'https://fitcrat-api.appbr.pro';

/** Página do site (termos, privacidade) no idioma do app. */
export const sitePage = (path: string) => `${SITE_URL}${path}?lang=${language()}`;

export class ApiError extends Error {
  constructor(message: string, readonly status: number) { super(message); }
}

/** Chamado quando a sessão termina de vez (refresh recusado): volta para o login. */
let onSessionEnded: () => void = () => {};
export function setSessionEndedHandler(fn: () => void) { onSessionEnded = fn; }

let refreshing: Promise<string | null> | null = null;

/** Novo access token, ou null. Só apaga a sessão se o servidor recusar o refresh token. */
function refresh(): Promise<string | null> {
  refreshing ??= (async () => {
    const refreshToken = tokens.refresh();
    if (!refreshToken) return null;
    try {
      const resp = await fetch(API_URL + 'auth/refresh', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-App-Language': language() },
        body: JSON.stringify({ refresh_token: refreshToken }),
      });
      if (resp.status === 401 || resp.status === 403) { await tokens.clear(); onSessionEnded(); return null; }
      if (!resp.ok) return null;
      const data = (await resp.json())?.data;
      if (!data?.access_token) return null;
      await tokens.save(data.access_token, data.refresh_token);
      return data.access_token as string;
    } catch { return null; }
  })().finally(() => { refreshing = null; });
  return refreshing;
}

/** Chamado quando um recurso de IA é recusado por falta de moedas. */
let onNoCoins: () => void = () => {};
export function setNoCoinsHandler(fn: () => void) { onNoCoins = fn; }

type Options = { method?: string; body?: unknown; auth?: boolean };

/** Chama a API e devolve o campo data. Em erro lança ApiError com a mensagem do servidor (já traduzida por ele). */
export async function api<T>(path: string, { method = 'GET', body, auth = true }: Options = {}): Promise<T> {
  const form = body instanceof FormData; // envio de arquivo: o fetch define o Content-Type
  const send = (token: string | null) => fetch(API_URL + path, {
    method,
    headers: {
      Accept: 'application/json',
      'X-App-Language': language(),
      ...(body !== undefined && !form ? { 'Content-Type': 'application/json' } : {}),
      ...(auth && token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: form ? (body as FormData) : body !== undefined ? JSON.stringify(body) : undefined,
  });

  let resp: Response;
  try {
    const sent = auth ? tokens.access() : null;
    resp = await send(sent);
    if (resp.status === 401 && auth && !path.startsWith('auth/')) {
      // outra chamada pode já ter renovado enquanto esta estava no ar
      const current = tokens.access();
      const token = current && current !== sent ? current : await refresh();
      if (token) resp = await send(token);
    }
  } catch {
    throw new ApiError(tr('Sem conexão com o servidor. Verifique sua internet.'), 0);
  }

  let json: { data?: T; error?: string | null } | null = null;
  try { json = await resp.json(); } catch { /* resposta sem JSON */ }
  if (resp.status === 402 && (json as { code?: string } | null)?.code === 'no_coins') onNoCoins();
  if (!resp.ok) throw new ApiError(json?.error || tr('Erro inesperado'), resp.status);
  return json?.data as T;
}
