/**
 * Anúncios do AdMob, como no app Android: vídeos que dão moedas, tela cheia nas pausas e banner nas listas.
 * No app de teste (__DEV__) usa os blocos de teste do Google: tocar nos próprios anúncios reais pode suspender a
 * conta. Por enquanto só no Android (não existe app do AdMob para iPhone).
 */
import * as Crypto from 'expo-crypto';
import { File, Paths } from 'expo-file-system';
import { Alert, Platform } from 'react-native';
import mobileAds, {
  AdEventType, AdsConsent, InterstitialAd, RewardedAd, RewardedAdEventType, RewardedInterstitialAd, TestIds,
} from 'react-native-google-mobile-ads';

import { api } from '@/api/client';
import { tr } from '@/i18n';
import { currentWallet, setWallet, type Wallet } from './wallet';

export const ADS_SUPPORTED = Platform.OS === 'android';

const UNITS = {
  banner: __DEV__ ? TestIds.ADAPTIVE_BANNER : 'ca-app-pub-6105194579101073/7335933950',
  interstitial: __DEV__ ? TestIds.INTERSTITIAL : 'ca-app-pub-6105194579101073/4813556867',
  short: __DEV__ ? TestIds.REWARDED_INTERSTITIAL : 'ca-app-pub-6105194579101073/7978418432',
  full: __DEV__ ? TestIds.REWARDED : 'ca-app-pub-6105194579101073/4511138683',
};
export const BANNER_UNIT = UNITS.banner;
export type RewardKind = 'full' | 'short';

let starting: Promise<boolean> | null = null;
let interstitial: InterstitialAd | null = null;
const openedAt = Date.now();

/** Consentimento (exigido na Europa) e início do SDK. */
export function startAds(): Promise<boolean> {
  if (!ADS_SUPPORTED) return Promise.resolve(false);
  starting ??= (async () => {
    try {
      // sem internet ou sem mensagem criada no AdMob: segue só se o consentimento permitir
      await AdsConsent.gatherConsent().catch(() => {});
      if (!(await AdsConsent.getConsentInfo()).canRequestAds) { starting = null; return false; }
      await mobileAds().initialize();
      preloadInterstitial();
      return true;
    } catch { starting = null; return false; }
  })();
  return starting;
}

function preloadInterstitial() {
  const ad = InterstitialAd.createForAdRequest(UNITS.interstitial);
  ad.addAdEventListener(AdEventType.LOADED, () => { interstitial = ad; });
  ad.addAdEventListener(AdEventType.CLOSED, preloadInterstitial);
  ad.load();
}

/** Mostra o vídeo e devolve true se a pessoa assistiu até ganhar a recompensa. */
function show(kind: RewardKind, userId: string, nonce: string): Promise<boolean> {
  const options = { serverSideVerificationOptions: { userId, customData: nonce } };
  const ad = kind === 'full' ? RewardedAd.createForAdRequest(UNITS.full, options) : RewardedInterstitialAd.createForAdRequest(UNITS.short, options);
  return new Promise((resolve, reject) => {
    let earned = false;
    const offs: (() => void)[] = [];
    const end = (done: () => void) => { clearTimeout(timer); offs.forEach((off) => off()); done(); };
    const fail = () => end(() => reject(new Error(tr('Nenhum vídeo disponível agora. Tente de novo em instantes.'))));
    const timer = setTimeout(fail, 15000);
    offs.push(
      ad.addAdEventListener(RewardedAdEventType.LOADED, () => { clearTimeout(timer); void ad.show().catch(fail); }),
      ad.addAdEventListener(RewardedAdEventType.EARNED_REWARD, () => { earned = true; }),
      ad.addAdEventListener(AdEventType.CLOSED, () => end(() => resolve(earned))),
      ad.addAdEventListener(AdEventType.ERROR, fail),
    );
    ad.load();
  });
}

/** Assiste e credita no servidor. Devolve quantas moedas entraram (null se fechou antes do fim). */
export async function watchForCoins(kind: RewardKind, userId: string): Promise<number | null> {
  if (!(await startAds())) throw new Error(tr('Nenhum vídeo disponível agora. Tente de novo em instantes.'));
  const nonce = Crypto.randomUUID().replace(/-/g, '');
  if (!(await show(kind, userId, nonce))) return null;
  markShown(false); // não emenda outro anúncio logo depois
  // com a verificação do AdMob ligada, o crédito chega pelo servidor do Google: tenta por ~15 s
  for (let attempt = 0; attempt < 10; attempt++) {
    const wallet = await api<Wallet>('wallet/reward/claim', { method: 'POST', body: { nonce, kind: kind === 'full' ? 'rewarded' : 'rewarded_interstitial' } });
    if (!wallet.pending) { setWallet(wallet); return wallet.earned ?? 0; }
    await new Promise((r) => setTimeout(r, attempt < 3 ? 1000 : 2000));
  }
  throw new Error(tr('O vídeo ainda não foi confirmado. Suas moedas aparecem em instantes.'));
}

// ritmo dos anúncios que aparecem sozinhos: poucos, espaçados e nunca logo ao abrir o app
const pacing = () => new File(Paths.document, 'ads.json');
function shownInfo(): { day: string; count: number; last: number } {
  const day = new Date().toDateString();
  try {
    const saved = JSON.parse(pacing().textSync());
    return { day, count: saved.day === day ? saved.count : 0, last: saved.last ?? 0 };
  } catch { return { day, count: 0, last: 0 }; }
}
function markShown(counts: boolean) {
  const info = shownInfo();
  try { pacing().write(JSON.stringify({ day: info.day, count: info.count + (counts ? 1 : 0), last: Date.now() })); } catch { /* só perde o ritmo */ }
}

/** Pausa natural (salvou atividade ou treino): no plano grátis pode aparecer um anúncio de tela cheia. */
export function naturalBreak(userId: string | undefined) {
  const wallet = currentWallet();
  if (!ADS_SUPPORTED || !wallet || wallet.premium || !userId) return;
  const info = shownInfo(), now = Date.now();
  if (info.count >= 6 || now - openedAt < 2 * 60_000 || (info.last <= now && now - info.last < 4 * 60_000)) return;
  // com poucas moedas, oferece o vídeo curto que dá moedas (dá para recusar)
  if (!wallet.free_ai && wallet.coins < 3) {
    markShown(true);
    const amount = wallet.reward_amount ?? 3;
    Alert.alert(tr('Ganhe +{0} moedas', amount), tr('Assista um anúncio curto até o fim e use as moedas na IA.'), [
      { text: tr('Não, obrigado'), style: 'cancel' },
      { text: tr('Assistir'), onPress: () => void watchForCoins('short', userId).catch((e) => Alert.alert(e.message)) },
    ]);
  } else if (interstitial) {
    const ad = interstitial;
    interstitial = null;
    markShown(true);
    void ad.show().catch(preloadInterstitial);
  }
}
