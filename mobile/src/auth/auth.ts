/**
 * Sessão da pessoa: entrar com e-mail, Google ou Apple, criar conta, sair e excluir a conta.
 * Mesmas rotas do app Android (auth/login, auth/register, auth/google) e auth/apple, novo para o iPhone.
 */
import * as AppleAuthentication from 'expo-apple-authentication';
import Constants, { ExecutionEnvironment } from 'expo-constants';
import { Platform } from 'react-native';
import { useSyncExternalStore } from 'react';

import { api, ApiError, setSessionEndedHandler } from '@/api/client';
import { tokens } from '@/api/tokens';
import { discardRun } from '@/api/tracking';
import type { AuthData, User } from '@/api/types';
import { tr } from '@/i18n';

type State = { ready: boolean; user: User | null };
let state: State = { ready: false, user: null };
const listeners = new Set<() => void>();
const set = (next: Partial<State>) => { state = { ...state, ...next }; listeners.forEach((l) => l()); };

export function useAuth(): State {
  return useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, () => state, () => state);
}

setSessionEndedHandler(() => set({ user: null }));

/** Ao abrir o app: volta logado se havia sessão guardada. */
export async function restore() {
  try { set({ user: await tokens.load(), ready: true }); }
  catch { set({ user: null, ready: true }); }
}

/** Guarda os dados novos da conta (ex.: cadastro inicial concluído). */
export async function updateUser(user: User) {
  await tokens.saveUser(user);
  set({ user });
}

async function finish(data: AuthData) {
  await tokens.save(data.session.access_token, data.session.refresh_token);
  await tokens.saveUser(data.user);
  set({ user: data.user });
}

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Mesmas regras do app Android. Devolve a mensagem de erro, ou null se está tudo certo. */
export function validate(name: string, email: string, password: string, register: boolean): string | null {
  if (!EMAIL.test(email.trim())) return tr('Informe um e-mail válido.');
  if (register && !name.trim()) return tr('Informe seu nome.');
  if (register && password.length < 8) return tr('A senha deve ter pelo menos 8 caracteres.');
  if (!password) return tr('Informe a senha.');
  return null;
}

export async function login(email: string, password: string) {
  await finish(await api<AuthData>('auth/login', { method: 'POST', auth: false, body: { email: email.trim().toLowerCase(), password } }));
}

export async function register(name: string, email: string, password: string) {
  await finish(await api<AuthData>('auth/register', {
    method: 'POST', auth: false, body: { email: email.trim().toLowerCase(), password, name: name.trim() || undefined },
  }));
}

// ---- Google ----
const extra = Constants.expoConfig?.extra ?? {};
/** No Expo Go o login do Google não existe (precisa da versão de teste do app). */
const inExpoGo = Constants.executionEnvironment === ExecutionEnvironment.StoreClient;

export const googleEnabled = Platform.OS !== 'web' && !inExpoGo && !!extra.googleWebClientId && (Platform.OS !== 'ios' || !!extra.googleIosClientId);

/** true = entrou; false = a pessoa cancelou. */
export async function loginWithGoogle(): Promise<boolean> {
  if (!googleEnabled) throw new Error(tr('Login com Google não configurado neste build.'));
  // carregado só aqui: o módulo nativo não existe no Expo Go
  // eslint-disable-next-line @typescript-eslint/no-require-imports
  const g = require('@react-native-google-signin/google-signin') as typeof import('@react-native-google-signin/google-signin');
  g.GoogleSignin.configure({ webClientId: extra.googleWebClientId, iosClientId: extra.googleIosClientId || undefined });
  try {
    if (Platform.OS === 'android') await g.GoogleSignin.hasPlayServices({ showPlayServicesUpdateDialog: true });
    const res = await g.GoogleSignin.signIn();
    if (!g.isSuccessResponse(res)) return false;
    const idToken = res.data.idToken;
    if (!idToken) throw new Error(tr('O Google não enviou o login. Tente de novo.'));
    await finish(await api<AuthData>('auth/google', { method: 'POST', auth: false, body: { id_token: idToken } }));
    return true;
  } catch (e) {
    if (g.isErrorWithCode(e) && (e.code === g.statusCodes.SIGN_IN_CANCELLED || e.code === g.statusCodes.IN_PROGRESS)) return false;
    throw e;
  }
}

// ---- Apple (só iPhone) ----
export async function appleAvailable(): Promise<boolean> {
  if (Platform.OS !== 'ios' || inExpoGo) return false; // no Expo Go o login sairia em nome do app da Expo
  try { return await AppleAuthentication.isAvailableAsync(); } catch { return false; }
}

/** true = entrou; false = a pessoa cancelou. */
export async function loginWithApple(): Promise<boolean> {
  try {
    const cred = await AppleAuthentication.signInAsync({
      requestedScopes: [AppleAuthentication.AppleAuthenticationScope.FULL_NAME, AppleAuthentication.AppleAuthenticationScope.EMAIL],
    });
    if (!cred.identityToken) throw new Error(tr('A Apple não confirmou este login. Tente de novo.'));
    // a Apple só manda o nome na primeira vez
    const name = [cred.fullName?.givenName, cred.fullName?.familyName].filter(Boolean).join(' ') || undefined;
    await finish(await api<AuthData>('auth/apple', { method: 'POST', auth: false, body: { identity_token: cred.identityToken, name } }));
    return true;
  } catch (e) {
    if ((e as { code?: string }).code === 'ERR_REQUEST_CANCELED') return false;
    throw e;
  }
}

export async function logout() {
  try { await api('auth/logout', { method: 'POST' }); } catch { /* sem internet: sai do mesmo jeito */ }
  if (googleEnabled) {
    try {
      // eslint-disable-next-line @typescript-eslint/no-require-imports
  const g = require('@react-native-google-signin/google-signin') as typeof import('@react-native-google-signin/google-signin');
      await g.GoogleSignin.signOut();
    } catch { /* não tinha entrado com o Google */ }
  }
  await discardRun(); // a corrida em andamento não passa para a próxima conta
  await tokens.clear();
  set({ user: null });
}

/** Apaga a conta e tudo dela no servidor. O servidor sempre recebe "EXCLUIR". */
export async function deleteAccount() {
  await api('users/me/delete', { method: 'POST', body: { confirm: 'EXCLUIR' } });
  await discardRun();
  await tokens.clear();
  set({ user: null });
}

export { ApiError };
