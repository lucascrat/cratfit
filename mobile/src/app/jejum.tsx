import { useEffect, useRef, useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import * as SecureStore from 'expo-secure-store';

import { tr } from '@/i18n';
import { colors } from '@/theme';

type Entry = { start: number; end: number; plan: string; completed: boolean };

const KEY = 'fasting_state';
const PLANS = ['16:8', '18:6', '20:4', 'OMAD'];

export default function JejumScreen() {
  const [plan, setPlan] = useState('16:8');
  const [startTime, setStartTime] = useState<number | null>(null);
  const [history, setHistory] = useState<Entry[]>([]);
  const [now, setNow] = useState(0);
  const tick = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    (async () => {
      try {
        const raw = await SecureStore.getItemAsync(KEY);
        if (raw) {
          const s = JSON.parse(raw);
          setPlan(s.plan ?? '16:8');
          setStartTime(s.startTime ?? null);
          setHistory(s.history ?? []);
        }
      } catch { /* ignore */ }
      tick.current = setInterval(() => setNow(Date.now()), 1000);
      setNow(Date.now());
    })();
    return () => { if (tick.current) clearInterval(tick.current); };
  }, []);

  const persist = async (next: { plan: string; startTime: number | null; history: Entry[] }) => {
    try { await SecureStore.setItemAsync(KEY, JSON.stringify(next)); } catch { /* ignore */ }
  };

  const planHours = parseInt(plan.split(':')[0], 10);
  const targetMs = planHours * 3600 * 1000;
  const elapsed = startTime ? now - startTime : 0;
  const remaining = startTime ? Math.max(0, targetMs - elapsed) : targetMs;
  const done = startTime !== null && elapsed >= targetMs;

  const fmt = (ms: number) => {
    const s = Math.floor(ms / 1000);
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const sec = s % 60;
    return `${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}`;
  };

  const start = () => {
    const t = Date.now();
    setStartTime(t);
    persist({ plan, startTime: t, history });
  };

  const end = () => {
    if (startTime === null) return;
    const entry: Entry = { start: startTime, end: Date.now(), plan, completed: Date.now() - startTime >= targetMs };
    const nextHistory = [entry, ...history];
    setHistory(nextHistory);
    setStartTime(null);
    persist({ plan, startTime: null, history: nextHistory });
  };

  const changePlan = (p: string) => {
    setPlan(p);
    persist({ plan: p, startTime, history });
  };

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 16 }}>
        <Text style={styles.title}>{tr('Jejum')}</Text>

        <View style={styles.card}>
          <Text style={styles.cardLabel}>{startTime ? (done ? tr('Meta atingida!') : tr('Em jejum')) : tr('Pronto para começar')}</Text>
          <Text style={styles.timer}>{startTime ? fmt(done ? elapsed : remaining) : fmt(targetMs)}</Text>
          <Text style={styles.cardSub}>{startTime ? (done ? tr('Tempo de jejum') : tr('Tempo restante')) : tr('Duração do plano')}</Text>
        </View>

        <Text style={styles.section}>{tr('Plano')}</Text>
        <View style={styles.plans}>
          {PLANS.map((p) => (
            <Pressable key={p} onPress={() => changePlan(p)} style={[styles.plan, plan === p && styles.planActive]}>
              <Text style={[styles.planText, plan === p && styles.planTextActive]}>{p}</Text>
            </Pressable>
          ))}
        </View>

        {startTime === null ? (
          <Pressable style={styles.btnStart} onPress={start}><Text style={styles.btnText}>{tr('Iniciar jejum')}</Text></Pressable>
        ) : (
          <Pressable style={styles.btnStop} onPress={end}><Text style={styles.btnText}>{tr('Encerrar jejum')}</Text></Pressable>
        )}

        <Text style={styles.section}>{tr('Histórico')}</Text>
        {history.length > 0 ? history.map((h, i) => (
          <View key={i} style={styles.hist}>
            <Text style={styles.histPlan}>{h.plan}</Text>
            <Text style={styles.histDetail}>{fmt(h.end - h.start)} {h.completed ? '✓' : ''}</Text>
          </View>
        )) : <Text style={styles.empty}>{tr('Nenhum jejum registrado.')}</Text>}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  section: { fontSize: 13, fontWeight: '700', color: colors.inkSoft, textTransform: 'uppercase', letterSpacing: 0.5 },
  card: { backgroundColor: colors.mint, borderRadius: 20, padding: 24, alignItems: 'center' },
  cardLabel: { fontSize: 14, color: colors.inkSoft },
  timer: { fontSize: 44, fontWeight: '700', color: colors.primary, marginVertical: 8, fontVariant: ['tabular-nums'] },
  cardSub: { fontSize: 12, color: colors.inkSoft },
  plans: { flexDirection: 'row', gap: 8, flexWrap: 'wrap' },
  plan: { paddingVertical: 10, paddingHorizontal: 18, borderRadius: 999, borderWidth: 1, borderColor: colors.hairline },
  planActive: { backgroundColor: colors.primary, borderColor: colors.primary },
  planText: { fontSize: 14, fontWeight: '600', color: colors.ink },
  planTextActive: { color: colors.white },
  btnStart: { backgroundColor: colors.primary, borderRadius: 999, paddingVertical: 16, alignItems: 'center' },
  btnStop: { backgroundColor: colors.error, borderRadius: 999, paddingVertical: 16, alignItems: 'center' },
  btnText: { color: colors.white, fontSize: 16, fontWeight: '700' },
  hist: { backgroundColor: colors.mint, borderRadius: 12, padding: 12, flexDirection: 'row', justifyContent: 'space-between' },
  histPlan: { fontSize: 14, fontWeight: '600', color: colors.ink },
  histDetail: { fontSize: 14, color: colors.inkSoft },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 16 },
});
