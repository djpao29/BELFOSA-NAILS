/* Service Worker — BELFOSA NAILS PWA (Android Chrome + iOS Safari)
 * Estrategia:
 * - App Shell precaché en instalación (incluye apple-touch-icon-180.png)
 * - Stale-while-revalidate para recursos estáticos e imágenes
 * - Network-first con respaldo offline para navegación
 * - Preparado para Background Sync (Android/Chrome) y Push Notifications
 * - Nota iOS Safari: Safari no soporta Background Sync API; la sincronización
 *   se dispara desde la app al recibir el evento "online" o al reabrirla.
 */

const CACHE_PREFIX = "belfosa-nails-";
// build.mjs sustituye el valor siguiente por el hash del contenido publicado.
const CACHE_VERSION = CACHE_PREFIX + "dev";
const APP_SHELL_ASSETS = [
  // Solo "./": Cloudflare redirige /index.html y una respuesta redirigida no sirve para navegar sin conexión.
  "./",
  "./manifest.webmanifest",
  "./icons/icon-192.png",
  "./icons/icon-512.png",
  "./icons/apple-touch-icon-180.png"
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_VERSION).then((cache) =>
      // "reload" evita guardar una copia antigua de la caché HTTP tras un despliegue.
      cache.addAll(APP_SHELL_ASSETS.map((url) => new Request(url, { cache: "reload" })))
    )
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          // El origen github.io se comparte con otros proyectos: borrar solo cachés propias.
          .filter((key) => key.startsWith(CACHE_PREFIX) && key !== CACHE_VERSION)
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
      fetch(event.request).catch(() => caches.match("./"))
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
      const existing = clients.find((c) => c.url.startsWith(self.registration.scope));
      if (existing) {
        existing.focus();
        return existing.navigate(targetUrl);
      }
      return self.clients.openWindow(targetUrl);
    })
  );
});
