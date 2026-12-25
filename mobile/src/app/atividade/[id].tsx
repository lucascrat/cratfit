import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { router, useLocalSearchParams } from 'expo-router';

import { getActivityDetail } from '@/api/activities';
import { api } from '@/api/client';
import { useAuth } from '@/auth/auth';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Button } from '@/ui/controls';
import { RunMap } from '@/ui/run-map';
import { ShareImage } from '@/ui/share-card';
import { Splits } from '@/ui/splits';
import { splitsFrom } from '@/util/run';
import { fmtDuration, num } from '@/util/format';

export default function ActivityDetailsScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const [loading, setLoading] = useState(true);
  const [act, setAct] = useState<any>(null);
  const [error, setError] = useState<string | null>(null);

  const { user } = useAuth();
  const [analyzing, setAnalyzing] = useState(false);
  const [aiError, setAiError] = useState<string | null>(null);

  async function analyze() {
    setAnalyzing(true); setAiError(null);
    try {
      const { analysis } = await api<{ analysis: string }>(`activities/${String(id)}/analysis`, { method: 'POST', body: {} });
      setAct((a: any) => ({ ...a, ai_analysis: analysis }));
    } catch (e: any) { setAiError(e?.message ?? tr('Erro inesperado')); }
    finally { setAnalyzing(false); }
  }

  useEffect(() => {
    (async () => {
      try {
        setAct(await getActivityDetail(String(id)));
      } catch (e: any) {
        setError(e?.message ?? tr('Erro inesperado'));
      } finally {
        setLoading(false);
      }
    })();
  }, [id]);

  if (loading) {
    return <SafeAreaView style={styles.center}><ActivityIndicator color={colors.primary} /></SafeAreaView>;
  }
  if (error || !act) {
    return <SafeAreaView style={styles.center}><Text style={styles.error}>{error ?? tr('Erro inesperado')}</Text></SafeAreaView>;
  }

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 16 }}>
        <Text style={styles.title}>{act.title ?? tr('Atividade')}</Text>
        {act.description ? <Text style={styles.desc}>{act.description}</Text> : null}

        {(act.route_data?.length ?? 0) > 1 && <RunMap points={act.route_data} style={{ height: 240, borderRadius: 20 }} />}

        <View style={styles.grid}>
          <Stat label={tr('Distância')} value={`${num(act.distance_km).toFixed(2)} km`} />
          <Stat label={tr('Tempo')} value={fmtDuration(act.duration_seconds ?? 0)} />
          <Stat label={tr('Ritmo')} value={`${act.pace ?? '--'} /km`} />
          <Stat label={tr('Calorias')} value={`${act.calories ?? 0} kcal`} />
        </View>

        {num(act.elevation_gain_m) > 0 && <Stat label={tr('Subida')} value={`${Math.round(num(act.elevation_gain_m))} m`} />}
        {act.effort_level ? <Stat label={tr('Esforço')} value={`${act.effort_level}/10`} /> : null}
        <Splits splits={splitsFrom(act.route_data ?? [], 1000)} splitM={1000} />

        {act.ai_analysis ? (
          <View style={styles.notes}>
            <Text style={styles.section}>{tr('Análise do Crati')}</Text>
            <Text style={styles.desc}>{act.ai_analysis}</Text>
          </View>
        ) : act.user_id === user?.id ? <Button title={tr('Analisar com IA')} loading={analyzing} onPress={() => void analyze()} /> : null}
        {aiError && <Text style={styles.error}>{aiError}</Text>}

        <ShareImage title={act.title ?? tr('Atividade')} points={act.route_data ?? []}
          stats={[[tr('Distância'), `${num(act.distance_km).toFixed(2)} km`], [tr('Tempo'), fmtDuration(act.duration_seconds ?? 0)], [tr('Ritmo'), `${act.pace ?? '--'} /km`]]} />

        <View style={styles.row}>
          <Text style={styles.rowLabel}>{tr('Curtidas')}</Text>
          <Text style={styles.rowValue}>{act.likes_count ?? act.likes ?? 0}</Text>
        </View>
        <Pressable style={styles.row} onPress={() => router.push(`/comentarios/${String(id)}` as never)}>
          <Text style={styles.rowLabel}>{tr('Comentários')}</Text>
          <Text style={styles.rowValue}>{act.comments_count ?? 0} ›</Text>
        </Pressable>

        {act.notes ? (
          <View style={styles.notes}>
            <Text style={styles.section}>{tr('Anotações')}</Text>
            <Text style={styles.desc}>{act.notes}</Text>
          </View>
        ) : null}
      </ScrollView>
    </SafeAreaView>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <View style={styles.stat}>
      <Text style={styles.statLabel}>{label}</Text>
      <Text style={styles.statValue}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.white, padding: 24 },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  desc: { fontSize: 15, color: colors.inkSoft },
  section: { fontSize: 13, fontWeight: '700', color: colors.inkSoft, textTransform: 'uppercase', letterSpacing: 0.5 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 12 },
  stat: { backgroundColor: colors.mint, borderRadius: 16, padding: 14, minWidth: 140, flexGrow: 1 },
  statLabel: { fontSize: 12, color: colors.inkSoft },
  statValue: { fontSize: 20, fontWeight: '700', color: colors.ink, marginTop: 4 },
  row: { flexDirection: 'row', justifyContent: 'space-between', paddingVertical: 12, borderBottomWidth: 1, borderBottomColor: colors.hairline },
  rowLabel: { fontSize: 15, color: colors.ink },
  rowValue: { fontSize: 15, fontWeight: '700', color: colors.ink },
  notes: { gap: 6 },
  error: { color: colors.error, fontSize: 15, textAlign: 'center' },
});
