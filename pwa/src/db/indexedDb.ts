/**
 * Almacenamiento local offline-first con IndexedDB para la versión React/PWA
 * de BELFOSA NAILS. Mantiene paridad exacta con el esquema Room de Android.
 */

export const DB_NAME = "belfosa_nails_pwa";
export const DB_VERSION = 1;

export type AppointmentStatus = "CONFIRMADA" | "PENDIENTE" | "COMPLETADA" | "CANCELADA";
export type PaymentStatus = "PENDIENTE" | "PAGADO";
export type PaymentMethod = "EFECTIVO" | "TRANSFERENCIA" | "TARJETA";

export interface ClientRecord {
  id: number;
  name: string;
  phone: string;
  notes: string;
  memberSince: string;
  avatarUrl: string;
  updatedAt: number;
}

export interface ServiceRecord {
  id: number;
  name: string;
  durationMinutes: number;
  price: number;
  isActive: boolean;
  imageKey: string;
  updatedAt: number;
}

export interface AppointmentRecord {
  id: number;
  clientId: number;
  serviceId: number;
  dateIso: string;
  startHour: number;
  startMinute: number;
  durationMinutes: number;
  price: number;
  status: AppointmentStatus;
  paymentStatus: PaymentStatus;
  paymentMethod: PaymentMethod;
  notes: string;
  updatedAt: number;
}

export interface TimeBlockRecord {
  id: number;
  dateIso: string;
  startHour: number;
  startMinute: number;
  endHour: number;
  endMinute: number;
  reason: string;
  isFullDay: boolean;
  updatedAt: number;
}

export interface SyncQueueItem {
  id?: number;
  entity: "clients" | "services" | "appointments" | "timeBlocks" | "settings";
  action: "UPSERT" | "DELETE";
  payload: unknown;
  createdAt: number;
}

export function openBelfosaDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, DB_VERSION);

    request.onupgradeneeded = () => {
      const db = request.result;
      if (!db.objectStoreNames.contains("clients")) {
        db.createObjectStore("clients", { keyPath: "id", autoIncrement: true });
      }
      if (!db.objectStoreNames.contains("services")) {
        db.createObjectStore("services", { keyPath: "id", autoIncrement: true });
      }
      if (!db.objectStoreNames.contains("appointments")) {
        const store = db.createObjectStore("appointments", { keyPath: "id", autoIncrement: true });
        store.createIndex("by_date", "dateIso", { unique: false });
        store.createIndex("by_client", "clientId", { unique: false });
      }
      if (!db.objectStoreNames.contains("timeBlocks")) {
        const store = db.createObjectStore("timeBlocks", { keyPath: "id", autoIncrement: true });
        store.createIndex("by_date", "dateIso", { unique: false });
      }
      if (!db.objectStoreNames.contains("settings")) {
        db.createObjectStore("settings", { keyPath: "id" });
      }
      if (!db.objectStoreNames.contains("syncQueue")) {
        db.createObjectStore("syncQueue", { keyPath: "id", autoIncrement: true });
      }
    };

    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

export async function enqueueSyncItem(item: Omit<SyncQueueItem, "id" | "createdAt">): Promise<void> {
  const db = await openBelfosaDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction("syncQueue", "readwrite");
    tx.objectStore("syncQueue").add({ ...item, createdAt: Date.now() });
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function getPendingSyncItems(): Promise<SyncQueueItem[]> {
  const db = await openBelfosaDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction("syncQueue", "readonly");
    const req = tx.objectStore("syncQueue").getAll();
    req.onsuccess = () => resolve(req.result as SyncQueueItem[]);
    req.onerror = () => reject(req.error);
  });
}

export async function clearSyncedItems(ids: number[]): Promise<void> {
  const db = await openBelfosaDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction("syncQueue", "readwrite");
    const store = tx.objectStore("syncQueue");
    ids.forEach((id) => store.delete(id));
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}
