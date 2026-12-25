/** Metas diárias: calculadas pelo perfil ou ajustadas à mão. */
import { router } from 'expo-router';
import { useEffect, useState } from 'react';
import { ScrollView, Text } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { getNutritionGoals, saveNutritionGoals } from '@/api/nutrition';
import { getFitnessProfile } from '@/api/profile';
import { tr, trKey } from '@/i18n';
import { colors } from '@/theme';
import { Button, Field } from '@/ui/controls';
import { num } from '@/util/format';
import { decimal, goalsFor, objectiveOf } from '@/util/goals';

const FIELDS = [
  ['daily_calories_target', trKey('Calorias (kcal)')], ['daily_protein_g', trKey('Proteína (g)')], ['daily_carbs_g', trKey('Carbo (g)')],
  ['daily_fats_g', trKey('Gordura (g)')], ['water_target_ml', trKey('Água (ml)')],
] as const;

export default function GoalsScreen() {
  const [values, setValues] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const fail = (e: unknown) => setError(e instanceof Error ? e.message : tr('Erro inesperado'));
  const fill = (g: Record<string, unknown>) => setValues(Object.fromEntries(FIELDS.map(([k]) => [k, num(g[k]) ? String(Math.round(num(g[k]))) : ''])));

  useEffect(() => { getNutritionGoals().then((g) => { if (g) fill(g); }).catch(fail); }, []);

  async function fromProfile() {
    setError(null);
    try {
      const p = await getFitnessProfile();
      if (!p || !num(p.weight_kg) || !num(p.height_cm) || !p.birth_date) { router.push('/cadastro' as never); return; }
      const age = new Date().getFullYear() - Number(p.birth_date.slice(0, 4));
      fill(goalsFor(num(p.weight_kg), num(p.height_cm), age, !/^f/i.test(p.gender ?? ''), num(p.weekly_training_days) || 3, objectiveOf(p.primary_goal)));
    } catch (e) { fail(e); }
  }

  async function save() {
    const body = Object.fromEntries(FIELDS.map(([k]) => [k, Math.round(decimal(values[k] ?? ''))]));
    if (Object.values(body).some((v) => !(v > 0))) { setError(tr('Preencha todas as metas.')); return; }
    setBusy(true);
    try { await saveNutritionGoals(body); router.back(); }
    catch (e) { fail(e); setBusy(false); }
  }

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }} keyboardShouldPersistTaps="handled" automaticallyAdjustKeyboardInsets>
        <Text style={{ fontSize: 24, fontWeight: '700', color: colors.ink }}>{tr('Metas')}</Text>
        {FIELDS.map(([key, label]) => (
          <Field key={key} label={tr(label)} keyboardType="number-pad" value={values[key] ?? ''} onChangeText={(t) => setValues({ ...values, [key]: t })} />
        ))}
        {error && <Text style={{ color: colors.error }}>{error}</Text>}
        <Button kind="outline" title={tr('Calcular pelo meu perfil')} onPress={() => void fromProfile()} />
        <Button title={tr('Salvar')} loading={busy} onPress={() => void save()} />
      </ScrollView>
    </SafeAreaView>
  );
}
