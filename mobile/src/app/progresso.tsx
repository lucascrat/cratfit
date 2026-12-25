/** Progresso: totais, últimas 8 semanas e melhores marcas. */
import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { api } from '@/api/client';
import { tr, trKey } from '@/i18n';
import { colors } from '@/theme';
import { Card } from '@/ui/controls';
import { fmtDuration, num } from '@/util/format';

type Row = { id: string; distance_km?: unknown; duration_seconds?: unknown; created_at: string; best_efforts?: Record<string, number> };
const EFFORTS: Record<string, string> = { M400: '400 m', K1: '1 km', Mile: trKey('1 milha'), K5: '5 km', K10: '10 km', Half: trKey('Meia maratona'), Marathon: trKey('Maratona') };
const TYPES = [['running', trKey('Corrida')], ['walking', trKey('Caminhada')], ['cycling', trKey('Ciclismo')]] as const;

export default function ProgressScreen() {
  const [type, setType] = useState<string>('running');
  const [rows, setRows] = useState<Row[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    api<Row[]>(`activities/stats?type=${type}`)
      .then((r) => { if (alive) { setRows(r ?? []); setError(null); } })
      .catch((e) => { if (alive) { setRows([]); setError(e instanceof Error ? e.message : tr('Erro inesperado')); } });
    return () => { alive = false; };
  }, [type]);

  // semanas começando na segunda-feira, da mais antiga para a atual
  const monday = new Date(); monday.setHours(0, 0, 0, 0); monday.setDate(monday.getDate() - ((monday.getDay() + 6) % 7));
  const weeks = Array.from({ length: 8 }, (_, i) => {
    const start = new Date(monday); start.setDate(start.getDate() - (7 - i) * 7);
    const end = new Date(start); end.setDate(end.getDate() + 7);
    const km = (rows ?? []).filter((r) => { const d = new Date(r.created_at); return d >= start && d < end; }).reduce((s, r) => s + num(r.distance_km), 0);
    return { label: `${start.getDate()}/${start.getMonth() + 1}`, km };
  });
  const max = Math.max(1, ...weeks.map((w) => w.km));
  const best: Record<string, number> = {};
  for (const r of rows ?? []) for (const [k, v] of Object.entries(r.best_efforts ?? {})) if (!best[k] || v < best[k]) best[k] = v;

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <Text style={styles.title}>{tr('Progresso')}</Text>
        <View style={{ flexDirection: 'row', gap: 8 }}>
          {TYPES.map(([v, label]) => (
            <Pressable key={v} onPress={() => { if (v !== type) { setRows(null); setType(v); } }} style={[styles.chip, v === type && styles.chipOn]}>
              <Text style={{ color: v === type ? colors.white : colors.ink, fontWeight: '600' }}>{tr(label)}</Text>
            </Pressable>
          ))}
        </View>
        {error && <Text style={{ color: colors.error }}>{error}</Text>}
        {rows === null ? <ActivityIndicator color={colors.primary} /> : (
          <>
            <Card>
              <Text style={styles.big}>{rows.reduce((s, r) => s + num(r.distance_km), 0).toFixed(1)} km</Text>
              <Text style={styles.soft}>{rows.length} {tr('Atividades')} • {fmtDuration(rows.reduce((s, r) => s + num(r.duration_seconds), 0))}</Text>
            </Card>
            <Card>
              <View style={{ flexDirection: 'row', alignItems: 'flex-end', height: 150, gap: 6 }}>
                {weeks.map((w) => (
                  <View key={w.label} style={{ flex: 1, alignItems: 'center', justifyContent: 'flex-end' }}>
                    <Text style={styles.tiny}>{w.km ? w.km.toFixed(0) : ''}</Text>
                    <View style={{ width: '100%', height: Math.max(3, (w.km / max) * 110), borderRadius: 4, backgroundColor: colors.primary }} />
                    <Text style={styles.tiny}>{w.label}</Text>
                  </View>
                ))}
              </View>
            </Card>
            {Object.keys(best).length > 0 && (
              <Card style={{ gap: 6 }}>
                <Text style={styles.cardTitle}>{tr('Melhores marcas')}</Text>
                {Object.entries(best).sort((a, b) => a[1] - b[1]).map(([k, v]) => (
                  <View key={k} style={{ flexDirection: 'row', justifyContent: 'space-between' }}>
                    <Text style={styles.soft}>{tr(EFFORTS[k] ?? k)}</Text><Text style={styles.cardTitle}>{fmtDuration(v)}</Text>
                  </View>
                ))}
              </Card>
            )}
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  big: { fontSize: 32, fontWeight: '700', color: colors.ink },
  soft: { fontSize: 13, color: colors.inkSoft },
  tiny: { fontSize: 10, color: colors.inkSoft },
  cardTitle: { fontSize: 15, fontWeight: '700', color: colors.ink },
  chip: { paddingVertical: 8, paddingHorizontal: 14, borderRadius: 999, borderWidth: 1, borderColor: colors.hairline },
  chipOn: { backgroundColor: colors.primary, borderColor: colors.primary },
});
