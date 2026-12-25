/**
 * Atividade por GPS (corrida, caminhada, ciclismo), contando também com a tela bloqueada (iPhone: modo de
 * localização em segundo plano; Android: serviço em primeiro plano com notificação). Este arquivo precisa ser
 * importado na raiz do app, porque a tarefa em segundo plano é registrada aqui.
 */
import { File, Paths } from 'expo-file-system';
import * as Location from 'expo-location';
import * as Speech from 'expo-speech';
import * as TaskManager from 'expo-task-manager';
import { useSyncExternalStore } from 'react';
import { Platform } from 'react-native';

import { locale, tr } from '@/i18n';
import { acceptFix } from '@/util/gps';
import { bmr, mets, splitCue, splitsFrom, type ActivityType } from '@/util/run';

const TASK = 'fitcrat-run';
/** Parado por mais que isso, com a pausa automática ligada, o relógio para. */
const AUTO_PAUSE_AFTER_MS = 8000;

export type RoutePoint = {
  lat: number; lng: number; timestamp: number; speed?: number; altitude?: number; elapsedMs: number;
  /** Distância acumulada (m) até este ponto. */
  d: number;
};

export type RunOptions = { type: ActivityType; autoPause: boolean; voice: boolean; splitM: number; bmr: number };

export type Run = RunOptions & {
  id: string;
  phase: 'idle' | 'running' | 'paused' | 'review';
  startedAt: number;
  /** Tempo já contado antes do trecho atual. */
  accumulatedMs: number;
  /** Início do trecho atual (só quando correndo). */
  resumedAt: number;
  lastMoveAt: number;
  distanceM: number;
  elevationM: number;
  altitudeRef: number | null;
  calories: number;
  /** m/s, suavizada. */
  speed: number;
  maxSpeed: number;
  route: RoutePoint[];
  /** Depois de uma pausa, o primeiro ponto não soma distância. */
  gap: boolean;
  /** false: sem segundo plano (ex.: Expo Go); a tela precisa ficar ligada. */
  background: boolean;
};

const EMPTY: Run = {
  id: '', phase: 'idle', type: 'running', autoPause: false, voice: true, splitM: 1000, bmr: bmr(70, 175, 30, true),
  startedAt: 0, accumulatedMs: 0, resumedAt: 0, lastMoveAt: 0, distanceM: 0, elevationM: 0, altitudeRef: null,
  calories: 0, speed: 0, maxSpeed: 0, route: [], gap: false, background: true,
};

const file = () => new File(Paths.document, 'run.json');
let run: Run = load();
const listeners = new Set<() => void>();
let watcher: Location.LocationSubscription | null = null;

function load(): Run {
  try {
    const f = file();
    return f.exists ? { ...EMPTY, ...(JSON.parse(f.textSync()) as Run) } : EMPTY;
  } catch { return EMPTY; }
}

function set(next: Run) {
  run = next;
  try { file().write(JSON.stringify(next)); } catch { /* segue só na memória */ }
  listeners.forEach((l) => l());
}

export function useRun(): Run {
  return useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, () => run, () => run);
}

/** Pausado automaticamente: já houve movimento e está parado há um tempo. */
export const autoPaused = (r: Run, now = Date.now()) =>
  r.phase === 'running' && r.autoPause && r.route.length > 0 && now - r.lastMoveAt > AUTO_PAUSE_AFTER_MS;

export const elapsedMs = (r: Run, now = Date.now()) =>
  r.accumulatedMs + (r.phase === 'running' ? Math.max(0, (autoPaused(r, now) ? r.lastMoveAt : now) - r.resumedAt) : 0);

function say(text: string) {
  if (run.voice) Speech.speak(text, { language: locale() });
}

function addLocations(locations: Location.LocationObject[]) {
  if (run.phase !== 'running' || locations.length === 0) return;
  let { distanceM, elevationM, altitudeRef, calories, speed, maxSpeed, resumedAt, lastMoveAt, gap } = run;
  const route = [...run.route];
  for (const { coords, timestamp } of locations) {
    const last = route[route.length - 1];
    if (timestamp < run.resumedAt - 2000) continue;
    const chipSpeed = coords.speed != null && coords.speed >= 0 ? coords.speed : undefined;
    const fix = { lat: coords.latitude, lng: coords.longitude, timestamp: Math.round(timestamp), accuracy: coords.accuracy ?? 0, speed: chipSpeed };
    const ok = acceptFix(last, fix, run.type === 'cycling', gap);
    if (!ok) continue;
    const { step } = ok;
    let { dt } = ok;
    if (dt > 0) {
      // voltou a andar depois de ficar parado: o tempo parado não conta
      if (run.autoPause && timestamp - lastMoveAt > AUTO_PAUSE_AFTER_MS && step / dt < 0.8) {
        resumedAt += timestamp - lastMoveAt - 1000;
        dt = 1;
      }
      // a velocidade do chip é mais estável que a calculada entre dois pontos
      const v = chipSpeed ?? step / dt;
      distanceM += step;
      speed = speed === 0 ? v : 0.3 * v + 0.7 * speed;
      // o GPS costuma pular na largada
      if (distanceM > 100 && speed > maxSpeed) maxSpeed = speed;
      calories += (run.bmr / 24) * mets(speed * 3.6, run.type) * (dt / 3600);
    }
    // altimetria com folga de 3 m para ignorar o ruído do GPS
    const altitude = coords.altitude ?? undefined;
    if (altitude != null) {
      if (altitudeRef == null) altitudeRef = altitude;
      else if (Math.abs(altitude - altitudeRef) >= 3) {
        if (altitude > altitudeRef) elevationM += altitude - altitudeRef;
        altitudeRef = altitude;
      }
    }
    gap = false;
    lastMoveAt = Math.round(timestamp);
    route.push({
      lat: coords.latitude, lng: coords.longitude, timestamp: Math.round(timestamp), altitude, d: distanceM,
      speed: chipSpeed,
      elapsedMs: Math.max(0, Math.round(run.accumulatedMs + timestamp - resumedAt)),
    });
  }
  // nada entrou no percurso: não precisa regravar o arquivo
  if (route.length === run.route.length) return;
  const before = Math.floor(run.distanceM / run.splitM);
  set({ ...run, distanceM, elevationM, altitudeRef, calories, speed, maxSpeed, resumedAt, lastMoveAt, gap, route });
  const count = Math.floor(distanceM / run.splitM);
  if (count > before && run.voice) {
    const splits = splitsFrom(route, run.splitM);
    const last = splits[splits.length - 1];
    if (last) say(splitCue(splits.length, run.splitM, last, Math.round(elapsedMs(run) / 1000), distanceM));
  }
}

TaskManager.defineTask<{ locations: Location.LocationObject[] }>(TASK, async ({ data, error }) => {
  if (!error && data?.locations) addLocations(data.locations);
});

/** 'imprecise': liberou só a localização aproximada, que não serve para medir o percurso. */
export async function requestPermission(): Promise<'ok' | 'denied' | 'imprecise'> {
  const permission = await Location.requestForegroundPermissionsAsync();
  if (permission.status !== 'granted') return 'denied';
  if (permission.android?.accuracy === 'coarse' || permission.ios?.accuracy === 'reduced') return 'imprecise';
  // Android: pede para ligar a "precisão de local" (Wi-Fi, antenas e sensores junto com o GPS)
  if (Platform.OS === 'android') await Location.enableNetworkProviderAsync().catch(() => {});
  return 'ok';
}

/** Máxima precisão nativa, uma leitura por segundo; a filtragem fica em util/gps. */
export const GPS_OPTIONS: Location.LocationOptions = { accuracy: Location.Accuracy.BestForNavigation, timeInterval: 1000, distanceInterval: 0 };

/** Liga o GPS. Devolve false quando só funciona com o app aberto. */
async function startGps(): Promise<boolean> {
  const options = GPS_OPTIONS;
  try {
    await Location.startLocationUpdatesAsync(TASK, {
      ...options,
      activityType: Location.ActivityType.Fitness,
      pausesUpdatesAutomatically: false,
      showsBackgroundLocationIndicator: true,
      foregroundService: {
        notificationTitle: tr('Atividade em andamento'),
        notificationBody: tr('O FitCrat está registrando seu percurso.'),
      },
    });
    return true;
  } catch {
    watcher = await Location.watchPositionAsync(options, (l) => addLocations([l]));
    return false;
  }
}

async function stopGps() {
  watcher?.remove();
  watcher = null;
  try { if (await Location.hasStartedLocationUpdatesAsync(TASK)) await Location.stopLocationUpdatesAsync(TASK); }
  catch { /* já estava desligado */ }
}

const uuid = () => 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
  const r = (Math.random() * 16) | 0;
  return (c === 'x' ? r : (r & 3) | 8).toString(16);
});

export async function startRun(options: RunOptions) {
  const now = Date.now();
  set({ ...EMPTY, ...options, id: uuid(), phase: 'running', startedAt: now, resumedAt: now, lastMoveAt: now });
  try { set({ ...run, background: await startGps() }); }
  catch (e) { set(EMPTY); throw e; }
  say(tr('Atividade iniciada.'));
}

export async function pauseRun() {
  set({ ...run, phase: 'paused', accumulatedMs: elapsedMs(run), speed: 0 });
  say(tr('Atividade pausada.'));
  await stopGps();
}

export async function resumeRun() {
  const now = Date.now();
  set({ ...run, phase: 'running', resumedAt: now, lastMoveAt: now, gap: true });
  say(tr('Atividade retomada.'));
  set({ ...run, background: await startGps() });
}

export async function finishRun() {
  set({ ...run, phase: 'review', accumulatedMs: elapsedMs(run), speed: 0 });
  await stopGps();
}

export async function discardRun() {
  set(EMPTY);
  await stopGps();
}

/** O app foi fechado no meio da atividade: fica pausada, com o que já tinha sido gravado. */
export async function recoverRun() {
  if (run.phase !== 'running' || watcher) return;
  let alive = false;
  try { alive = await Location.hasStartedLocationUpdatesAsync(TASK); } catch { /* sem segundo plano */ }
  if (alive) return;
  const last = run.route[run.route.length - 1];
  set({ ...run, phase: 'paused', accumulatedMs: last?.elapsedMs ?? run.accumulatedMs, speed: 0 });
}
