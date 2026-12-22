/* Service Worker — BELFOSA NAILS PWA (Android Chrome + iOS Safari)
 * Estrategia:
 * - App Shell precaché en instalación (incluye apple-touch-icon-180.png)
 * - Stale-while-revalidate para recursos estáticos e imágenes
 * - Network-first con respaldo offline para navegación
 * - Preparado para Background Sync (Android/Chrome) y Push Notifications
 * - Nota iOS Safari: Safari no soporta Background Sync API; la sincronización
 *   se dispara desde la app al recibir el evento "online" o al reabrirla.
 */

const CACHE_VERSION = "belfosa-nails-v1.1-ios";
const APP_SHELL_ASSETS = [
  "./",
  "./index.html",
  "./manifest.webmanifest",
  "./icons/icon-192.png",
  "./icons/icon-512.png",
  "./icons/apple-touch-icon-180.png"
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_VERSION).then((cache) => cache.addAll(APP_SHELL_ASSETS))
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((key) => key !== CACHE_VERSION)
          .map((key) => caches.delete(key))
      )
    )
  );
  self.clients.claim();
});

self.addEventListener("fetch", (event) => {
  if (event.request.method !== "GET") return;

  const url = new URL(event.request.url);
  if (url.origin !== self.location.origin) return;

  if (event.request.mode === "navigate") {
    event.respondWith(
      fetch(event.request)
        .then((response) => {
          const clone = response.clone();
          caches.open(CACHE_VERSION).then((cache) => cache.put(event.request, clone));
          return response;
        })
        .catch(() => caches.match("./index.html"))
    );
    return;
  }

  event.respondWith(
    caches.match(event.request).then((cached) => {
      const networkFetch = fetch(event.request)
        .then((response) => {
          if (response.ok) {
            const clone = response.clone();
            caches.open(CACHE_VERSION).then((cache) => cache.put(event.request, clone));
          }
          return response;
        })
        .catch(() => cached);

      return cached || networkFetch;
    })
  );
});

// Sincronización en segundo plano cuando vuelve la conexión (Chrome/Android)
// En Safari iOS usar el evento window "online" y "visibilitychange" en src/services/syncAdapter.ts
self.addEventListener("sync", (event) => {
  if (event.tag === "belfosa-sync-queue") {
    event.waitUntil(
      self.clients.matchAll({ type: "window" }).then((clients) => {
        clients.forEach((client) =>
          client.postMessage({ type: "FLUSH_SYNC_QUEUE" })
        );
      })
    );
  }
});

// Notificaciones Push (recordatorios de citas)
// En iOS requiere iOS 16.4+ y que la PWA esté añadida a la pantalla de inicio.
self.addEventListener("push", (event) => {
  const payload = event.data ? event.data.json() : {};
  const title = payload.title || "BELFOSA NAILS";
  const options = {
    body: payload.body || "Tienes un recordatorio de cita en tu agenda.",
    icon: "./icons/icon-192.png",
    badge: "./icons/icon-192.png",
    tag: payload.tag || "belfosa-reminder",
    data: { url: payload.url || "./agenda" }
  };
  event.waitUntil(self.registration.showNotification(title, options));
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const targetUrl = event.notification.data?.url || "./agenda";
  event.waitUntil(
    self.clients.matchAll({ type: "window", includeUncontrolled: true }).then((clients) => {
      const existing = clients.find((c) => c.url.includes(self.location.origin));
      if (existing) {
        existing.focus();
        return existing.navigate(targetUrl);
      }
      return self.clients.openWindow(targetUrl);
    })
  );
});
