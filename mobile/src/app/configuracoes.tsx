import { useEffect, useState } from 'react';
import { ScrollView, StyleSheet, Switch, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import * as SecureStore from 'expo-secure-store';

import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Card } from '@/ui/controls';

type Settings = { darkMode: boolean; notifications: boolean; coach: boolean };

const KEY = 'app_settings';
const DEFAULTS: Settings = { darkMode: false, notifications: true, coach: false };

export default function ConfiguracoesScreen() {
  const [settings, setSettings] = useState<Settings>(DEFAULTS);
  const [loaded, setLoaded] = useState(false);

  useEffect(() => {
    (async () => {
      try {
        const raw = await SecureStore.getItemAsync(KEY);
        if (raw) setSettings({ ...DEFAULTS, ...JSON.parse(raw) });
      } catch { /* ignore */ } finally { setLoaded(true); }
    })();
  }, []);

  const update = async (patch: Partial<Settings>) => {
    const next = { ...settings, ...patch };
    setSettings(next);
    try { await SecureStore.setItemAsync(KEY, JSON.stringify(next)); } catch { /* ignore */ }
  };

  if (!loaded) return <SafeAreaView style={styles.wrap} edges={['bottom']} />;

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 16 }}>
        <Text style={styles.title}>{tr('Configurações')}</Text>

        <Card>
          <Text style={styles.cardTitle}>{tr('Aplicativo')}</Text>
          <Row label={tr('Tema Escuro')} value={settings.darkMode} onChange={(v) => update({ darkMode: v })} />
          <Row label={tr('Notificações')} value={settings.notifications} onChange={(v) => update({ notifications: v })} />
        </Card>

        <Card>
          <Text style={styles.cardTitle}>{tr('Treino')}</Text>
          <Row label={tr('Treinador Virtual (IA)')} value={settings.coach} onChange={(v) => update({ coach: v })} />
        </Card>
      </ScrollView>
    </SafeAreaView>
  );
}

function Row({ label, value, onChange }: { label: string; value: boolean; onChange: (v: boolean) => void }) {
  return (
    <View style={styles.row}>
      <Text style={styles.label}>{label}</Text>
      <Switch value={value} onValueChange={onChange} trackColor={{ true: colors.primary }} />
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  cardTitle: { fontSize: 15, fontWeight: '700', color: colors.ink, marginBottom: 8 },
  row: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', minHeight: 48 },
  label: { fontSize: 16, color: colors.ink, flex: 1 },
});
