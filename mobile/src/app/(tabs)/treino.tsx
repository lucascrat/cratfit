import { useCallback, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { router, useFocusEffect } from 'expo-router';

import { getAssignedPlan, getWorkoutsRange, logTrainingSession } from '@/api/training';
import { useAuth } from '@/auth/auth';
import { tr } from '@/i18n';
import { naturalBreak } from '@/monetization/ads';
import { colors } from '@/theme';

export default function TreinoTab() {
  const userId = useAuth().user?.id;
  const [loading, setLoading] = useState(true);
  const [plan, setPlan] = useState<any>(null);
  const [today, setToday] = useState<any[]>([]);
  const [logging, setLogging] = useState(false);

  const [error, setError] = useState<string | null>(null);

  const fail = (e: unknown) => setError(e instanceof Error ? e.message : tr('Erro inesperado'));

  /** Sessões de hoje, do começo ao fim do dia no fuso do celular. */
  const loadToday = useCallback(async () => {
    const start = new Date(); start.setHours(0, 0, 0, 0);
    const end = new Date(); end.setHours(23, 59, 59, 999);
    setToday(await getWorkoutsRange(start.toISOString(), end.toISOString()));
  }, []);

  useFocusEffect(useCallback(() => {
    (async () => {
      try {
        const [p] = await Promise.all([getAssignedPlan(), loadToday()]);
        setPlan(p);
        setError(null);
      } catch (e) { fail(e); } finally { setLoading(false); }
    })();
  }, [loadToday]));

  const logSession = async () => {
    setLogging(true);
    setError(null);
    try {
      await logTrainingSession({});
      await loadToday();
      naturalBreak(userId);
    } catch (e) { fail(e); } finally { setLogging(false); }
  };

  if (loading) {
    return <SafeAreaView style={styles.center}><ActivityIndicator color={colors.primary} /></SafeAreaView>;
  }

  return (
    <SafeAreaView style={styles.wrap} edges={['top']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 16 }}>
        <View style={styles.titleRow}>
          <Text style={styles.title}>{tr('Treino')}</Text>
          <Pressable onPress={() => router.push('/treino-historico' as never)}>
            <Text style={styles.link}>{tr('Histórico')}</Text>
          </Pressable>
        </View>

        {error && <Text style={styles.empty}>{error}</Text>}
        <View style={styles.card}>
          <Text style={styles.cardLabel}>{tr('Plano atual')}</Text>
          <Text style={styles.cardValue}>{plan?.training_plans?.title ?? tr('Nenhum plano atribuído')}</Text>
          {plan?.training_plans?.description ? <Text style={styles.cardSub}>{plan.training_plans.description}</Text> : null}
        </View>

        <Text style={styles.section}>{tr('Sessões de hoje')}</Text>
        {today.length > 0 ? today.map((w: any, i: number) => (
          <View key={i} style={styles.meal}>
            <Text style={styles.mealName}>{w.plan_title ?? tr('Treino')}</Text>
            <Text style={styles.mealCal}>{w.created_at ? new Date(w.created_at).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) : ''}</Text>
          </View>
        )) : <Text style={styles.empty}>{tr('Nenhuma sessão registrada.')}</Text>}

        <Pressable style={styles.btn} onPress={logSession} disabled={logging}>
          <Text style={styles.btnText}>{logging ? tr('Salvando...') : tr('Registrar sessão')}</Text>
        </Pressable>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  titleRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  link: { fontSize: 14, fontWeight: '700', color: colors.primary },
  section: { fontSize: 13, fontWeight: '700', color: colors.inkSoft, textTransform: 'uppercase', letterSpacing: 0.5 },
  card: { backgroundColor: colors.mint, borderRadius: 20, padding: 16 },
  cardLabel: { fontSize: 12, color: colors.inkSoft },
  cardValue: { fontSize: 20, fontWeight: '700', color: colors.ink, marginTop: 4 },
  cardSub: { fontSize: 13, color: colors.inkSoft, marginTop: 4 },
  meal: { backgroundColor: colors.mint, borderRadius: 12, padding: 12, flexDirection: 'row', justifyContent: 'space-between' },
  mealName: { fontSize: 14, fontWeight: '600', color: colors.ink },
  mealCal: { fontSize: 14, color: colors.inkSoft },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 16 },
  btn: { backgroundColor: colors.primary, borderRadius: 999, paddingVertical: 16, alignItems: 'center' },
  btnText: { color: colors.white, fontSize: 16, fontWeight: '700' },
});
