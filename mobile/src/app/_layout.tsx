import { setNoCoinsHandler } from '@/api/client';
import { startAds } from '@/monetization/ads';
import { restore as restorePremium } from '@/monetization/billing';
import { refreshWallet, setWallet } from '@/monetization/wallet';
import { router, Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';
import { AppState } from 'react-native';

import { restore, useAuth } from '@/auth/auth';
import { syncQueue } from '@/api/offline';
import '@/api/tracking';
import { useLanguage } from '@/i18n';
import { colors } from '@/theme';

SplashScreen.preventAutoHideAsync();

const STACKED = ['academia', 'adicionar-alimento', 'admin', 'cadastro', 'comentarios/[id]', 'eventos', 'pessoas', 'usuario/[id]', 'metas', 'moedas', 'progresso', 'atividade/[id]', 'configuracoes', 'jejum', 'nutricao-historico', 'personal', 'social', 'treino-historico'];

export default function RootLayout() {
  const userId = useAuth().user?.id;
  useEffect(() => setNoCoinsHandler(() => router.push('/moedas' as never)), []);
  // saldo, assinatura e anúncios da conta que entrou
  useEffect(() => {
    setWallet(null);
    if (!userId) return;
    void refreshWallet().then(() => restorePremium().catch(() => {}));
    void startAds();
  }, [userId]);
  const { ready, user } = useAuth();
  const lang = useLanguage();

  useEffect(() => { void restore(); }, []);
  useEffect(() => { if (ready) void SplashScreen.hideAsync(); }, [ready]);
  useEffect(() => {
    if (!user) return;
    const sync = () => void syncQueue(user.id).catch(() => {});
    const timer = setTimeout(sync, 3000);
    const sub = AppState.addEventListener('change', (s) => { if (s === 'active') sync(); });
    return () => { clearTimeout(timer); sub.remove(); };
  }, [user]);

  if (!ready) return null;
  return (
    <>
      <StatusBar style="dark" />
      {/* key: trocar o idioma redesenha todas as telas */}
      <Stack key={lang} screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.white } }}>
        <Stack.Protected guard={!!user}>
          <Stack.Screen name="(tabs)" />
          {/* telas empilhadas: o cabeçalho traz o botão de voltar (o iPhone não tem um no aparelho) */}
          {STACKED.map((name) => (
            <Stack.Screen key={name} name={name} options={{ headerShown: true, title: '', headerShadowVisible: false, headerTintColor: colors.primary, headerBackButtonDisplayMode: 'minimal' }} />
          ))}
        </Stack.Protected>
        <Stack.Protected guard={!user}>
          <Stack.Screen name="login" />
        </Stack.Protected>
      </Stack>
    </>
  );
}
