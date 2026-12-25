import { Image } from 'expo-image';
import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { getExercises, getMuscleGroups, searchExercises } from '@/api/gym';
import { tr } from '@/i18n';
import { colors } from '@/theme';

export default function AcademiaScreen() {
  const [loading, setLoading] = useState(true);
  const [groups, setGroups] = useState<any[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [exercises, setExercises] = useState<any[]>([]);

  useEffect(() => {
    (async () => {
      try {
        const [g, ex] = await Promise.all([getMuscleGroups(), getExercises()]);
        setGroups(Array.isArray(g) ? g : []);
        setExercises(Array.isArray(ex) ? ex : (ex as any)?.exercises ?? []);
      } catch (e) { console.error(e); } finally { setLoading(false); }
    })();
  }, []);

  const applyFilter = async (group: string | null, q: string) => {
    setSelected(group);
    setQuery(q);
    setLoading(true);
    try {
      const res = await searchExercises(q, group ?? undefined);
      setExercises(Array.isArray(res) ? res : (res as any)?.exercises ?? []);
    } catch (e) { console.error(e); } finally { setLoading(false); }
  };

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }} keyboardShouldPersistTaps="handled">
        <Text style={styles.title}>{tr('Academia')}</Text>

        <TextInput
          style={styles.input}
          value={query}
          onChangeText={(t) => applyFilter(selected, t)}
          placeholder={tr('Buscar exercício...')}
          placeholderTextColor={colors.inkSoft}
        />

        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 8 }}>
          <Pressable onPress={() => applyFilter(null, query)} style={[styles.chip, selected === null && styles.chipActive]}>
            <Text style={[styles.chipText, selected === null && styles.chipTextActive]}>{tr('Todos')}</Text>
          </Pressable>
          {groups.map((g) => (
            <Pressable
              key={g.id ?? g.name}
              onPress={() => applyFilter(g.id ?? g.name, query)}
              style={[styles.chip, selected === (g.id ?? g.name) && styles.chipActive]}>
              <Text style={[styles.chipText, selected === (g.id ?? g.name) && styles.chipTextActive]}>{g.name}</Text>
            </Pressable>
          ))}
        </ScrollView>

        {loading ? (
          <ActivityIndicator color={colors.primary} style={{ marginTop: 24 }} />
        ) : exercises.length === 0 ? (
          <Text style={styles.empty}>{tr('Nenhum exercício encontrado.')}</Text>
        ) : exercises.map((ex, i) => (
          <View key={ex.id ?? i} style={styles.card}>
            {ex.media_url ? <Image source={ex.media_url} style={{ height: 180, borderRadius: 12, marginBottom: 8, backgroundColor: '#fff' }} contentFit="contain" /> : null}
            <Text style={styles.exName}>{ex.name}</Text>
            <Text style={styles.exMeta}>
              {[ex.muscle_group?.name ?? ex.muscle_group, ex.equipment, ex.difficulty].filter(Boolean).join(' • ')}
            </Text>
          </View>
        ))}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  input: { minHeight: 52, borderWidth: 1, borderColor: colors.hairline, borderRadius: 12, paddingHorizontal: 14, fontSize: 16, color: colors.ink, backgroundColor: colors.white },
  chip: { paddingVertical: 8, paddingHorizontal: 14, borderRadius: 999, borderWidth: 1, borderColor: colors.hairline },
  chipActive: { backgroundColor: colors.primary, borderColor: colors.primary },
  chipText: { fontSize: 13, fontWeight: '600', color: colors.ink },
  chipTextActive: { color: colors.white },
  card: { backgroundColor: colors.mint, borderRadius: 12, padding: 12 },
  exName: { fontSize: 15, fontWeight: '700', color: colors.ink },
  exMeta: { fontSize: 12, color: colors.inkSoft, marginTop: 2 },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 16 },
});
