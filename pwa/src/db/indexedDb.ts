/**
 * Almacenamiento local permanente offline-first con IndexedDB para BELFOSA NAILS PWA
 * (Android Chrome + iPhone Safari). Mantiene paridad exacta con Room en Android y con
 * el formato JSON portable de BackupManager.kt.
 */

export const DB_NAME = "belfosa_nails_pwa";
export const DB_VERSION = 1;
export const BACKUP_FORMAT = "belfosa-nails-backup";
export const BACKUP_VERSION = 1;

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
  baseVisitsCount: number;
  baseTotalSpent: number;
  isDemo?: boolean;
  updatedAt: number;
}

export interface ServiceRecord {
  id: number;
  name: string;
  durationMinutes: number;
  price: number;
  isActive: boolean;
  imageKey: string;
  isDemo?: boolean;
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
  isDemo?: boolean;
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
  isDemo?: boolean;
  updatedAt: number;
}

export interface SalonSettingsRecord {
  id: 1;
  businessName: string;
  currencyLabel: string;
  pinCode: string;
  openHour: number;
  openMinute: number;
  closeHour: number;
  closeMinute: number;
  lunchStartHour: number;
  lunchStartMinute: number;
  lunchEndHour: number;
  lunchEndMinute: number;
  bufferMinutes: number;
  workingDaysCsv: string;
  notificationsEnabled: boolean;
  lastBackupLabel: string;
}

export interface SyncQueueItem {
  id?: number;
  entity: "clients" | "services" | "appointments" | "timeBlocks" | "settings";
  action: "UPSERT" | "DELETE";
  payload: unknown;
  createdAt: number;
}

export interface PersistentStorageStatus {
  supported: boolean;
  persisted: boolean;
  usageBytes?: number;
  quotaBytes?: number;
}

export interface BelfosaBackupPayload {
  format: string;
  version: number;
  exportedAtMillis: number;
  clients: ClientRecord[];
  services: ServiceRecord[];
  appointments: AppointmentRecord[];
  timeBlocks: TimeBlockRecord[];
  settings: SalonSettingsRecord | null;
}

/**
 * Solicita almacenamiento persistente al navegador (Android Chrome y Safari iOS)
 * para evitar que el sistema operativo borre IndexedDB tras días sin uso.
 */
export async function requestPersistentStorage(): Promise<PersistentStorageStatus> {
  if (!navigator.storage || !navigator.storage.persist) {
    return { supported: false, persisted: false };
  }
  const already = await navigator.storage.persisted().catch(() => false);
  const persisted = already || (await navigator.storage.persist().catch(() => false));
  const estimate = await navigator.storage.estimate?.().catch(() => undefined);
  return {
    supported: true,
    persisted,
    usageBytes: estimate?.usage,
    quotaBytes: estimate?.quota
  };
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

async function readAll<T>(db: IDBDatabase, storeName: string): Promise<T[]> {
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, "readonly");
    const req = tx.objectStore(storeName).getAll();
    req.onsuccess = () => resolve(req.result as T[]);
    req.onerror = () => reject(req.error);
  });
}

export async function upsertRecord<T extends { id?: number }>(
  entity: SyncQueueItem["entity"],
  record: T
): Promise<number> {
  const db = await openBelfosaDb();
  const id = await new Promise<number>((resolve, reject) => {
    const tx = db.transaction(entity, "readwrite");
    const req = tx.objectStore(entity).put(record);
    req.onsuccess = () => resolve(Number(req.result));
    tx.onerror = () => reject(tx.error);
  });
  await enqueueSyncItem({ entity, action: "UPSERT", payload: { ...record, id } });
  return id;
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
  return readAll<SyncQueueItem>(db, "syncQueue");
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

/**
 * Exporta toda la base local a un JSON portable compatible 1:1 con Android BackupManager.kt.
 */
export async function exportBackupJson(): Promise<string> {
  const db = await openBelfosaDb();
  const [clients, services, appointments, timeBlocks, settingsList] = await Promise.all([
    readAll<ClientRecord>(db, "clients"),
    readAll<ServiceRecord>(db, "services"),
    readAll<AppointmentRecord>(db, "appointments"),
    readAll<TimeBlockRecord>(db, "timeBlocks"),
    readAll<SalonSettingsRecord>(db, "settings")
  ]);
  const payload: BelfosaBackupPayload = {
    format: BACKUP_FORMAT,
    version: BACKUP_VERSION,
    exportedAtMillis: Date.now(),
    clients,
    services,
    appointments,
    timeBlocks,
    settings: settingsList[0] ?? null
  };
  return JSON.stringify(payload, null, 2);
}

/**
 * Restaura una copia JSON en IndexedDB de forma atómica.
 */
export async function importBackupJson(rawJson: string): Promise<number> {
  const parsed = JSON.parse(rawJson) as Partial<BelfosaBackupPayload>;
  const db = await openBelfosaDb();

  const clients = Array.isArray(parsed.clients) ? parsed.clients : [];
  const services = Array.isArray(parsed.services) ? parsed.services : [];
  const appointments = Array.isArray(parsed.appointments) ? parsed.appointments : [];
  const timeBlocks = Array.isArray(parsed.timeBlocks) ? parsed.timeBlocks : [];
  const settings = parsed.settings ?? null;

  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(["clients", "services", "appointments", "timeBlocks", "settings"], "readwrite");
    const cStore = tx.objectStore("clients");
    const sStore = tx.objectStore("services");
    const aStore = tx.objectStore("appointments");
    const tStore = tx.objectStore("timeBlocks");
    const cfgStore = tx.objectStore("settings");

    clients.forEach((c) => cStore.put(c));
    services.forEach((s) => sStore.put(s));
    appointments.forEach((a) => aStore.put(a));
    tStore.clear();
    timeBlocks.forEach((t) => tStore.put(t));
    if (settings) cfgStore.put({ ...settings, id: 1 });

    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });

  return clients.length + services.length + appointments.length + timeBlocks.length + (settings ? 1 : 0);
}
