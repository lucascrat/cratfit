/** Perfil público: números, seguir, publicações e bloqueio. */
import { router, useFocusEffect, useLocalSearchParams } from 'expo-router';
import { useCallback, useState } from 'react';
import { ActivityIndicator, Alert, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { block, type FeedItem } from '@/api/feed';
import { follow, getProfile, getUserPosts, type Profile } from '@/api/social';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Avatar } from '@/ui/avatar';
import { Button } from '@/ui/controls';
import { FeedCard } from '@/ui/feed-card';
import { num } from '@/util/format';

export default function UserScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const [profile, setProfile] = useState<Profile | null>(null);
  const [posts, setPosts] = useState<FeedItem[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const fail = (e: unknown) => setError(e instanceof Error ? e.message : tr('Erro inesperado'));

  const load = useCallback(async () => {
    try {
      const [p, list] = await Promise.all([getProfile(String(id)), getUserPosts(String(id))]);
      setProfile(p); setPosts(list ?? []); setError(null);
    } catch (e) { fail(e); }
  }, [id]);
  useFocusEffect(useCallback(() => { void load(); }, [load]));

  if (!profile) {
    return <SafeAreaView style={styles.center}>{error ? <Text style={styles.error}>{error}</Text> : <ActivityIndicator color={colors.primary} />}</SafeAreaView>;
  }

  async function run(action: () => Promise<unknown>) {
    setBusy(true);
    try { await action(); await load(); }
    catch (e) { fail(e); }
    finally { setBusy(false); }
  }

  const askBlock = () => Alert.alert(tr('Bloquear pessoa'), undefined, [
    { text: tr('Cancelar'), style: 'cancel' },
    { text: tr('Bloquear'), style: 'destructive', onPress: () => void run(() => block(profile.id)) },
  ]);

  const count = (value: unknown, label: string, mode?: 'followers' | 'following') => (
    <Pressable style={styles.count} disabled={!mode} onPress={() => router.push({ pathname: '/pessoas' as never, params: { id: profile.id, mode } } as never)}>
      <Text style={styles.number}>{num(value)}</Text>
      <Text style={styles.soft}>{label}</Text>
    </Pressable>
  );

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <View style={{ alignItems: 'center', gap: 6 }}>
          <Avatar url={profile.avatar_url} name={profile.name} size={88} />
          <Text style={styles.title}>{profile.name ?? tr('Usuário')}</Text>
          {profile.location ? <Text style={styles.soft}>{profile.location}</Text> : null}
          {profile.bio ? <Text style={styles.bio}>{profile.bio}</Text> : null}
        </View>
        <View style={{ flexDirection: 'row' }}>
          {count(profile.posts_count, tr('Publicações'))}
          {count(profile.followers_count, tr('Seguidores'), 'followers')}
          {count(profile.following_count, tr('Seguindo'), 'following')}
          {count(Math.round(num(profile.posts_km)), 'km')}
        </View>
        {!profile.is_me && (profile.is_blocked
          ? <Button kind="outline" title={tr('Desbloquear')} loading={busy} onPress={() => void run(() => block(profile.id))} />
          : <>
              <Button kind={profile.is_following ? 'outline' : 'primary'} title={profile.is_following ? tr('Seguindo') : tr('Seguir')} loading={busy} onPress={() => void run(() => follow(profile.id))} />
              <Button kind="text" title={tr('Bloquear pessoa')} disabled={busy} onPress={askBlock} />
            </>)}
        {error && <Text style={styles.error}>{error}</Text>}
        {posts.map((item) => <FeedCard key={item.id} item={item} onBlocked={() => void load()} />)}
        {posts.length === 0 && <Text style={[styles.soft, { textAlign: 'center' }]}>{tr('Nenhuma publicação ainda.')}</Text>}
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  center: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.white },
  title: { fontSize: 22, fontWeight: '700', color: colors.ink },
  bio: { fontSize: 14, color: colors.ink, textAlign: 'center' },
  soft: { fontSize: 13, color: colors.inkSoft },
  count: { flex: 1, alignItems: 'center' },
  number: { fontSize: 20, fontWeight: '700', color: colors.ink },
  error: { color: colors.error, textAlign: 'center' },
});
