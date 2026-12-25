/** Tokens da sessão e usuário guardados no armazenamento seguro do celular (Keychain no iPhone, Keystore no Android). */
import * as SecureStore from 'expo-secure-store';

import type { User } from './types';

const ACCESS = 'access_token';
const REFRESH = 'refresh_token';
const USER = 'user';

let access: string | null = null;
let refreshToken: string | null = null;

export const tokens = {
  access: () => access,
  refresh: () => refreshToken,

  /** Lê o que ficou guardado ao abrir o app. */
  async load(): Promise<User | null> {
    [access, refreshToken] = await Promise.all([SecureStore.getItemAsync(ACCESS), SecureStore.getItemAsync(REFRESH)]);
    if (!access && !refreshToken) return null;
    try {
      const raw = await SecureStore.getItemAsync(USER);
      return raw ? (JSON.parse(raw) as User) : null;
    } catch { return null; }
  },

  async save(a: string, r?: string) {
    access = a;
    if (r) refreshToken = r;
    await Promise.all([SecureStore.setItemAsync(ACCESS, a), r ? SecureStore.setItemAsync(REFRESH, r) : null]);
  },

  async saveUser(u: User) { await SecureStore.setItemAsync(USER, JSON.stringify(u)); },

  async clear() {
    access = null;
    refreshToken = null;
    await Promise.all([ACCESS, REFRESH, USER].map((k) => SecureStore.deleteItemAsync(k)));
  },
};
