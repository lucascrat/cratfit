/** Imagem da atividade para compartilhar (percurso + números). */
import * as Sharing from 'expo-sharing';
import { useRef, useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import type { ComponentRef } from 'react';
import { captureRef } from 'react-native-view-shot';

import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Button } from '@/ui/controls';
import { RouteDrawing } from '@/ui/route';

export function ShareImage({ title, stats, points }: { title: string; stats: [string, string][]; points: { lat: number; lng: number }[] }) {
  const card = useRef<ComponentRef<typeof View>>(null);
  const [busy, setBusy] = useState(false);

  async function share() {
    setBusy(true);
    try {
      const uri = await captureRef(card, { format: 'png', quality: 1 });
      await Sharing.shareAsync(uri, { mimeType: 'image/png', UTI: 'public.png' });
    } catch (e) {
      Alert.alert(tr('Erro inesperado'), e instanceof Error ? e.message : undefined);
    } finally { setBusy(false); }
  }

  return (
    <View style={{ gap: 8 }}>
      <View ref={card} collapsable={false} style={styles.card}>
        <Text style={styles.brand}>FitCrat</Text>
        <Text style={styles.title}>{title}</Text>
        <RouteDrawing points={points} />
        <View style={styles.stats}>
          {stats.map(([label, value]) => (
            <View key={label}>
              <Text style={styles.label}>{label}</Text>
              <Text style={styles.value}>{value}</Text>
            </View>
          ))}
        </View>
      </View>
      <Button kind="outline" title={tr('Compartilhar imagem')} loading={busy} onPress={() => void share()} />
    </View>
  );
}

const styles = StyleSheet.create({
  card: { backgroundColor: colors.white, borderWidth: 1, borderColor: colors.hairline, borderRadius: 20, padding: 16, gap: 10 },
  brand: { fontSize: 14, fontWeight: '700', color: colors.primary },
  title: { fontSize: 20, fontWeight: '700', color: colors.ink },
  stats: { flexDirection: 'row', justifyContent: 'space-between' },
  label: { fontSize: 12, color: colors.inkSoft },
  value: { fontSize: 20, fontWeight: '700', color: colors.ink },
});
