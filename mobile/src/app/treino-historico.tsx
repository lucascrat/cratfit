import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { getWorkoutsRange } from '@/api/training';
import { tr } from '@/i18n';
import { colors } from '@/theme';

export default function TreinoHistoricoScreen() {
  const [loading, setLoading] = useState(true);
  const [logs, setLogs] = useState<any[]>([]);

  useEffect(() => {
    (async () => {
      try {
        const end = new Date();
        const start = new Date(); start.setDate(start.getDate() - 30);
        const res = await getWorkoutsRange(start.toISOString(), end.toISOString());
        setLogs(Array.isArray(res) ? res : []);
      } catch (e) { console.error(e); } finally { setLoading(false); }
    })();
  }, []);

  if (loading) {
    return <SafeAreaView style={styles.center}><ActivityIndicator color={colors.primary} /></SafeAreaView>;
  }

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <Text style={styles.title}>{tr('Histórico de treinos')}</Text>
        {logs.length === 0 ? (
          <Text style={styles.empty}>{tr('Nenhuma sessão registrada.')}</Text>
        ) : logs.map((l, i) => (
          <View key={l.id ?? i} style={styles.card}>
            <View style={{ flex: 1 }}>
              <Text style={styles.name}>{l.training_plans?.title ?? tr('Treino')}</Text>
              <Text style={styles.date}>{l.created_at ? new Date(l.created_at).toLocaleString() : ''}</Text>
            </View>
          </View>
        ))}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 24 },
  card: { backgroundColor: colors.mint, borderRadius: 16, padding: 14, flexDirection: 'row', alignItems: 'center', gap: 12 },
  name: { fontSize: 15, fontWeight: '700', color: colors.ink },
  date: { fontSize: 12, color: colors.inkSoft, marginTop: 2 },
});
