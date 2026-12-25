/** Saldo de moedas e Premium. Quem cobra e credita é o servidor; aqui só acompanhamos. */
import { useSyncExternalStore } from 'react';

import { api } from '@/api/client';

export type Wallet = {
  coins: number; premium: boolean; premium_until?: string | null; product_id?: string | null;
  reward_amount?: number; reward_amount_full?: number; free_ai?: boolean; earned?: number; pending?: boolean;
};

let wallet: Wallet | null = null;
const listeners = new Set<() => void>();

export function setWallet(next: Wallet | null) {
  wallet = next;
  listeners.forEach((l) => l());
}
export const currentWallet = () => wallet;
export const useWallet = () => useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, currentWallet, currentWallet);

export async function refreshWallet() {
  try { setWallet(await api<Wallet>('wallet')); } catch { /* sem internet: fica o que já tinha */ }
}
