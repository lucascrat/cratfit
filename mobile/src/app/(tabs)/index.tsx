import { Fragment, useCallback, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { router, useFocusEffect } from 'expo-router';

import { getMyActivities, type Activity } from '@/api/activities';
import { getFeedPage, type FeedItem } from '@/api/feed';
import { FeedCard } from '@/ui/feed-card';
import { AdBanner } from '@/ui/ad-banner';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { formatPace, num } from '@/util/format';

export default function HomeTab() {
  const [loading, setLoading] = useState(true);
  const [activities, setActivities] = useState<Activity[]>([]);
  const [feed, setFeed] = useState<FeedItem[]>([]);
  const [reload, setReload] = useState(0);
  const [stats, setStats] = useState({ weeklyDistance: '0.0', weeklyCalories: 0, avgPace: '--:--', todayCalories: 0 });
  const [error, setError] = useState<string | null>(null);
  const [weeklyData, setWeeklyData] = useState<{ day: string; progress: number; active: boolean }[]>([]);

  useFocusEffect(useCallback(() => {
    void reload; // muda quando alguém é bloqueado: busca o feed de novo
    (async () => {
      try {
        const [mine, f] = await Promise.all([getMyActivities(20), getFeedPage()]);
        setActivities(mine ?? []);
        setFeed(f ?? []);
        setError(null);

        const now = new Date();
        const weekAgo = new Date(); weekAgo.setDate(weekAgo.getDate() - 7);
        const weekly = (mine ?? []).filter((a) => a.created_at && new Date(a.created_at) >= weekAgo);
        const totalDistance = weekly.reduce((s, a) => s + (num(a.distance_km)), 0);
        const totalCalories = weekly.reduce((s, a) => s + num(a.calories), 0);
        const totalDuration = weekly.reduce((s, a) => s + num(a.duration_seconds), 0);
        const avgPace = formatPace(totalDuration, totalDistance);
        const today = (mine ?? []).filter((a) => {
          if (!a.created_at) return false;
          const d = new Date(a.created_at);
          return d.getDate() === now.getDate() && d.getMonth() === now.getMonth() && d.getFullYear() === now.getFullYear();
        });
        const todayCal = today.reduce((s, a) => s + num(a.calories), 0);
        setStats({ weeklyDistance: totalDistance.toFixed(1), weeklyCalories: totalCalories, avgPace, todayCalories: todayCal });

        const days = [tr('Dom'), tr('Seg'), tr('Ter'), tr('Qua'), tr('Qui'), tr('Sex'), tr('Sáb')];
        setWeeklyData(days.map((day, i) => {
          const d = weekly.filter((a) => a.created_at && new Date(a.created_at).getDay() === i);
          const dist = d.reduce((s, a) => s + num(a.distance_km), 0);
          return { day, progress: Math.min((dist / 5) * 100, 100), active: i === now.getDay() };
        }));
      } catch (e) {
        setError(e instanceof Error ? e.message : tr('Erro inesperado'));
      } finally {
        setLoading(false);
      }
    })();
  }, [reload]));

  if (loading) {
    return (
      <SafeAreaView style={styles.center}>
        <ActivityIndicator color={colors.primary} />
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={styles.wrap} edges={['top']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 16 }}>
        <Text style={styles.title}>{tr('Início')}</Text>
        {error && <Text style={styles.empty}>{error}</Text>}

        <View style={styles.quickRow}>
          <Pressable style={styles.quick} onPress={() => router.push('/jejum' as never)}>
            <Text style={styles.quickText}>{tr('Jejum')}</Text>
          </Pressable>
          <Pressable style={styles.quick} onPress={() => router.push('/social' as never)}>
            <Text style={styles.quickText}>{tr('Social')}</Text>
          </Pressable>
          <Pressable style={styles.quick} onPress={() => router.push('/academia' as never)}>
            <Text style={styles.quickText}>{tr('Academia')}</Text>
          </Pressable>
          <Pressable style={styles.quick} onPress={() => router.push('/personal' as never)}>
            <Text style={styles.quickText}>{tr('Personal IA')}</Text>
          </Pressable>
          <Pressable style={styles.quick} onPress={() => router.push('/progresso' as never)}>
            <Text style={styles.quickText}>{tr('Progresso')}</Text>
          </Pressable>
          <Pressable style={styles.quick} onPress={() => router.push('/pessoas' as never)}>
            <Text style={styles.quickText}>{tr('Pessoas')}</Text>
          </Pressable>
          <Pressable style={styles.quick} onPress={() => router.push('/eventos' as never)}>
            <Text style={styles.quickText}>{tr('Eventos')}</Text>
          </Pressable>
        </View>

        {/* Stats */}
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 12 }}>
          <Stat label={tr('Queima Hoje')} value={stats.todayCalories.toLocaleString()} unit="kcal" />
          <Stat label={tr('Distância Semanal')} value={stats.weeklyDistance} unit="km" />
          <Stat label={tr('Ritmo Médio')} value={stats.avgPace} unit="/km" />
          <Stat label={tr('Calorias Semanal')} value={stats.weeklyCalories.toLocaleString()} unit="kcal" />
        </ScrollView>

        {/* Weekly chart */}
        <View style={styles.card}>
          <Text style={styles.cardTitle}>{tr('Meta da Semana')}</Text>
          <View style={styles.chartRow}>
            {weeklyData.map((d, i) => (
              <View key={i} style={styles.barCol}>
                <View style={[styles.bar, { height: `${Math.max(d.progress, 4)}%` }, d.active && styles.barActive]} />
                <Text style={[styles.barLabel, d.active && { color: colors.primary, fontWeight: '700' }]}>{d.day}</Text>
              </View>
            ))}
          </View>
        </View>

        {/* Recent history */}
        <Text style={styles.section}>{tr('Seu Histórico')}</Text>
        {activities.length > 0 ? (
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 12 }}>
            {activities.map((a) => (
              <Pressable key={a.id} style={styles.histCard} onPress={() => router.push(`/atividade/${a.id}` as never)}>
                <Text style={styles.histTitle}>{a.title ?? tr('Atividade')}</Text>
                <Text style={styles.histSub}>{num(a.distance_km).toFixed(2)} km • {a.pace ?? '--'} /km</Text>
              </Pressable>
            ))}
          </ScrollView>
        ) : (
          <Text style={styles.empty}>{tr('Nenhuma atividade recente.')}</Text>
        )}

        {/* Social feed */}
        <Text style={styles.section}>{tr('Atividade dos Amigos')}</Text>
        {feed.map((item, i) => (
          <Fragment key={item.id}>
            <FeedCard item={item} onBlocked={() => setReload((n) => n + 1)} />
            {(i - 2) % 8 === 0 && <AdBanner />}
          </Fragment>
        ))}
        {feed.length >= 20 && (
          <Pressable onPress={() => void getFeedPage(feed[feed.length - 1].created_at).then((more) => setFeed([...feed, ...(more ?? [])])).catch(() => {})}>
            <Text style={styles.empty}>{tr('Carregar mais')}</Text>
          </Pressable>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

function Stat({ label, value, unit }: { label: string; value: string; unit: string }) {
  return (
    <View style={styles.stat}>
      <Text style={styles.statLabel}>{label}</Text>
      <Text style={styles.statValue}>{value} <Text style={styles.statUnit}>{unit}</Text></Text>
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  quickRow: { flexDirection: 'row', gap: 8, flexWrap: 'wrap' },
  quick: { alignSelf: 'flex-start', backgroundColor: colors.primarySoft, borderRadius: 999, paddingVertical: 8, paddingHorizontal: 16 },
  quickText: { fontSize: 14, fontWeight: '700', color: colors.primaryDeep },
  section: { fontSize: 13, fontWeight: '700', color: colors.inkSoft, textTransform: 'uppercase', letterSpacing: 0.5 },
  card: { backgroundColor: colors.mint, borderRadius: 20, padding: 16 },
  cardTitle: { fontSize: 14, color: colors.inkSoft, marginBottom: 12 },
  chartRow: { flexDirection: 'row', alignItems: 'flex-end', height: 140, gap: 6 },
  barCol: { flex: 1, alignItems: 'center', justifyContent: 'flex-end', height: '100%' },
  bar: { width: '100%', backgroundColor: colors.primary + '33', borderRadius: 4, minHeight: 4 },
  barActive: { backgroundColor: colors.primary },
  barLabel: { fontSize: 11, color: colors.inkSoft, marginTop: 4 },
  stat: { backgroundColor: colors.mint, borderRadius: 16, padding: 12, minWidth: 150 },
  statLabel: { fontSize: 12, color: colors.inkSoft },
  statValue: { fontSize: 20, fontWeight: '700', color: colors.ink, marginTop: 4 },
  statUnit: { fontSize: 12, color: colors.inkSoft, fontWeight: '400' },
  histCard: { backgroundColor: colors.mint, borderRadius: 16, padding: 12, minWidth: 180 },
  histTitle: { fontSize: 14, fontWeight: '700', color: colors.ink },
  histSub: { fontSize: 12, color: colors.inkSoft, marginTop: 4 },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 16 },
});
