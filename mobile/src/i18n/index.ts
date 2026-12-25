/**
 * Idiomas do app, igual ao app Android: o texto em português no código é a própria chave; en.json e es.json
 * têm {"texto em português": "tradução"}. Os dois arquivos são os mesmos do app Android (assets/i18n).
 * O idioma segue o do celular; a pessoa pode fixar outro no Perfil. Sem tradução para o idioma do celular: inglês.
 */
import { getLocales } from 'expo-localization';
import * as SecureStore from 'expo-secure-store';
import { useSyncExternalStore } from 'react';

import en from './en.json';
import es from './es.json';

export type Lang = 'pt' | 'en' | 'es';

const TABLES: Record<Exclude<Lang, 'pt'>, Record<string, string>> = { en, es };

/** Idiomas que a pessoa pode escolher, cada um escrito no próprio idioma. */
export const LANGUAGES: [Lang, string][] = [['pt', 'Português'], ['en', 'English'], ['es', 'Español']];

const KEY = 'lang';
const DEFAULT_COUNTRY: Record<Lang, string> = { pt: 'BR', en: 'US', es: 'MX' };

/** O escolhido no Perfil; senão o primeiro idioma do celular que o app tem; senão inglês. */
export function choose(deviceLanguages: string[], chosen: string | null): Lang {
  if (chosen === 'pt' || chosen === 'en' || chosen === 'es') return chosen;
  const found = deviceLanguages.map((l) => l.toLowerCase().split(/[-_]/)[0]).find((l) => l === 'pt' || l === 'en' || l === 'es');
  return (found as Lang | undefined) ?? 'en';
}

function deviceLocales() {
  try { return getLocales(); } catch { return []; }
}

function readChosen(): Lang | null {
  try { return (SecureStore.getItem(KEY) as Lang | null) ?? null; } catch { return null; }
}

let chosen: Lang | null = readChosen();
let lang: Lang = choose(deviceLocales().map((l) => l.languageTag), chosen);
const listeners = new Set<() => void>();

/** Idioma em uso (pt, en ou es). Vai no cabeçalho X-App-Language de toda chamada ao servidor. */
export function language(): Lang { return lang; }

/** Idioma fixado no Perfil; null = seguir o celular. */
export function chosenLanguage(): Lang | null { return chosen; }

/** Locale para datas e números, aproveitando o país do celular quando o idioma é o mesmo (ex.: es-AR). */
export function locale(): string {
  const same = deviceLocales().find((l) => l.languageCode === lang);
  return same?.languageTag ?? `${lang}-${DEFAULT_COUNTRY[lang]}`;
}

export function setLanguage(next: Lang | null) {
  chosen = next;
  try {
    if (next) SecureStore.setItem(KEY, next);
    else void SecureStore.deleteItemAsync(KEY);
  } catch { /* sem armazenamento: vale só até fechar o app */ }
  lang = choose(deviceLocales().map((l) => l.languageTag), next);
  listeners.forEach((l) => l());
}

/** Redesenha quem usa quando o idioma muda. */
export function useLanguage(): Lang {
  return useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, language, language);
}

/** Só para testes. */
export function __setForTest(l: Lang) { lang = l; }

const PLACEHOLDER = /\{(\d+)\}/g;

/**
 * Traduz [pt]. Use {0}, {1}… para valores. Quando a mesma palavra tem sentidos diferentes,
 * acrescente ##contexto no fim: o contexto não aparece na tela.
 */
export function tr(pt: string, ...args: unknown[]): string {
  const text = (lang === 'pt' ? undefined : TABLES[lang][pt]) ?? pt.split('##')[0];
  return args.length === 0 ? text : text.replace(PLACEHOLDER, (m, i) => (Number(i) < args.length ? String(args[Number(i)]) : m));
}

/** Só marca um texto para tradução (listas fixas, dados gravados). Traduza com tr() na hora de mostrar. */
export const trKey = (pt: string) => pt;
