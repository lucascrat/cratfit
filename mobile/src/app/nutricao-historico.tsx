import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { getMealsRange } from '@/api/nutrition';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { localDate, mealCalories } from '@/util/format';

export default function NutricaoHistoricoScreen() {
  const [loading, setLoading] = useState(true);
  const [meals, setMeals] = useState<any[]>([]);

  useEffect(() => {
    (async () => {
      try {
        const end = new Date();
        const start = new Date(); start.setDate(start.getDate() - 30);
        const res = await getMealsRange(localDate(start), localDate(end));
        setMeals(Array.isArray(res) ? res : []);
      } catch (e) { console.error(e); } finally { setLoading(false); }
    })();
  }, []);

  if (loading) {
    return <SafeAreaView style={styles.center}><ActivityIndicator color={colors.primary} /></SafeAreaView>;
  }

  const byDate: Record<string, any[]> = {};
  meals.forEach((m) => { const d = String(m.date ?? '').slice(0, 10); (byDate[d] ??= []).push(m); });
  const dates = Object.keys(byDate).sort().reverse();

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <Text style={styles.title}>{tr('Histórico de nutrição')}</Text>
        {dates.length === 0 ? (
          <Text style={styles.empty}>{tr('Nenhuma refeição registrada.')}</Text>
        ) : dates.map((d) => {
          const total = byDate[d].reduce((s, m) => s + mealCalories(m), 0);
          return (
            <View key={d} style={styles.day}>
              <View style={styles.dayHeader}>
                <Text style={styles.dayDate}>{d}</Text>
                <Text style={styles.dayTotal}>{total} kcal</Text>
              </View>
              {byDate[d].map((m: any, i: number) => (
                <View key={m.id ?? i} style={styles.mealRow}>
                  <Text style={styles.mealName}>{m.name ?? tr('Refeição')}</Text>
                  <Text style={styles.mealCal}>{mealCalories(m)} kcal</Text>
                </View>
              ))}
            </View>
          );
        })}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 24 },
  day: { backgroundColor: colors.mint, borderRadius: 16, padding: 14, gap: 8 },
  dayHeader: { flexDirection: 'row', justifyContent: 'space-between' },
  dayDate: { fontSize: 15, fontWeight: '700', color: colors.ink },
  dayTotal: { fontSize: 14, fontWeight: '700', color: colors.primary },
  mealRow: { flexDirection: 'row', justifyContent: 'space-between' },
  mealName: { fontSize: 14, color: colors.ink },
  mealCal: { fontSize: 14, color: colors.inkSoft },
});
