import { Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';

import { restore, useAuth } from '@/auth/auth';
import { useLanguage } from '@/i18n';
import { colors } from '@/theme';

SplashScreen.preventAutoHideAsync();

export default function RootLayout() {
  const { ready, user } = useAuth();
  const lang = useLanguage();

  useEffect(() => { void restore(); }, []);
  useEffect(() => { if (ready) void SplashScreen.hideAsync(); }, [ready]);

  if (!ready) return null;
  return (
    <>
      <StatusBar style="dark" />
      {/* key: trocar o idioma redesenha todas as telas */}
      <Stack key={lang} screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.white } }}>
        <Stack.Protected guard={!!user}>
          <Stack.Screen name="(tabs)" />
        </Stack.Protected>
        <Stack.Protected guard={!user}>
          <Stack.Screen name="login" />
        </Stack.Protected>
      </Stack>
    </>
  );
}
