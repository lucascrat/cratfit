/** Cadastro inicial (e edição do perfil): os dados que calculam as metas e ajustam os treinos. */
import { router } from 'expo-router';
import { useEffect, useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { saveNutritionGoals } from '@/api/nutrition';
import { getFitnessProfile, saveFitnessProfile, updateMe } from '@/api/profile';
import { updateUser, useAuth } from '@/auth/auth';
import { tr, trKey } from '@/i18n';
import { colors } from '@/theme';
import { Button, Field } from '@/ui/controls';
import { num } from '@/util/format';
import { decimal, goalsFor, objectiveOf, type Objective } from '@/util/goals';

const GENDERS = [['male', trKey('Masculino')], ['female', trKey('Feminino')]] as const;
const LEVELS = [['beginner', trKey('Iniciante')], ['intermediate', trKey('Intermediário')], ['advanced', trKey('Avançado')]] as const;
const GOALS = [['weight_loss', trKey('Emagrecer')], ['muscle_gain', trKey('Ganhar massa')], ['maintenance', trKey('Manter o peso')]] as const;
const DAYS = [1, 2, 3, 4, 5, 6, 7].map((d) => [String(d), String(d)] as const);

export default function OnboardingScreen() {
  const { user } = useAuth();
  const first = user?.onboarding_completed === false;
  const [gender, setGender] = useState('');
  const [age, setAge] = useState('');
  const [weight, setWeight] = useState('');
  const [height, setHeight] = useState('');
  const [level, setLevel] = useState('');
  const [goal, setGoal] = useState('');
  const [days, setDays] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getFitnessProfile().then((p) => {
      if (!p) return;
      if (p.gender) setGender(/^f/i.test(p.gender) ? 'female' : 'male');
      if (p.birth_date) setAge(String(new Date().getFullYear() - Number(p.birth_date.slice(0, 4))));
      if (num(p.weight_kg)) setWeight(String(num(p.weight_kg)));
      if (num(p.height_cm)) setHeight(String(num(p.height_cm)));
      if (p.fitness_level) setLevel(p.fitness_level);
      if (p.primary_goal) setGoal(objectiveOf(p.primary_goal));
      if (p.weekly_training_days) setDays(String(p.weekly_training_days));
    }).catch(() => {});
  }, []);

  const close = () => { if (router.canGoBack()) router.back(); else router.replace('/(tabs)'); };

  async function finish(skip: boolean) {
    const a = Math.round(decimal(age)), w = decimal(weight), h = decimal(height);
    if (!skip && (!gender || !level || !goal || !days || !(a >= 10 && a <= 100) || !(w >= 30 && w <= 300) || !(h >= 100 && h <= 250))) {
      setError(tr('Preencha todos os campos com valores válidos.'));
      return;
    }
    setBusy(true); setError(null);
    try {
      if (!skip) {
        await saveFitnessProfile({
          gender, fitness_level: level, primary_goal: goal, weight_kg: w, height_cm: h,
          birth_date: `${new Date().getFullYear() - a}-07-01`, weekly_training_days: Number(days),
        });
        await saveNutritionGoals(goalsFor(w, h, a, gender === 'male', Number(days), goal as Objective));
      }
      await updateUser(await updateMe({ onboarding_completed: true }));
      close();
    } catch (e) { setError(e instanceof Error ? e.message : tr('Erro inesperado')); setBusy(false); }
  }

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }}>
      <ScrollView contentContainerStyle={{ padding: 20, gap: 14 }} keyboardShouldPersistTaps="handled" automaticallyAdjustKeyboardInsets>
        <Text style={styles.title}>{tr('Seu perfil')}</Text>
        <Choice label={tr('Qual é o seu sexo?')} options={GENDERS} value={gender} onChange={setGender} />
        <Field label={tr('Quantos anos você tem?')} keyboardType="number-pad" value={age} onChangeText={setAge} />
        <Field label={tr('Qual é o seu peso?')} keyboardType="decimal-pad" value={weight} onChangeText={setWeight} placeholder="kg" />
        <Field label={tr('Qual é a sua altura?')} keyboardType="number-pad" value={height} onChangeText={setHeight} placeholder="cm" />
        <Choice label={tr('Qual é o seu nível de condicionamento?')} options={LEVELS} value={level} onChange={setLevel} />
        <Choice label={tr('Qual é o seu objetivo?')} options={GOALS} value={goal} onChange={setGoal} />
        <Choice label={tr('Quantos dias por semana você treina?')} options={DAYS} value={days} onChange={setDays} />
        {error && <Text style={{ color: colors.error }}>{error}</Text>}
        <Button title={tr('Concluir')} loading={busy} onPress={() => void finish(false)} />
        <Button kind="text" title={first ? tr('Pular') : tr('Cancelar')} disabled={busy} onPress={() => { if (first) void finish(true); else close(); }} />
      </ScrollView>
    </SafeAreaView>
  );
}

function Choice({ label, options, value, onChange }: { label: string; options: readonly (readonly [string, string])[]; value: string; onChange: (v: string) => void }) {
  return (
    <View style={{ gap: 8 }}>
      <Text style={{ color: colors.inkSoft }}>{label}</Text>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {options.map(([v, text]) => (
          <Pressable key={v} accessibilityRole="radio" accessibilityState={{ selected: v === value }} onPress={() => onChange(v)} style={[styles.chip, v === value && styles.chipOn]}>
            <Text style={{ fontWeight: '600', color: v === value ? colors.white : colors.ink }}>{tr(text)}</Text>
          </Pressable>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  chip: { paddingVertical: 10, paddingHorizontal: 16, borderRadius: 999, borderWidth: 1, borderColor: colors.hairline },
  chipOn: { backgroundColor: colors.primary, borderColor: colors.primary },
});
