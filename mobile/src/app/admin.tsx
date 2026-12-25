import { useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { adminLogin, getAdminExercises, getAdminSponsors, getAdminTrainingPlans, getAdminUsers, getAdminVideos } from '@/api/admin';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Button, Card } from '@/ui/controls';

type Summary = { users: any[]; exercises: any[]; sponsors: any[]; videos: any[]; plans: any[] };

export default function AdminScreen() {
  const [password, setPassword] = useState('');
  const [token, setToken] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [summary, setSummary] = useState<Summary | null>(null);

  const adminLoginHandler = async () => {
    setLoading(true);
    setError(null);
    try {
      const t = await adminLogin(password);
      setToken(t);
      const [users, exercises, sponsors, videos, plans] = await Promise.all([
        getAdminUsers(t), getAdminExercises(t), getAdminSponsors(t), getAdminVideos(t), getAdminTrainingPlans(t),
      ]);
      setSummary({ users: users ?? [], exercises: exercises ?? [], sponsors: sponsors ?? [], videos: videos ?? [], plans: plans ?? [] });
    } catch (e: any) {
      setError(e?.message ?? tr('Erro inesperado'));
    } finally {
      setLoading(false);
    }
  };

  if (!token) {
    return (
      <SafeAreaView style={styles.wrap} edges={['bottom']}>
        <ScrollView contentContainerStyle={{ padding: 16, gap: 16 }}>
          <Text style={styles.title}>{tr('Admin')}</Text>
          <Card>
            <Text style={styles.label}>{tr('Senha de administrador')}</Text>
            <TextInput
              style={styles.input}
              value={password}
              onChangeText={setPassword}
              secureTextEntry
              placeholder={tr('Senha')}
              placeholderTextColor={colors.inkSoft}
            />
            {error && <Text style={styles.error}>{error}</Text>}
            <Button title={loading ? tr('Entrando...') : tr('Entrar')} onPress={() => void adminLoginHandler()} disabled={!password || loading} loading={loading} />
          </Card>
        </ScrollView>
      </SafeAreaView>
    );
  }

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <Text style={styles.title}>{tr('Admin')}</Text>
        {loading ? <ActivityIndicator color={colors.primary} /> : summary && (
          <>
            <Stat label={tr('Usuários')} value={summary.users.length} />
            <Stat label={tr('Exercícios')} value={summary.exercises.length} />
            <Stat label={tr('Patrocinadores')} value={summary.sponsors.length} />
            <Stat label={tr('Vídeos')} value={summary.videos.length} />
            <Stat label={tr('Planos de treino')} value={summary.plans.length} />

            <Text style={styles.section}>{tr('Usuários')}</Text>
            {summary.users.slice(0, 10).map((u, i) => (
              <View key={u.id ?? i} style={styles.row}>
                <Text style={styles.rowMain}>{u.name ?? '—'}</Text>
                <Text style={styles.rowSub}>{u.email}</Text>
              </View>
            ))}
          </>
        )}
      </ScrollView>
    </SafeAreaView>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <View style={styles.stat}>
      <Text style={styles.statLabel}>{label}</Text>
      <Text style={styles.statValue}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  label: { fontSize: 14, color: colors.inkSoft, marginBottom: 8 },
  input: { minHeight: 48, borderWidth: 1, borderColor: colors.hairline, borderRadius: 12, paddingHorizontal: 12, fontSize: 16, color: colors.ink, marginBottom: 12 },
  error: { color: colors.error, fontSize: 14, marginBottom: 8 },
  section: { fontSize: 13, fontWeight: '700', color: colors.inkSoft, textTransform: 'uppercase', letterSpacing: 0.5, marginTop: 8 },
  stat: { backgroundColor: colors.mint, borderRadius: 16, padding: 14, flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  statLabel: { fontSize: 15, color: colors.ink, fontWeight: '600' },
  statValue: { fontSize: 20, color: colors.primary, fontWeight: '700' },
  row: { backgroundColor: colors.mint, borderRadius: 12, padding: 12 },
  rowMain: { fontSize: 14, fontWeight: '600', color: colors.ink },
  rowSub: { fontSize: 12, color: colors.inkSoft, marginTop: 2 },
});
