import { useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { KeyboardAvoidingView, Pressable, ScrollView, Text, View } from 'react-native';
import { SafeAreaView, useSafeAreaInsets } from 'react-native-safe-area-context';

import { addComment, getComments, type Comment } from '@/api/feed';
import { useAuth } from '@/auth/auth';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Button, Card, Field } from '@/ui/controls';
import { reportPrompt } from '@/ui/feed-card';

export default function CommentsScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { user } = useAuth();
  const insets = useSafeAreaInsets();
  const [list, setList] = useState<Comment[]>([]);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const fail = (e: unknown) => setError(e instanceof Error ? e.message : tr('Erro inesperado'));

  const load = useCallback(() => getComments(String(id)).then((c) => setList(c ?? [])).catch(fail), [id]);
  useEffect(() => { void load(); }, [load]);

  async function send() {
    setBusy(true); setError(null);
    try { await addComment(String(id), text.trim()); setText(''); await load(); }
    catch (e) { fail(e); } finally { setBusy(false); }
  }

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <KeyboardAvoidingView style={{ flex: 1 }} behavior="padding" keyboardVerticalOffset={insets.top + 44}>
        <ScrollView contentContainerStyle={{ padding: 16, gap: 10 }} keyboardShouldPersistTaps="handled">
          {list.length === 0 && <Text style={{ color: colors.inkSoft, textAlign: 'center' }}>{tr('Nenhum comentário ainda.')}</Text>}
          {list.map((c) => (
            <Pressable key={c.id} onLongPress={() => { if (c.users?.id !== user?.id) reportPrompt('comment', c.id, c.users?.id, () => void load()); }}>
              <Card>
                <Text style={{ fontWeight: '700', color: colors.ink }}>{c.users?.name ?? tr('Usuário')}</Text>
                <Text style={{ color: colors.ink }}>{c.content}</Text>
              </Card>
            </Pressable>
          ))}
          {list.length > 0 && <Text style={{ color: colors.inkSoft, fontSize: 12 }}>{tr('Toque e segure um comentário para denunciar ou bloquear.')}</Text>}
          {error && <Text style={{ color: colors.error }}>{error}</Text>}
        </ScrollView>
        <View style={{ padding: 12, gap: 8 }}>
          <Field label={tr('Comentário')} value={text} onChangeText={setText} maxLength={500} />
          <Button title={tr('Enviar')} disabled={!text.trim()} loading={busy} onPress={() => void send()} />
        </View>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}
