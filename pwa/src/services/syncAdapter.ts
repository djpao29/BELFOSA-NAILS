import {
  clearSyncedItems,
  getPendingSyncItems,
  type SyncQueueItem
} from "../db/indexedDb";

export interface BackendSyncAdapter {
  pushBatch(items: SyncQueueItem[]): Promise<{ syncedIds: number[] }>;
}

/**
 * Sincroniza la cola local de IndexedDB con Firestore u otro backend real
 * cuando el dispositivo recupera conexión o el usuario vuelve a abrir la app.
 */
export async function flushSyncQueue(adapter: BackendSyncAdapter): Promise<number> {
  if (!navigator.onLine) return 0;
  const pending = await getPendingSyncItems();
  if (pending.length === 0) return 0;

  const { syncedIds } = await adapter.pushBatch(pending);
  if (syncedIds.length > 0) {
    await clearSyncedItems(syncedIds);
  }
  return syncedIds.length;
}

/**
 * Registra listeners compatibles con Android Chrome y Safari iOS.
 * Safari en iPhone no soporta Background Sync API, por lo que usamos
 * online + visibilitychange + pagehide como respaldo automático.
 */
export function registerAutoSyncListener(adapter: BackendSyncAdapter): () => void {
  const handleTrigger = () => {
    void flushSyncQueue(adapter);
  };
  const handleVisibility = () => {
    if (document.visibilityState === "visible") {
      handleTrigger();
    }
  };
  const handleSwMessage = (event: MessageEvent) => {
    if (event.data?.type === "FLUSH_SYNC_QUEUE") {
      handleTrigger();
    }
  };

  window.addEventListener("online", handleTrigger);
  window.addEventListener("pagehide", handleTrigger);
  document.addEventListener("visibilitychange", handleVisibility);
  navigator.serviceWorker?.addEventListener("message", handleSwMessage);

  return () => {
    window.removeEventListener("online", handleTrigger);
    window.removeEventListener("pagehide", handleTrigger);
    document.removeEventListener("visibilitychange", handleVisibility);
    navigator.serviceWorker?.removeEventListener("message", handleSwMessage);
  };
}
