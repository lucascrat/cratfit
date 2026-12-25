/** Moedas e Premium: ganhar assistindo vídeos, ou assinar para liberar a IA e tirar os anúncios. */
import { useCallback, useEffect, useState } from 'react';
import { ScrollView, StyleSheet, Text } from 'react-native';
import { AdsConsent } from 'react-native-google-mobile-ads';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useFocusEffect } from 'expo-router';

import { useAuth } from '@/auth/auth';
import { locale, tr } from '@/i18n';
import { ADS_SUPPORTED, watchForCoins, type RewardKind } from '@/monetization/ads';
import { getOffer, listenPurchases, PREMIUM_SUPPORTED, restore, subscribe, type Offer } from '@/monetization/billing';
import { refreshWallet, useWallet } from '@/monetization/wallet';
import { colors } from '@/theme';
import { Button, Card } from '@/ui/controls';
import { openSite } from '@/ui/terms';

export default function CoinsScreen() {
  const { user } = useAuth();
  const wallet = useWallet();
  const [offer, setOffer] = useState<Offer | null>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [privacy, setPrivacy] = useState(false);
  const productId = wallet?.product_id;

  useFocusEffect(useCallback(() => { void refreshWallet(); }, []));
  useEffect(() => listenPurchases(setMessage), []);
  useEffect(() => { if (productId) void getOffer(productId).then(setOffer); }, [productId]);
  useEffect(() => {
    if (ADS_SUPPORTED) AdsConsent.getConsentInfo().then((i) => setPrivacy(String(i.privacyOptionsRequirementStatus) === 'REQUIRED')).catch(() => {});
  }, []);

  async function run(key: string, action: () => Promise<unknown>) {
    setBusy(key); setMessage(null);
    try { await action(); }
    catch (e) { setMessage(e instanceof Error ? e.message : tr('Erro inesperado')); }
    finally { setBusy(null); }
  }

  const watch = (kind: RewardKind) => run(kind, async () => {
    const earned = await watchForCoins(kind, user!.id);
    setMessage(earned == null ? tr('Assista o vídeo até o fim para ganhar as moedas.') : tr('Você ganhou {0} moedas!', earned));
  });

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <Text style={styles.title}>{wallet?.premium ? tr('FitCrat Premium') : tr('{0} moedas', wallet?.coins ?? 0)}</Text>
        <Text style={styles.soft}>{wallet?.premium ? tr('IA ilimitada e sem anúncios') : tr('Cada análise por IA gasta 1 moeda.')}</Text>
        {wallet?.premium && wallet.premium_until ? <Text style={styles.soft}>{tr('Assinatura válida até {0}', new Date(wallet.premium_until).toLocaleDateString(locale()))}</Text> : null}
        {message && <Text style={styles.message} accessibilityRole="alert">{message}</Text>}

        {!wallet?.premium && ADS_SUPPORTED && (
          <Card style={{ gap: 8 }}>
            <Text style={styles.cardTitle}>{tr('Ganhe moedas grátis')}</Text>
            <Button title={tr('Assistir vídeo: +{0} moedas', wallet?.reward_amount_full ?? 5)} loading={busy === 'full'} disabled={!!busy} onPress={() => void watch('full')} />
            <Button kind="outline" title={tr('Anúncio curto: +{0} moedas', wallet?.reward_amount ?? 3)} loading={busy === 'short'} disabled={!!busy} onPress={() => void watch('short')} />
          </Card>
        )}

        {!wallet?.premium && PREMIUM_SUPPORTED && (
          <Card style={{ gap: 8 }}>
            <Text style={styles.cardTitle}>{tr('FitCrat Premium')}</Text>
            <Text style={styles.soft}>{tr('IA ilimitada e sem anúncios')}</Text>
            <Button title={offer ? tr('Assinar por {0}/mês', offer.price) : tr('Assinar')} loading={busy === 'buy'} disabled={!!busy}
              onPress={() => {
                if (offer) void run('buy', () => subscribe(offer, user!.id));
                else setMessage(tr('A assinatura fica disponível quando o app estiver publicado na Play Store.'));
              }} />
            <Button kind="text" title={tr('Já assinei: restaurar compra')} disabled={!!busy}
              onPress={() => void run('restore', async () => { if (!(await restore())) setMessage(tr('Nenhuma assinatura encontrada nesta conta do Google.')); })} />
            <Text style={styles.soft}>{tr('Cobrança mensal pelo Google Play. Renova automaticamente; cancele quando quiser em Google Play › Assinaturas.')}</Text>
          </Card>
        )}

        <Button kind="text" title={tr('Termos de uso')} onPress={() => openSite('/termos')} />
        <Button kind="text" title={tr('Política de privacidade')} onPress={() => openSite('/privacidade')} />
        {privacy && <Button kind="text" title={tr('Opções de privacidade dos anúncios')} onPress={() => void AdsConsent.showPrivacyOptionsForm().catch(() => {})} />}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  title: { fontSize: 28, fontWeight: '700', color: colors.ink },
  cardTitle: { fontSize: 17, fontWeight: '700', color: colors.ink },
  soft: { fontSize: 13, color: colors.inkSoft },
  message: { fontSize: 15, fontWeight: '700', color: colors.primary },
});
