/** Perfil (parte 1): quem está logado, idioma, termos, sair e excluir a conta. O resto vem nas próximas partes. */
import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { Image } from 'expo-image';
import { useState } from 'react';
import { Modal, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { deleteAccount, logout, useAuth } from '@/auth/auth';
import { chosenLanguage, LANGUAGES, setLanguage, tr, type Lang } from '@/i18n';
import { colors, radius } from '@/theme';
import { Button, Card } from '@/ui/controls';
import { openSite } from '@/ui/terms';

export default function ProfileTab() {
  const { user } = useAuth();
  const chosen = chosenLanguage();
  const [deleting, setDeleting] = useState(false);
  const initial = (user?.name || user?.email || '?').trim().charAt(0).toUpperCase();

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['top']}>
      <ScrollView contentContainerStyle={{ padding: 20, gap: 16 }}>
        <View style={styles.header}>
          {user?.avatar_url ? (
            <Image source={user.avatar_url} style={styles.avatar} />
          ) : (
            <View style={[styles.avatar, styles.avatarEmpty]}><Text style={styles.initial}>{initial}</Text></View>
          )}
          <View style={{ flex: 1 }}>
            <Text style={styles.name} numberOfLines={1}>{user?.name || tr('Perfil')}</Text>
            <Text style={styles.email} numberOfLines={1}>{user?.email}</Text>
          </View>
        </View>

        <Card>
          <Text style={styles.cardTitle}>{tr('Idioma')}</Text>
          {([[null, tr('Automático (idioma do celular)')], ...LANGUAGES] as [Lang | null, string][]).map(([code, label]) => (
            <Pressable
              key={code ?? 'auto'}
              accessibilityRole="radio"
              accessibilityState={{ selected: code === chosen }}
              style={styles.option}
              onPress={() => { if (code !== chosen) setLanguage(code); }}>
              <MaterialIcons name={code === chosen ? 'radio-button-checked' : 'radio-button-unchecked'} size={22} color={colors.primary} />
              <Text style={styles.optionText}>{label}</Text>
            </Pressable>
          ))}
        </Card>

        <View style={{ flexDirection: 'row', justifyContent: 'center' }}>
          <Button kind="text" title={tr('Termos de uso')} onPress={() => openSite('/termos')} />
          <Button kind="text" title={tr('Privacidade')} onPress={() => openSite('/privacidade')} />
        </View>

        <Button kind="outline" title={tr('Sair')} onPress={() => void logout()} />
        <Button kind="danger" title={tr('Excluir minha conta')} onPress={() => setDeleting(true)} />
      </ScrollView>
      {deleting && <DeleteAccountDialog onClose={() => setDeleting(false)} />}
    </SafeAreaView>
  );
}

/** Confirmação por escrito antes de apagar tudo (exigência da Apple e do Google). */
function DeleteAccountDialog({ onClose }: { onClose: () => void }) {
  const [typed, setTyped] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const word = tr('EXCLUIR##digitar'); // só confere aqui; o servidor recebe sempre "EXCLUIR"
  const ok = typed.trim().toLowerCase() === word.toLowerCase();

  async function confirm() {
    setSending(true);
    setError(null);
    try { await deleteAccount(); }
    catch (e) { setError(e instanceof Error ? e.message : tr('Erro inesperado')); setSending(false); }
  }

  return (
    <Modal transparent animationType="fade" onRequestClose={() => { if (!sending) onClose(); }}>
      <View style={styles.backdrop}>
        <View style={styles.dialog}>
          <Text style={styles.dialogTitle}>{tr('Excluir a conta?')}</Text>
          <Text style={styles.dialogText}>
            {tr('Isso apaga para sempre seus treinos, corridas, refeições, publicações, fotos e vídeos. Não dá para desfazer.')}
          </Text>
          <TextInput
            value={typed} onChangeText={setTyped} placeholder={tr('Digite {0}', word)} autoCapitalize="characters"
            placeholderTextColor={colors.inkSoft} style={styles.input} accessibilityLabel={tr('Digite {0}', word)}
          />
          {error && <Text style={{ color: colors.error }}>{error}</Text>}
          <View style={{ flexDirection: 'row', justifyContent: 'flex-end', gap: 8 }}>
            <Button kind="text" title={tr('Cancelar')} disabled={sending} onPress={onClose} />
            <Button kind="danger" title={tr('Excluir')} disabled={!ok} loading={sending} onPress={() => void confirm()} />
          </View>
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  header: { flexDirection: 'row', alignItems: 'center', gap: 14 },
  avatar: { width: 64, height: 64, borderRadius: 32 },
  avatarEmpty: { backgroundColor: colors.primarySoft, alignItems: 'center', justifyContent: 'center' },
  initial: { fontSize: 26, fontWeight: '700', color: colors.primaryDeep },
  name: { fontSize: 22, fontWeight: '700', color: colors.ink },
  email: { fontSize: 14, color: colors.inkSoft },
  cardTitle: { fontSize: 17, fontWeight: '700', color: colors.ink, marginBottom: 4 },
  option: { flexDirection: 'row', alignItems: 'center', gap: 10, minHeight: 44 },
  optionText: { fontSize: 16, color: colors.ink, flex: 1 },
  backdrop: { flex: 1, backgroundColor: 'rgba(0,0,0,0.4)', justifyContent: 'center', padding: 24 },
  dialog: { backgroundColor: colors.white, borderRadius: radius.medium, padding: 20, gap: 12 },
  dialogTitle: { fontSize: 20, fontWeight: '700', color: colors.ink },
  dialogText: { fontSize: 15, color: colors.ink },
  input: { minHeight: 48, borderWidth: 1, borderColor: colors.hairline, borderRadius: radius.small, paddingHorizontal: 12, fontSize: 16, color: colors.ink },
});
