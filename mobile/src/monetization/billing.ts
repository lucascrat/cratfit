/**
 * Assinatura Premium pelo Google Play. O preço vem da loja e a compra só vale depois que o servidor confere o
 * token no Google. No iPhone ainda não há assinatura (o servidor só confere compras do Google).
 */
import * as Crypto from 'expo-crypto';
import {
  fetchProducts, finishTransaction, getAvailablePurchases, initConnection, purchaseErrorListener, purchaseUpdatedListener,
  requestPurchase, type Purchase,
} from 'expo-iap';
import { Platform } from 'react-native';

import { api } from '@/api/client';
import { tr } from '@/i18n';
import { setWallet, type Wallet } from './wallet';

export const PREMIUM_SUPPORTED = Platform.OS === 'android';

export type Offer = { price: string; productId: string; offerToken: string };

async function verify(purchase: Purchase): Promise<boolean> {
  if (!purchase.purchaseToken) return false;
  const wallet = await api<Wallet>('wallet/subscription/verify', { method: 'POST', body: { purchase_token: purchase.purchaseToken } });
  setWallet(wallet);
  await finishTransaction({ purchase, isConsumable: false }).catch(() => {});
  return wallet.premium;
}

/** Busca o plano na loja. null: app fora da Play Store ou produto não criado. */
export async function getOffer(productId: string): Promise<Offer | null> {
  if (!PREMIUM_SUPPORTED) return null;
  try {
    await initConnection();
    const products = await fetchProducts({ skus: [productId], type: 'subs' });
    const product = products?.[0];
    const offer = product && 'subscriptionOffers' in product ? product.subscriptionOffers?.[0] : undefined;
    return product && offer?.offerTokenAndroid ? { price: product.displayPrice, productId, offerToken: offer.offerTokenAndroid } : null;
  } catch { return null; }
}

/** Ouve o resultado das compras enquanto a tela está aberta. */
export function listenPurchases(onMessage: (text: string) => void) {
  const updated = purchaseUpdatedListener((purchase) => {
    if (purchase.purchaseState === 'pending') { onMessage(tr('Pagamento pendente. O Premium é liberado assim que o Google confirmar.')); return; }
    verify(purchase)
      .then((premium) => onMessage(premium ? tr('Premium ativado! Aproveite sem anúncios.') : tr('Compra recebida, aguardando confirmação.')))
      .catch((e) => onMessage(e instanceof Error ? e.message : tr('Não foi possível confirmar a assinatura.')));
  });
  const failed = purchaseErrorListener((error) => {
    if (error.code !== 'user-cancelled') onMessage(tr('A compra não foi concluída ({0}).', String(error.code)));
  });
  return () => { updated.remove(); failed.remove(); };
}

export async function subscribe(offer: Offer, userId: string) {
  // mesmo cálculo do servidor: liga a compra a esta conta
  const account = await Crypto.digestStringAsync(Crypto.CryptoDigestAlgorithm.SHA256, userId);
  await requestPurchase({
    type: 'subs',
    request: { google: { skus: [offer.productId], subscriptionOffers: [{ sku: offer.productId, offerToken: offer.offerToken }], obfuscatedAccountId: account } },
  });
}

/** Assinaturas que o Google diz que esta conta tem (renovação, reinstalação). Devolve quantas achou. */
export async function restore(): Promise<number> {
  if (!PREMIUM_SUPPORTED) return 0;
  await initConnection();
  const owned = (await getAvailablePurchases()).filter((p) => p.purchaseState === 'purchased');
  for (const purchase of owned) await verify(purchase);
  return owned.length;
}
