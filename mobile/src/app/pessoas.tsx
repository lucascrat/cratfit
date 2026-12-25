/** Buscar pessoas, ou ver os seguidores / seguidos de alguém. */
import { router, useLocalSearchParams } from 'expo-router';
import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { follow, getFollowList, searchPeople, type Person } from '@/api/social';
import { useAuth } from '@/auth/auth';
import { tr } from '@/i18n';
import { colors, radius } from '@/theme';
import { Avatar } from '@/ui/avatar';
import { Button } from '@/ui/controls';

export default function PeopleScreen() {
  const { id, mode } = useLocalSearchParams<{ id?: string; mode?: 'followers' | 'following' }>();
  const { user } = useAuth();
  const [query, setQuery] = useState('');
  const [people, setPeople] = useState<Person[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const fail = (e: unknown) => setError(e instanceof Error ? e.message : tr('Erro inesperado'));

  useEffect(() => {
    let alive = true;
    const request = id && mode ? getFollowList(id, mode) : searchPeople(query.trim());
    request
      .then((list) => { if (alive) { setPeople(list ?? []); setError(null); } })
      .catch((e) => { if (alive) { setPeople([]); fail(e); } });
    return () => { alive = false; };
  }, [id, mode, query]);

  async function toggle(person: Person) {
    try {
      const { following } = await follow(person.id);
      setPeople((list) => (list ?? []).map((p) => (p.id === person.id ? { ...p, is_following: following } : p)));
    } catch (e) { fail(e); }
  }

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }} keyboardShouldPersistTaps="handled">
        <Text style={styles.title}>{mode === 'followers' ? tr('Seguidores') : mode === 'following' ? tr('Seguindo') : tr('Pessoas')}</Text>
        {!mode && <TextInput style={styles.input} value={query} onChangeText={setQuery} placeholder={tr('Buscar pelo nome')} placeholderTextColor={colors.inkSoft} />}
        {error && <Text style={{ color: colors.error }}>{error}</Text>}
        {people === null && <ActivityIndicator color={colors.primary} />}
        {people?.length === 0 && <Text style={styles.soft}>{tr('Ninguém encontrado.')}</Text>}
        {people?.map((p) => (
          <View key={p.id} style={styles.row}>
            <Pressable style={styles.person} onPress={() => router.push(`/usuario/${p.id}` as never)}>
              <Avatar url={p.avatar_url} name={p.name} />
              <Text style={styles.name}>{p.name ?? tr('Usuário')}</Text>
            </Pressable>
            {p.id !== user?.id && (
              <Button kind={p.is_following ? 'outline' : 'primary'} title={p.is_following ? tr('Seguindo') : tr('Seguir')} onPress={() => void toggle(p)} />
            )}
          </View>
        ))}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  soft: { color: colors.inkSoft, textAlign: 'center' },
  input: { minHeight: 48, borderWidth: 1, borderColor: colors.hairline, borderRadius: radius.small, padding: 12, fontSize: 16, color: colors.ink },
  row: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  person: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 10 },
  name: { flex: 1, fontSize: 16, fontWeight: '600', color: colors.ink },
});
