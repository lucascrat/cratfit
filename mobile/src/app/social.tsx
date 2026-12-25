import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { getCommunities, getMyCommunities, joinCommunity, leaveCommunity } from '@/api/social';
import { tr } from '@/i18n';
import { colors } from '@/theme';

export default function SocialScreen() {
  const [loading, setLoading] = useState(true);
  const [communities, setCommunities] = useState<any[]>([]);
  const [mine, setMine] = useState<any[]>([]);
  const [busy, setBusy] = useState<string | null>(null);

  const load = async () => {
    try {
      const [all, my] = await Promise.all([getCommunities(), getMyCommunities()]);
      setCommunities(Array.isArray(all) ? all : (all as any)?.communities ?? []);
      setMine(Array.isArray(my) ? my : []);
    } catch (e) { console.error(e); } finally { setLoading(false); }
  };

  useEffect(() => {
    (async () => {
      try {
        const [all, my] = await Promise.all([getCommunities(), getMyCommunities()]);
        setCommunities(Array.isArray(all) ? all : (all as any)?.communities ?? []);
        setMine(Array.isArray(my) ? my : []);
      } catch (e) { console.error(e); } finally { setLoading(false); }
    })();
  }, []);

  const isMember = (id: string) => mine.some((m) => m.id === id);

  const toggle = async (id: string) => {
    setBusy(id);
    try {
      if (isMember(id)) await leaveCommunity(id);
      else await joinCommunity(id);
      await load();
    } catch (e) { console.error(e); } finally { setBusy(null); }
  };

  if (loading) {
    return <SafeAreaView style={styles.center}><ActivityIndicator color={colors.primary} /></SafeAreaView>;
  }

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <Text style={styles.title}>{tr('Social')}</Text>
        <Text style={styles.section}>{tr('Comunidades')}</Text>
        {communities.length === 0 ? (
          <Text style={styles.empty}>{tr('Nenhuma comunidade encontrada.')}</Text>
        ) : communities.map((c) => (
          <View key={c.id} style={styles.card}>
            <View style={{ flex: 1 }}>
              <Text style={styles.name}>{c.name}</Text>
              {c.description ? <Text style={styles.desc}>{c.description}</Text> : null}
              {c.members_count != null ? <Text style={styles.meta}>{c.members_count} {tr('membros')}</Text> : null}
            </View>
            <Pressable
              style={[styles.btn, isMember(c.id) && styles.btnOutline]}
              onPress={() => toggle(c.id)}
              disabled={busy === c.id}>
              <Text style={[styles.btnText, isMember(c.id) && styles.btnTextOutline]}>
                {isMember(c.id) ? tr('Sair') : tr('Entrar')}
              </Text>
            </Pressable>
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
  section: { fontSize: 13, fontWeight: '700', color: colors.inkSoft, textTransform: 'uppercase', letterSpacing: 0.5 },
  card: { backgroundColor: colors.mint, borderRadius: 16, padding: 14, flexDirection: 'row', alignItems: 'center', gap: 12 },
  name: { fontSize: 16, fontWeight: '700', color: colors.ink },
  desc: { fontSize: 13, color: colors.inkSoft, marginTop: 2 },
  meta: { fontSize: 12, color: colors.inkSoft, marginTop: 4 },
  btn: { backgroundColor: colors.primary, borderRadius: 999, paddingVertical: 8, paddingHorizontal: 16 },
  btnOutline: { backgroundColor: colors.white, borderWidth: 1, borderColor: colors.hairline },
  btnText: { color: colors.white, fontSize: 14, fontWeight: '700' },
  btnTextOutline: { color: colors.ink },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 16 },
});
