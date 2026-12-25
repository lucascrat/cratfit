/** As cinco abas do app, as mesmas do Android: Início, Corrida, Nutrição, Treino e Perfil. */
import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { Redirect, Tabs } from 'expo-router';
import type { ComponentProps } from 'react';

import { useAuth } from '@/auth/auth';
import { tr, trKey } from '@/i18n';
import { colors } from '@/theme';

type Icon = ComponentProps<typeof MaterialIcons>['name'];

const TABS: { name: string; label: string; icon: Icon }[] = [
  { name: 'index', label: trKey('Início'), icon: 'home' },
  { name: 'corrida', label: trKey('Corrida'), icon: 'directions-run' },
  { name: 'nutricao', label: trKey('Nutrição'), icon: 'restaurant' },
  { name: 'treino', label: trKey('Treino'), icon: 'fitness-center' },
  { name: 'perfil', label: trKey('Perfil'), icon: 'person' },
];

export default function TabsLayout() {
  const { user } = useAuth();
  if (user?.onboarding_completed === false) return <Redirect href={'/cadastro' as never} />;
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.inkSoft,
        tabBarStyle: { backgroundColor: colors.white, borderTopColor: colors.hairline },
        sceneStyle: { backgroundColor: colors.white },
      }}>
      {TABS.map((t) => (
        <Tabs.Screen
          key={t.name}
          name={t.name}
          options={{ title: tr(t.label), tabBarIcon: ({ color, size }) => <MaterialIcons name={t.icon} size={size} color={color as string} /> }}
        />
      ))}
    </Tabs>
  );
}
