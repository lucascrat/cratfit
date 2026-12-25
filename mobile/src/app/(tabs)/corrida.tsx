/** Atividade por GPS: mapa ao vivo, parciais, pausa automática, avisos de voz e revisão antes de salvar. */
import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import * as Haptics from 'expo-haptics';
import { activateKeepAwakeAsync, deactivateKeepAwake } from 'expo-keep-awake';
import * as Location from 'expo-location';
import { useFocusEffect } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { Alert, Linking, Pressable, ScrollView, StyleSheet, Switch, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { createActivity } from '@/api/activities';
import { ApiError } from '@/api/client';
import { enqueueActivity } from '@/api/offline';
import { getFitnessProfile } from '@/api/profile';
import { autoPaused, GPS_OPTIONS, discardRun, elapsedMs, finishRun, pauseRun, recoverRun, requestPermission, resumeRun, startRun, useRun, type Run } from '@/api/tracking';
import { useAuth } from '@/auth/auth';
import { naturalBreak } from '@/monetization/ads';
import { tr, trKey } from '@/i18n';
import { colors, radius } from '@/theme';
import { Button, Card, Field } from '@/ui/controls';
import { RunMap } from '@/ui/run-map';
import { ShareImage } from '@/ui/share-card';
import { Splits } from '@/ui/splits';
import { fmtDuration, formatPace, num } from '@/util/format';
import { bmr, splitsFrom, type ActivityType } from '@/util/run';

const TYPES: [ActivityType, string, 'directions-run' | 'directions-walk' | 'directions-bike'][] = [
  ['running', trKey('Corrida'), 'directions-run'], ['walking', trKey('Caminhada'), 'directions-walk'], ['cycling', trKey('Ciclismo'), 'directions-bike'],
];
const SPLITS = [100, 200, 400, 500, 1000];
const EFFORTS: [number, string][] = [[2, trKey('😌 Muito leve')], [4, trKey('🙂 Leve')], [6, trKey('😐 Moderado')], [8, trKey('😤 Intenso')], [10, trKey('🔥 Máximo')]];
const titleOf = (type: ActivityType) => tr(TYPES.find((t) => t[0] === type)![1]);
const buzz = () => void Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Heavy).catch(() => {});

export default function CorridaTab() {
  const run = useRun();
  useEffect(() => { void recoverRun(); }, []);
  useEffect(() => {
    if (run.phase !== 'running') return;
    void activateKeepAwakeAsync('run').catch(() => {});
    return () => { void deactivateKeepAwake('run').catch(() => {}); };
  }, [run.phase]);

  if (run.phase === 'idle') return <Ready />;
  if (run.phase === 'review') return <Review key={run.id} run={run} />;
  return <Live run={run} />;
}

/** Antes de começar: mapa, sinal do GPS, modalidade e opções. */
function Ready() {
  const [type, setType] = useState<ActivityType>('running');
  const [autoPause, setAutoPause] = useState(false);
  const [voice, setVoice] = useState(true);
  const [splitM, setSplitM] = useState(1000);
  const [here, setHere] = useState<{ lat: number; lng: number } | null>(null);
  const [accuracy, setAccuracy] = useState<number | null>(null);
  const [body, setBody] = useState(() => bmr(70, 175, 30, true));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    getFitnessProfile().then((p) => {
      if (!p) return;
      const age = p.birth_date ? new Date().getFullYear() - Number(p.birth_date.slice(0, 4)) : 30;
      setBody(bmr(num(p.weight_kg) || 70, num(p.height_cm) || 175, age, !/^f/i.test(p.gender ?? '')));
    }).catch(() => {});
  }, []);

  // acompanha o sinal do GPS enquanto a tela está aberta
  useFocusEffect(useCallback(() => {
    let alive = true;
    let watch: Location.LocationSubscription | undefined;
    void (async () => {
      if ((await requestPermission()) === 'denied') return;
      const sub = await Location.watchPositionAsync(GPS_OPTIONS, ({ coords }) => {
        setHere({ lat: coords.latitude, lng: coords.longitude });
        setAccuracy(coords.accuracy ?? null);
      });
      if (alive) watch = sub; else sub.remove();
    })().catch(() => {});
    return () => { alive = false; watch?.remove(); };
  }, []));

  async function start() {
    setBusy(true); setError(null);
    try {
      const permission = await requestPermission();
      if (permission !== 'ok') {
        Alert.alert(
          permission === 'denied' ? tr('Permissão de localização negada.') : tr('Localização aproximada'),
          permission === 'denied' ? tr('Libere a localização nos ajustes do celular para registrar a corrida.') : tr('Ative a localização precisa do FitCrat nos ajustes para medir o percurso.'), [
          { text: tr('Cancelar'), style: 'cancel' },
          { text: tr('Abrir ajustes'), onPress: () => void Linking.openSettings() },
        ]);
        return;
      }
      buzz();
      await startRun({ type, autoPause, voice, splitM, bmr: body });
    } catch (e) { setError(e instanceof Error ? e.message : tr('Erro inesperado')); }
    finally { setBusy(false); }
  }

  const signal = accuracy == null ? tr('Buscando GPS') : accuracy <= 10 ? tr('GPS ótimo') : accuracy <= 25 ? tr('GPS bom') : tr('GPS fraco');
  const precision = accuracy == null ? signal : `${signal} • ±${Math.round(accuracy)} m`;
  return (
    <SafeAreaView style={styles.wrap} edges={['top']}>
      <View style={{ flex: 1 }}>
        <RunMap points={[]} here={here} live style={{ flex: 1 }} />
        <View style={styles.badge}><Text style={styles.badgeText}>{precision}</Text></View>
      </View>
      <View style={styles.panel}>
        <View style={styles.chips}>
          {TYPES.map(([key, label, icon]) => (
            <Pressable key={key} accessibilityState={{ selected: type === key }} onPress={() => setType(key)} style={[styles.chip, styles.typeChip, type === key && styles.chipOn]}>
              <MaterialIcons name={icon} size={22} color={type === key ? colors.white : colors.ink} />
              <Text style={[styles.chipText, type === key && styles.chipTextOn]}>{tr(label)}</Text>
            </Pressable>
          ))}
        </View>
        <Option label={tr('Avisos de voz')} value={voice} onChange={setVoice} />
        <Option label={tr('Pausa automática')} value={autoPause} onChange={setAutoPause} />
        <Text style={styles.soft}>{tr('Parciais a cada')}</Text>
        <View style={styles.chips}>
          {SPLITS.map((m) => (
            <Pressable key={m} onPress={() => setSplitM(m)} style={[styles.chip, { flex: 1 }, splitM === m && styles.chipOn]}>
              <Text style={[styles.chipText, splitM === m && styles.chipTextOn]}>{m === 1000 ? '1 km' : `${m} m`}</Text>
            </Pressable>
          ))}
        </View>
        {error && <Text style={styles.error}>{error}</Text>}
        <Button title={tr('Iniciar')} loading={busy} onPress={() => void start()} />
      </View>
    </SafeAreaView>
  );
}

/** Durante a atividade. */
function Live({ run }: { run: Run }) {
  const [now, setNow] = useState(() => Date.now());
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 500);
    return () => clearInterval(timer);
  }, []);

  const at = Math.max(now, run.resumedAt);
  const seconds = Math.floor(elapsedMs(run, at) / 1000);
  const km = run.distanceM / 1000;
  const splits = splitsFrom(run.route, run.splitM);
  const stopped = autoPaused(run, at);

  async function act(action: () => Promise<unknown>) {
    if (busy) return;
    setBusy(true); buzz();
    try { await action(); }
    catch (e) { Alert.alert(tr('Erro inesperado'), e instanceof Error ? e.message : undefined); }
    finally { setBusy(false); }
  }

  return (
    <SafeAreaView style={styles.wrap} edges={['top']}>
      <RunMap points={run.route} live style={{ flex: 1 }} />
      <View style={styles.panel}>
        {(run.phase === 'paused' || stopped) && (
          <Text style={styles.paused}>{stopped ? tr('PAUSA AUTOMÁTICA • ande para continuar') : tr('PAUSADO')}</Text>
        )}
        {!run.background && <Text style={styles.error}>{tr('Mantenha a tela ligada: esta versão de teste não grava em segundo plano.')}</Text>}
        <View style={styles.center}>
          <Text style={styles.huge}>{km.toFixed(2)}</Text>
          <Text style={styles.soft}>{tr('Distância (km)')}</Text>
        </View>
        <View style={styles.grid}>
          <Stat label={tr('Tempo')} value={fmtDuration(seconds)} />
          <Stat label={tr('Ritmo médio')} value={formatPace(seconds, km)} />
          {run.type === 'cycling'
            ? <Stat label={tr('Velocidade (km/h)')} value={(at - run.lastMoveAt < 6000 ? run.speed * 3.6 : 0).toFixed(1)} />
            : <Stat label={tr('Ritmo atual (/km)')} value={run.speed > 0.3 && !stopped && at - run.lastMoveAt < 6000 ? formatPace(1000 / run.speed, 1) : '--:--'} />}
          <Stat label={tr('Calorias')} value={String(Math.round(run.calories))} />
          <Stat label={tr('Subida')} value={`${Math.round(run.elevationM)} m`} />
          <Stat label={tr('Vel. máx')} value={(run.maxSpeed * 3.6).toFixed(1)} />
        </View>
        {splits.length > 0 && <Text style={styles.soft}>{tr('Parcial {0} • {1}', splits.length, fmtDuration(splits[splits.length - 1]))}</Text>}
        <View style={styles.chips}>
          {run.phase === 'running'
            ? <Button style={{ flex: 1 }} title={tr('Pausar')} disabled={busy} onPress={() => void act(pauseRun)} />
            : <Button style={{ flex: 1 }} title={tr('Continuar')} disabled={busy} onPress={() => void act(resumeRun)} />}
          <Button style={{ flex: 1 }} kind="outline" title={tr('Finalizar')} disabled={busy} onPress={() => void act(finishRun)} />
        </View>
      </View>
    </SafeAreaView>
  );
}

/** Revisão antes de salvar. */
function Review({ run }: { run: Run }) {
  const { user } = useAuth();
  const [title, setTitle] = useState(() => titleOf(run.type));
  const [notes, setNotes] = useState('');
  const [effort, setEffort] = useState<number | null>(null);
  const [publish, setPublish] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const seconds = Math.floor(run.accumulatedMs / 1000);
  const km = run.distanceM / 1000;

  async function save() {
    setBusy(true); setError(null);
    const payload = {
      client_id: run.id,
      title: title.trim() || titleOf(run.type),
      type: run.type,
      distance_km: Math.round(km * 1000) / 1000,
      duration_seconds: seconds,
      pace: formatPace(seconds, km),
      calories: Math.round(run.calories),
      elevation_gain_m: Math.round(run.elevationM),
      route_data: run.route,
      notes: notes.trim() || null,
      effort_level: effort,
      performed_at: new Date(run.startedAt).toISOString(),
      is_public: publish,
    };
    try {
      let message = tr('Atividade salva!');
      try { await createActivity(payload); }
      catch (e) {
        if (!(e instanceof ApiError) || (e.status !== 0 && e.status < 500) || !user) throw e;
        enqueueActivity(user.id, payload);
        message = tr('Salva offline. Vamos enviar quando voltar a internet.');
      }
      await discardRun();
      Alert.alert(message, undefined, [{ text: 'OK', onPress: () => naturalBreak(user?.id) }]);
    } catch (e) { setError(e instanceof Error ? e.message : tr('Erro inesperado')); setBusy(false); }
  }

  const discard = () =>
    Alert.alert(tr('Descartar atividade?'), tr('Os dados desta atividade serão perdidos e não poderão ser recuperados.'), [
      { text: tr('Cancelar'), style: 'cancel' },
      { text: tr('Descartar'), style: 'destructive', onPress: () => void discardRun() },
    ]);

  return (
    <SafeAreaView style={styles.wrap} edges={['top']}>
      <ScrollView contentContainerStyle={{ padding: 16, gap: 12 }} keyboardShouldPersistTaps="handled" automaticallyAdjustKeyboardInsets>
        <Text style={styles.title}>{tr('Resumo da atividade')}</Text>
        {run.route.length > 1 && <RunMap points={run.route} style={styles.reviewMap} />}
        <Card>
          <View style={styles.grid}>
            <Stat label={tr('Distância')} value={`${km.toFixed(2)} km`} />
            <Stat label={tr('Tempo')} value={fmtDuration(seconds)} />
            <Stat label={tr('Ritmo médio')} value={formatPace(seconds, km)} />
            <Stat label={tr('Calorias')} value={String(Math.round(run.calories))} />
            <Stat label={tr('Subida')} value={`${Math.round(run.elevationM)} m`} />
            <Stat label={tr('Vel. máx')} value={(run.maxSpeed * 3.6).toFixed(1)} />
          </View>
        </Card>
        <Splits splits={splitsFrom(run.route, run.splitM)} splitM={run.splitM} />
        <Field label={tr('Título')} value={title} onChangeText={setTitle} maxLength={80} />
        <Field label={tr('Notas (opcional)')} value={notes} onChangeText={setNotes} multiline maxLength={500} />
        <Text style={styles.soft}>{tr('Como foi o esforço?')}</Text>
        <View style={[styles.chips, { flexWrap: 'wrap' }]}>
          {EFFORTS.map(([value, label]) => (
            <Pressable key={value} onPress={() => setEffort(value)} style={[styles.chip, effort === value && styles.chipOn]}>
              <Text style={[styles.chipText, effort === value && styles.chipTextOn]}>{tr(label)}</Text>
            </Pressable>
          ))}
        </View>
        <Option label={tr('Publicar no feed')} value={publish} onChange={setPublish} />
        {error && <Text style={styles.error}>{error}</Text>}
        <Button title={tr('Salvar atividade')} loading={busy} onPress={() => void save()} />
        <ShareImage title={title} points={run.route} stats={[[tr('Distância'), `${km.toFixed(2)} km`], [tr('Tempo'), fmtDuration(seconds)], [tr('Ritmo'), `${formatPace(seconds, km)} /km`]]} />
        <Button kind="danger" title={tr('Descartar')} disabled={busy} onPress={discard} />
      </ScrollView>
    </SafeAreaView>
  );
}

function Option({ label, value, onChange }: { label: string; value: boolean; onChange: (v: boolean) => void }) {
  return (
    <Pressable style={styles.option} onPress={() => onChange(!value)}>
      <Text style={styles.optionText}>{label}</Text>
      <Switch value={value} onValueChange={onChange} trackColor={{ true: colors.primary }} />
    </Pressable>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <View style={styles.stat}>
      <Text style={styles.statValue}>{value}</Text>
      <Text style={styles.statLabel}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flex: 1, backgroundColor: colors.white },
  panel: { padding: 16, gap: 10 },
  center: { alignItems: 'center' },
  title: { fontSize: 24, fontWeight: '700', color: colors.ink },
  huge: { fontSize: 56, fontWeight: '700', color: colors.ink, fontVariant: ['tabular-nums'] },
  grid: { flexDirection: 'row', flexWrap: 'wrap', rowGap: 10 },
  stat: { width: '33.3%', alignItems: 'center' },
  statValue: { fontSize: 20, fontWeight: '700', color: colors.ink, fontVariant: ['tabular-nums'] },
  statLabel: { fontSize: 11, color: colors.inkSoft, textAlign: 'center' },
  soft: { fontSize: 13, color: colors.inkSoft, textAlign: 'center' },
  chips: { flexDirection: 'row', gap: 8 },
  chip: { minHeight: 40, paddingHorizontal: 10, borderRadius: radius.small, borderWidth: 1, borderColor: colors.hairline, alignItems: 'center', justifyContent: 'center' },
  typeChip: { flex: 1, paddingVertical: 8 },
  chipOn: { backgroundColor: colors.primary, borderColor: colors.primary },
  chipText: { fontSize: 13, fontWeight: '600', color: colors.ink },
  chipTextOn: { color: colors.white },
  option: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', minHeight: 40 },
  optionText: { fontSize: 16, color: colors.ink },
  paused: { textAlign: 'center', fontWeight: '700', color: colors.error },
  error: { color: colors.error, textAlign: 'center' },
  badge: { position: 'absolute', top: 12, alignSelf: 'center', backgroundColor: colors.white, borderRadius: 999, paddingHorizontal: 14, paddingVertical: 6, elevation: 3 },
  badgeText: { fontWeight: '700', color: colors.ink },
  reviewMap: { height: 220, borderRadius: radius.medium },
});
