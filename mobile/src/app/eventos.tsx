/** Próximos eventos: participar ou sair. */
import { Image } from 'expo-image';
import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, Text } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { getEvents, joinEvent, leaveEvent, type Event } from '@/api/social';
import { locale, tr } from '@/i18n';
import { colors, radius } from '@/theme';
import { Button, Card } from '@/ui/controls';
import { num } from '@/util/format';

export default function EventsScreen() {
  const [events, setEvents] = useState<Event[] | null>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const fail = (e: unknown) => setError(e instanceof Error ? e.message : tr('Erro inesperado'));

  const load = useCallback(() => getEvents().then((list) => setEvents(list ?? [])).catch((e) => { setEvents((v) => v ?? []); fail(e); }), []);
  useEffect(() => { void load(); }, [load]);

  async function toggle(event: Event) {
    setBusy(event.id); setError(null);
    try { await (event.joined_by_me ? leaveEvent(event.id) : joinEvent(event.id)); await load(); }
    catch (e) { fail(e); }
    finally { setBusy(null); }
  }

  return (
    <SafeAreaView style={{ flex: 1, backgroundColor: colors.white }} edges={['bottom']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }}>
        <Text style={{ fontSize: 24, fontWeight: '700', color: colors.ink }}>{tr('Eventos')}</Text>
        {error && <Text style={{ color: colors.error }}>{error}</Text>}
        {events === null && <ActivityIndicator color={colors.primary} />}
        {events?.length === 0 && <Text style={{ color: colors.inkSoft, textAlign: 'center' }}>{tr('Nenhum evento por enquanto.')}</Text>}
        {events?.map((e) => (
          <Card key={e.id} style={{ gap: 6 }}>
            {e.cover_image ? <Image source={e.cover_image} style={{ height: 140, borderRadius: radius.small }} contentFit="cover" /> : null}
            <Text style={{ fontSize: 16, fontWeight: '700', color: colors.ink }}>{e.title}</Text>
            {e.event_date ? <Text style={{ color: colors.primary, fontWeight: '600' }}>{new Date(e.event_date).toLocaleString(locale(), { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' })}</Text> : null}
            {e.location ? <Text style={{ color: colors.inkSoft }}>{e.location}</Text> : null}
            {e.description ? <Text style={{ color: colors.ink }}>{e.description}</Text> : null}
            <Text style={{ color: colors.inkSoft, fontSize: 13 }}>{tr('{0} participante(s)', num(e.participants_count))}</Text>
            <Button kind={e.joined_by_me ? 'outline' : 'primary'} title={e.joined_by_me ? tr('Sair do evento') : tr('Participar')} loading={busy === e.id} onPress={() => void toggle(e)} />
          </Card>
        ))}
      </ScrollView>
    </SafeAreaView>
  );
}
