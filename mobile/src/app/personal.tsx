import { useRef, useState, type ComponentRef } from 'react';
import { ActivityIndicator, KeyboardAvoidingView, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView, useSafeAreaInsets } from 'react-native-safe-area-context';

import { chatWithPersonal, type ChatMessage } from '@/api/personal';
import { tr } from '@/i18n';
import { colors } from '@/theme';

export default function PersonalScreen() {
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const scrollRef = useRef<ComponentRef<typeof ScrollView>>(null);

  const insets = useSafeAreaInsets();

  const send = async () => {
    const text = input.trim();
    if (!text || sending) return;
    const next: ChatMessage[] = [...messages, { role: 'user', content: text }];
    setMessages(next);
    setInput('');
    setSending(true);
    setError(null);
    try {
      const reply = await chatWithPersonal(next);
      setMessages([...next, { role: 'assistant', content: reply }]);
    } catch (e: any) {
      setError(e?.message ?? tr('Erro inesperado'));
    } finally {
      setSending(false);
      requestAnimationFrame(() => scrollRef.current?.scrollToEnd({ animated: true }));
    }
  };

  return (
    <SafeAreaView style={styles.wrap} edges={['bottom']}>
      {/* o deslocamento é a altura do cabeçalho com o botão de voltar */}
      <KeyboardAvoidingView style={{ flex: 1 }} behavior="padding" keyboardVerticalOffset={insets.top + 44}>
      <Text style={styles.title}>{tr('Personal IA')}</Text>
      <ScrollView
        ref={scrollRef}
        style={{ flex: 1 }}
        contentContainerStyle={{ padding: 16, gap: 12 }}
        onContentSizeChange={() => scrollRef.current?.scrollToEnd({ animated: true })}>
        {messages.length === 0 && (
          <Text style={styles.empty}>{tr('Pergunte qualquer coisa sobre treino, corrida ou nutrição.')}</Text>
        )}
        {messages.map((m, i) => (
          <View key={i} style={[styles.bubble, m.role === 'user' ? styles.userBubble : styles.aiBubble]}>
            <Text style={[styles.bubbleText, m.role === 'user' && styles.userText]}>{m.content}</Text>
          </View>
        ))}
        {sending && <ActivityIndicator color={colors.primary} />}
        {error && <Text style={styles.error}>{error}</Text>}
      </ScrollView>

      <View style={styles.inputRow}>
        <TextInput
          style={styles.input}
          value={input}
          onChangeText={setInput}
          placeholder={tr('Escreva sua mensagem...')}
          placeholderTextColor={colors.inkSoft}
          multiline
        />
        <Pressable style={[styles.sendBtn, (!input.trim() || sending) && { opacity: 0.5 }]} onPress={send} disabled={!input.trim() || sending}>
          <Text style={styles.sendText}>{tr('Enviar')}</Text>
        </Pressable>
      </View>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink, padding: 16, paddingBottom: 8 },
  empty: { fontSize: 14, color: colors.inkSoft, textAlign: 'center', padding: 24 },
  bubble: { maxWidth: '85%', borderRadius: 16, padding: 12 },
  userBubble: { alignSelf: 'flex-end', backgroundColor: colors.primary },
  aiBubble: { alignSelf: 'flex-start', backgroundColor: colors.mint },
  bubbleText: { fontSize: 15, color: colors.ink },
  userText: { color: colors.white },
  error: { color: colors.error, fontSize: 13, textAlign: 'center' },
  inputRow: { flexDirection: 'row', alignItems: 'flex-end', gap: 8, padding: 12, borderTopWidth: 1, borderTopColor: colors.hairline },
  input: { flex: 1, minHeight: 44, maxHeight: 120, borderWidth: 1, borderColor: colors.hairline, borderRadius: 12, paddingHorizontal: 12, paddingVertical: 8, fontSize: 15, color: colors.ink },
  sendBtn: { backgroundColor: colors.primary, borderRadius: 12, paddingHorizontal: 16, paddingVertical: 12 },
  sendText: { color: colors.white, fontSize: 15, fontWeight: '700' },
});
