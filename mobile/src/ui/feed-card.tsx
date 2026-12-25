import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { Image } from 'expo-image';
import { router } from 'expo-router';
import { useState } from 'react';
import { Alert, Pressable, StyleSheet, Text, View } from 'react-native';

import { block, like, report, type FeedItem } from '@/api/feed';
import { useAuth } from '@/auth/auth';
import { tr } from '@/i18n';
import { colors } from '@/theme';
import { Avatar } from '@/ui/avatar';
import { Card } from '@/ui/controls';
import { fmtDuration, num } from '@/util/format';

const fail = (e: unknown) => Alert.alert(tr('Erro inesperado'), e instanceof Error ? e.message : undefined);

export function reportPrompt(type: 'post' | 'comment', id: string, userId: string | undefined, onBlocked: () => void) {
  Alert.alert(tr('Denunciar ou bloquear'), undefined, [
    { text: tr('Denunciar como ofensivo'), onPress: () => void report(type, id, 'ofensivo').then(() => Alert.alert(tr('Denúncia enviada. Obrigado.'))).catch(fail) },
    ...(userId ? [{ text: tr('Bloquear pessoa'), style: 'destructive' as const, onPress: () => void block(userId).then(onBlocked).catch(fail) }] : []),
    { text: tr('Cancelar'), style: 'cancel' as const },
  ], { cancelable: true });
}

export function FeedCard({ item, onBlocked }: { item: FeedItem; onBlocked: () => void }) {
  const { user } = useAuth();
  const [liked, setLiked] = useState(!!item.liked_by_me);
  const [likes, setLikes] = useState(num(item.likes_count));
  const [sending, setSending] = useState(false);

  async function toggle() {
    if (sending) return;
    setSending(true);
    try {
      const res = await like(item.id);
      if (res.liked !== liked) setLikes(likes + (res.liked ? 1 : -1));
      setLiked(res.liked);
    } catch (e) { fail(e); } finally { setSending(false); }
  }

  return (
    <Card style={{ gap: 8 }}>
      <View style={styles.row}>
        <Pressable style={[styles.row, { flex: 1 }]} onPress={() => router.push(`/usuario/${item.user_id}` as never)}>
          <Avatar url={item.user_avatar_url} name={item.user_name} size={32} />
          <Text style={[styles.name, { flex: 1 }]}>{item.user_name ?? tr('Usuário')}</Text>
        </Pressable>
        {item.user_id !== user?.id && (
          <Pressable hitSlop={10} accessibilityLabel={tr('Denunciar ou bloquear')} onPress={() => reportPrompt('post', item.id, item.user_id, onBlocked)}>
            <MaterialIcons name="more-vert" size={22} color={colors.inkSoft} />
          </Pressable>
        )}
      </View>
      <Pressable onPress={() => router.push(`/atividade/${item.id}` as never)} style={{ gap: 4 }}>
        <Text style={styles.name}>{item.title ?? tr('Atividade')}</Text>
        {item.description ? <Text style={styles.text}>{item.description}</Text> : null}
        <Text style={styles.soft}>{num(item.distance_km).toFixed(2)} km • {item.pace ?? '--'} /km • {fmtDuration(num(item.duration_seconds))}</Text>
        {item.photo_urls?.[0] ? <Image source={item.photo_urls[0]} style={styles.photo} contentFit="cover" /> : null}
      </Pressable>
      <View style={[styles.row, { gap: 20 }]}>
        <Pressable hitSlop={10} style={styles.row} onPress={() => void toggle()} accessibilityLabel={tr('Curtir')}>
          <MaterialIcons name={liked ? 'favorite' : 'favorite-border'} size={22} color={liked ? colors.error : colors.inkSoft} />
          <Text style={styles.soft}>{likes}</Text>
        </Pressable>
        <Pressable hitSlop={10} style={styles.row} accessibilityLabel={tr('Comentários')} onPress={() => router.push(`/comentarios/${item.id}` as never)}>
          <MaterialIcons name="chat-bubble-outline" size={22} color={colors.inkSoft} />
          <Text style={styles.soft}>{num(item.comments_count)}</Text>
        </Pressable>
      </View>
    </Card>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  name: { fontSize: 15, fontWeight: '700', color: colors.ink },
  text: { fontSize: 14, color: colors.ink },
  soft: { fontSize: 13, color: colors.inkSoft },
  photo: { height: 200, borderRadius: 12, marginTop: 6 },
});
