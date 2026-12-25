/** Fila offline: atividades salvas sem internet e enviadas depois. Em arquivo, porque a rota é grande demais para o cofre. */
import { File, Paths } from 'expo-file-system';

import { createActivity } from './activities';
import { ApiError } from './client';

type Queued = { userId: string; payload: Record<string, unknown> };

const file = () => new File(Paths.document, 'offline-activities.json');

function read(): Queued[] {
  try { const f = file(); return f.exists ? (JSON.parse(f.textSync()) as Queued[]) : []; }
  catch { return []; }
}

export function enqueueActivity(userId: string, payload: Record<string, unknown>) {
  file().write(JSON.stringify([...read(), { userId, payload }]));
}

let syncing: Promise<void> | null = null;

/** Envia o que ficou guardado desta pessoa. O client_id impede que um reenvio duplique a atividade. */
export function syncQueue(userId: string) {
  syncing ??= (async () => {
    for (const item of read().filter((q) => q.userId === userId)) {
      try { await createActivity(item.payload); }
      catch (e) {
        // sem internet, servidor fora ou sessão vencida: tenta de novo depois
        if (!(e instanceof ApiError) || e.status === 0 || e.status === 401 || e.status === 429 || e.status >= 500) continue;
      }
      file().write(JSON.stringify(read().filter((q) => q.payload.client_id !== item.payload.client_id)));
    }
  })().finally(() => { syncing = null; });
  return syncing;
}
