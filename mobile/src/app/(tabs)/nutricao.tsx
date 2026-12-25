/** Diário de nutrição: metas, macros, água, refeições por horário. */
import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { ActivityIndicator, Alert, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { deleteMealItem, getDay, getNutritionGoals, saveWater, type Goals, type Meal, type MealItem } from '@/api/nutrition';
import { locale, tr, trKey } from '@/i18n';
import { colors, radius } from '@/theme';
import { Button, Card } from '@/ui/controls';
import { localDate, num } from '@/util/format';

const MEALS = [trKey('Café da manhã'), trKey('Almoço'), trKey('Lanche'), trKey('Jantar'), trKey('Ceia')];

export default function NutricaoTab() {
  const [offset, setOffset] = useState(0);
  const [meals, setMeals] = useState<Meal[] | null>(null);
  const [goals, setGoals] = useState<Goals | null>(null);
  const [water, setWater] = useState(0);
  const [error, setError] = useState<string | null>(null);

  const day = new Date();
  day.setDate(day.getDate() + offset);
  const date = localDate(day);
  const fail = (e: unknown) => setError(e instanceof Error ? e.message : tr('Erro inesperado'));

  const load = useCallback(async () => {
    try {
      const [d, g] = await Promise.all([getDay(date), getNutritionGoals()]);
      setMeals(d.meals); setWater(d.water); setGoals(g); setError(null);
    } catch (e) { fail(e); setMeals((m) => m ?? []); }
  }, [date]);
  useFocusEffect(useCallback(() => { void load(); }, [load]));

  const items = (meals ?? []).flatMap((m) => m.meal_items ?? []);
  const total = (k: 'calories' | 'protein_g' | 'carbs_g' | 'fats_g') => Math.round(items.reduce((s, i) => s + num(i[k]), 0));
  const target = num(goals?.daily_calories_target) || 2000;
  const waterTarget = num(goals?.water_target_ml) || 2000;
  const remaining = target - total('calories');

  async function addWater(ml: number) {
    const next = Math.max(0, water + ml);
    setWater(next);
    try { await saveWater(next, date); } catch (e) { fail(e); void load(); }
  }

  const remove = (item: MealItem) =>
    Alert.alert(tr('Remover item?'), tr('{0} será removido do diário.', item.name ?? tr('Item')), [
      { text: tr('Cancelar'), style: 'cancel' },
      { text: tr('Remover'), style: 'destructive', onPress: () => void deleteMealItem(item.id).then(load).catch(fail) },
    ]);

  const add = (meal: string) => router.push({ pathname: '/adicionar-alimento' as never, params: { meal, date } } as never);

  if (meals === null) return <SafeAreaView style={styles.center}><ActivityIndicator color={colors.primary} /></SafeAreaView>;

  // nomes gravados em qualquer idioma aparecem como foram salvos
  const known = MEALS.map((key) => ({ key, name: tr(key) }));
  const extra = [...new Set(meals.map((m) => m.name ?? tr('Refeição')))].filter((n) => !known.some((k) => n === k.name || n === k.key));

  return (
    <SafeAreaView style={styles.wrap} edges={['top']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <View style={styles.row}>
          <Text style={styles.title}>{tr('Nutrição')}</Text>
          <Pressable onPress={() => router.push('/nutricao-historico' as never)}><Text style={styles.link}>{tr('Histórico')}</Text></Pressable>
          <Pressable onPress={() => router.push('/metas' as never)}><Text style={styles.link}>{tr('Metas')}</Text></Pressable>
        </View>

        <View style={styles.row}>
          <Pressable hitSlop={12} accessibilityLabel={tr('Dia anterior')} onPress={() => setOffset(offset - 1)}><MaterialIcons name="chevron-left" size={28} color={colors.primary} /></Pressable>
          <Text style={styles.day}>{offset === 0 ? tr('Hoje') : offset === -1 ? tr('Ontem') : day.toLocaleDateString(locale(), { weekday: 'short', day: '2-digit', month: '2-digit' })}</Text>
          <Pressable hitSlop={12} accessibilityLabel={tr('Próximo dia')} disabled={offset === 0} onPress={() => setOffset(offset + 1)}><MaterialIcons name="chevron-right" size={28} color={offset === 0 ? colors.hairline : colors.primary} /></Pressable>
        </View>
        {error && <Text style={styles.error}>{error}</Text>}

        <Card style={{ gap: 10 }}>
          <Text style={styles.big}>{total('calories')} <Text style={styles.soft}>/ {target} kcal</Text></Text>
          <Bar value={total('calories')} max={target} color={remaining >= 0 ? colors.primary : colors.error} />
          <Text style={styles.soft}>{remaining >= 0 ? tr('Restam {0} kcal', remaining) : tr('{0} kcal acima da meta', -remaining)}</Text>
          <View style={{ flexDirection: 'row', gap: 12 }}>
            <Macro label={tr('Proteína')} value={total('protein_g')} max={num(goals?.daily_protein_g) || 150} color="#6C8CFF" />
            <Macro label={tr('Carbo')} value={total('carbs_g')} max={num(goals?.daily_carbs_g) || 200} color="#FF9F43" />
            <Macro label={tr('Gordura')} value={total('fats_g')} max={num(goals?.daily_fats_g) || 60} color="#E0B400" />
          </View>
          {!goals && <Button kind="text" title={tr('Defina suas metas pelo seu perfil')} onPress={() => router.push('/metas' as never)} />}
        </Card>

        <Button title={tr('Fotografar prato')} icon={<MaterialIcons name="photo-camera" size={20} color={colors.white} />}
          onPress={() => router.push({ pathname: '/adicionar-alimento' as never, params: { date, camera: '1' } } as never)} />

        <Card style={{ gap: 8 }}>
          <Text style={styles.cardTitle}>{tr('Água')}: {water} / {waterTarget} ml</Text>
          <Bar value={water} max={waterTarget} color="#38BDF8" />
          <View style={{ flexDirection: 'row', gap: 8 }}>
            {[-200, 200, 500].map((ml) => (
              <Button key={ml} kind="outline" style={{ flex: 1 }} title={`${ml > 0 ? '+' : ''}${ml} ml`} onPress={() => void addWater(ml)} />
            ))}
          </View>
        </Card>

        {[...known, ...extra.map((n) => ({ key: n, name: n }))].map(({ key, name }) => {
          const list = meals.filter((m) => m.name === name || m.name === key).flatMap((m) => m.meal_items ?? []);
          return (
            <Card key={key} style={{ gap: 6 }}>
              <View style={styles.row}>
                <Text style={[styles.cardTitle, { flex: 1 }]}>{name}</Text>
                <Text style={styles.soft}>{Math.round(list.reduce((s, i) => s + num(i.calories), 0))} kcal</Text>
                <Pressable hitSlop={10} accessibilityLabel={tr('Adicionar em {0}', name)} onPress={() => add(name)}><MaterialIcons name="add-circle" size={28} color={colors.primary} /></Pressable>
              </View>
              {list.map((i) => (
                <View key={i.id} style={styles.row}>
                  <View style={{ flex: 1 }}>
                    <Text style={styles.item}>{i.name ?? tr('Item')}</Text>
                    <Text style={styles.soft}>{Math.round(num(i.calories))} kcal{i.portion_desc ? ` • ${i.portion_desc}` : ''}</Text>
                  </View>
                  <Pressable hitSlop={10} accessibilityLabel={tr('Remover')} onPress={() => remove(i)}><MaterialIcons name="close" size={20} color={colors.inkSoft} /></Pressable>
                </View>
              ))}
            </Card>
          );
        })}
      </ScrollView>
    </SafeAreaView>
  );
}

function Bar({ value, max, color }: { value: number; max: number; color: string }) {
  return (
    <View style={styles.track}>
      <View style={{ height: 8, borderRadius: 4, backgroundColor: color, width: `${Math.min(100, (value / Math.max(1, max)) * 100)}%` }} />
    </View>
  );
}

function Macro({ label, value, max, color }: { label: string; value: number; max: number; color: string }) {
  return (
    <View style={{ flex: 1, gap: 4 }}>
      <Text style={styles.soft}>{label}</Text>
      <Bar value={value} max={max} color={color} />
      <Text style={styles.soft}>{value}/{max} g</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.white },
  row: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 12 },
  title: { flex: 1, fontSize: 24, fontWeight: '700', color: colors.ink },
  link: { fontSize: 14, fontWeight: '700', color: colors.primary },
  day: { fontSize: 16, fontWeight: '700', color: colors.ink },
  big: { fontSize: 32, fontWeight: '700', color: colors.ink },
  soft: { fontSize: 13, fontWeight: '400', color: colors.inkSoft },
  cardTitle: { fontSize: 16, fontWeight: '700', color: colors.ink },
  item: { fontSize: 15, color: colors.ink },
  error: { color: colors.error },
  track: { height: 8, borderRadius: radius.small, backgroundColor: colors.hairline, overflow: 'hidden' },
});
