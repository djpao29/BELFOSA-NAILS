# BELFOSA NAILS — Arquitectura PWA (Android Chrome + iPhone Safari)

Esta carpeta contiene los artefactos base listos para desplegar **BELFOSA NAILS** como una **Progressive Web App (PWA)** instalable desde **Google Chrome en Android** y **Safari en iPhone/iPad**, adaptable a tablets y computadoras, manteniendo paridad de marca y esquema de datos con la aplicación Android nativa (Kotlin + Jetpack Compose) de este proyecto.

## Archivos incluidos

- `index.html` — Shell instalable con detección automática de plataforma (`beforeinstallprompt` en Android, guía guiada para Safari en iPhone, detección de modo `standalone`, `safe-area-inset-*`).
- `manifest.webmanifest` / `manifest.json` — Nombre, modo `standalone`, paleta (`#76565D` / `#FFFCFA`), rutas relativas compatibles con GitHub Pages, iconos `192/512/maskable` y accesos directos de Android.
- `icons/apple-touch-icon-180.png` — Icono opaco `180×180` PNG24 (fondo `#795058`) para la pantalla de inicio de iPhone/iPad.
- `splash/` — 5 pantallas de inicio (`apple-touch-startup-image`) sobre `#FFFCFA` para los tamaños portrait más comunes de iPhone (`1290×2796`, `1179×2556`, `1170×2532`, `1125×2436`, `750×1334`).
- `sw.js` — Service Worker con caché del App Shell (incluye el icono de iOS), navegación resiliente sin conexión, listener de `Background Sync` (`belfosa-sync-queue`) para Chrome/Android y soporte para `Push Notifications`.
- `src/db/indexedDb.ts` — Esquema tipado en **IndexedDB** (`clients`, `services`, `appointments`, `timeBlocks`, `settings`, `syncQueue`) espejo de la base de datos Room de Android, `requestPersistentStorage()` y respaldo/restauración JSON compatible con Android.
- `src/services/syncAdapter.ts` — Interfaz `BackendSyncAdapter` preparada para conectar un backend real con sincronización automática al recuperar conexión (`online`, `visibilitychange`, `pagehide`).
- `src/services/firestoreSyncAdapter.ts` — Configuración compartida con el proyecto Firebase (`gen-lang-client-0387472016`) y la base de datos Firestore aislada por usuario (`/users/{userId}/...`).
- `src/services/authAdapter.ts` — Contrato de autenticación multiplataforma (Google Sign-In + correo/contraseña y recuperación tras activarlo manualmente en Firebase Console).

## Despliegue

`node build.mjs` genera `dist/` (Node 20.11+, sin dependencias que instalar). `BASE_PATH` es la única diferencia entre plataformas.

| | Netlify | GitHub Pages | Cloudflare Pages |
| --- | --- | --- | --- |
| Configuración | `/netlify.toml` | `/.github/workflows/deploy-pwa.yml` | Panel de Cloudflare |
| Rama | `main` | `main` | `main` |
| Directorio raíz | `pwa` | `pwa` | `pwa` |
| Comando | `node build.mjs` | `node build.mjs` | `node build.mjs` |
| Salida | `dist` | `dist` | `dist` |
| `BASE_PATH` | sin definir (`/`) | `/BELFOSA-NAILS/` | sin definir (`/`) |
| Rutas internas | redirección en `netlify.toml` | `404.html` | automático (no añadir `404.html`) |

- **Netlify:** *Add new project → Import from GitHub* → elegir el repositorio. El resto se lee de `netlify.toml`.
- **GitHub Pages:** *Settings → Pages → Source → GitHub Actions* (una sola vez).
- **Cloudflare Pages:** *Workers & Pages → Create → Pages → Connect to Git*, con *Framework preset: None* y los valores de la tabla.

No hay variables de entorno secretas: la PWA todavía no se conecta a ningún backend. Al conectar Firebase Auth habrá que añadir los tres dominios en *Authentication → Settings → Authorized domains*.

## Autenticación y persistencia por cuenta

- **Google Sign-In** está provisionado y activo en la app Android, con sesión persistente y aislamiento por usuario tanto en **Firestore** (`/users/{userId}/...`) como en **Room SQLite** (un archivo de base local separado por cuenta).
- **Correo y contraseña (registro + recuperación):** este entorno no provisiona el proveedor *Email/Password* automáticamente. Para activarlo manualmente en tu proyecto **`gen-lang-client-0387472016`**, abre **Firebase Console → Authentication → Sign-in method → Email/Password → Habilitar**.
- **PWA en iPhone, Android y escritorio:** las reglas de seguridad de `firestore.rules` ya protegen los datos de cualquier usuario autenticado (Google o correo). En Safari iOS standalone usa `signInWithRedirect` para Google y `browserLocalPersistence` para mantener la sesión tras cerrar la app o reiniciar el dispositivo.

## Importante: instalación en iPhone (Safari)

- **No es posible instalar una PWA en iPhone desde un ZIP o APK descargado de GitHub Releases.** iOS solo instala PWAs abriendo una **URL pública con HTTPS** en **Safari**.
- Aloja esta carpeta con HTTPS (por ejemplo, gratis en **GitHub Pages**, **Netlify** o **Cloudflare Pages**). Todas las rutas usan `./` para funcionar sin cambios en subrutas como `https://djpao29.github.io/BELFOSA-NAILS/`.
- **Pasos para usuarias de iPhone:**
  1. Abre la URL HTTPS en **Safari**.
  2. Toca **Compartir** (cuadro con flecha `↑`).
  3. Selecciona **Añadir a pantalla de inicio** → **Añadir**.
  4. Abre **Belfosa Nails** desde el icono de la pantalla de inicio para usarla en modo independiente con su splash screen.

### Limitaciones conocidas de Safari en iOS

- No existe el evento `beforeinstallprompt` en iOS, por lo que `index.html` muestra automáticamente una guía visual para instalar desde **Compartir**.
- Las notificaciones **Push** en iOS requieren **iOS 16.4+** y solo funcionan después de añadir la PWA a la pantalla de inicio (y requieren conectar un backend Web Push real).
- **Background Sync API** no está disponible en Safari; la sincronización debe dispararse cuando el evento `online` se activa o al reabrir la aplicación.

## Identidad visual aprobada

| Token | Hex |
| --- | --- |
| Primary (Rosa malva) | `#76565D` |
| Fondo emblema / icono iOS | `#795058` |
| Rosa empolvado | `#E8BFC7` |
| Rosa claro | `#F8EDEF` |
| Nude | `#E8D8CC` |
| Blanco cálido | `#FFFCFA` |
| Dorado suave | `#C5A46D` |
| Tipografía display | `Alata` |
| Tipografía UI / cuerpo | `Instrument Sans` |

## Adaptación responsive

- **Teléfonos (`< 600px`)**: barra de navegación inferior fija (`Inicio`, `Agenda`, `Clientas`, `Servicios`, `Más`), formularios táctiles, controles `>= 48px` y soporte `env(safe-area-inset-*)` para notch, Dynamic Island e indicador de inicio en iPhone.
- **Tablets y computadoras (`>= 600px`)**: navegación lateral (`NavigationRail`) persistente, contenedores fluidos centrados (`max-width: 760px`) y cuadrículas de métricas adaptables sin desplazamiento horizontal.
