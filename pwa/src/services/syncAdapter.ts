import {
  clearSyncedItems,
  getPendingSyncItems,
  type SyncQueueItem
} from "../db/indexedDb";

export interface BackendSyncAdapter {
  pushBatch(items: SyncQueueItem[]): Promise<{ syncedIds: number[] }>;
}

/**
 * Conector preparado para sincronizar la cola local de IndexedDB con un backend real
 * (REST API, Supabase o Firebase) cuando el dispositivo recupera conexión a Internet.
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

export function registerAutoSyncListener(adapter: BackendSyncAdapter): () => void {
  const handleOnline = () => {
    void flushSyncQueue(adapter);
  };

  window.addEventListener("online", handleOnline);
  navigator.serviceWorker?.addEventListener("message", (event) => {
    if (event.data?.type === "FLUSH_SYNC_QUEUE") {
      void flushSyncQueue(adapter);
    }
  });

  return () => {
    window.removeEventListener("online", handleOnline);
  };
}
