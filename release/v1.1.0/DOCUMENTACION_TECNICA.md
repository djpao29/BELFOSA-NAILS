# Documentación Técnica — BELFOSA NAILS v1.1.0

## 1. Arquitectura General

La versión **v1.1.0** (`versionCode = 2`) entrega una aplicación **Android nativa completamente funcional** (Kotlin + Jetpack Compose + Material 3 + Room + Firebase Auth + Cloud Firestore) y un **paquete base PWA** (`pwa/`) optimizado para **Android (Chrome)** e **iPhone (Safari)** con contratos compatibles de autenticación, almacenamiento persistente y copias de seguridad JSON.

- **UI Android:** Jetpack Compose, Material 3, Navigation Compose, fuentes locales integradas (`Alata` y `Instrument Sans`), `Coil` para avatares con respaldo de iniciales.
- **Estado y lógica:** `BelfosaViewModel` con `StateFlow<SalonUiState>` reactivo, filtrado por `uid` autenticado (`key(user.uid)`).
- **Autenticación Android:** Google Sign-In real mediante **Jetpack Credential Manager** (`GetSignInWithGoogleOption` + intento silencioso `GetGoogleIdOption`), integrado con **Firebase Authentication**.
- **Persistencia local Android (por cuenta):** Bases SQLite independientes con Room (`belfosa_nails_<uid>.db`) que incluyen `ClientEntity`, `ServiceEntity`, `AppointmentEntity`, `TimeBlockEntity` y `SalonSettingsEntity`. No utiliza migraciones destructivas para proteger los datos locales.
- **Sincronización en la nube:** Cloud Firestore en tiempo real (`FirestoreSyncRepository`) sobre la base de datos dedicada `ai-studio-android-b806bb62-e11a-4bd3-8843-e0167ed3bdf2` del proyecto `gen-lang-client-0387472016`.
- **Respaldo portátil:** `BackupManager.kt` exporta e importa archivos JSON estructurados mediante Android SAF (sin permisos de almacenamiento amplios).

## 2. Identidad de Firma y Configuración OAuth

| Parámetro | Valor |
| --- | --- |
| `applicationId` | `com.aistudio.belfosanails.kxvqmr` |
| `versionCode` / `versionName` | `2` / `1.1.0` |
| Proyecto Firebase | `gen-lang-client-0387472016` |
| Base de datos Firestore | `ai-studio-android-b806bb62-e11a-4bd3-8843-e0167ed3bdf2` |
| SHA-1 certificado debug | `7F:47:B4:53:25:A1:C8:30:94:8D:BA:CC:A4:50:94:E7:42:D7:80:D3` |
| SHA-256 certificado debug | `3A:47:4F:BA:8D:E4:B5:63:03:9F:BC:1E:B7:CC:2D:9E:D2:DF:7E:8B:AD:16:93:EC:A9:B8:09:27:D4:D2:AC:3A` |
| `default_web_client_id` | Inyectado automáticamente desde `app/google-services.json` |

> **Nota sobre Google Sign-In:** El `certificate_hash` registrado en `app/google-services.json` coincide con el SHA-1 del certificado `debug.keystore` verificado mediante `apksigner`. Para un APK de producción firmado con otro keystore, registra el nuevo SHA-1/SHA-256 en Firebase Console y descarga un `google-services.json` actualizado.

> **Nota sobre Email y Contraseña:** El flujo de Email/Contraseña no está compilado en este APK porque el entorno actual aprovisiona únicamente Google Sign-In. Para habilitarlo, actívalo manualmente en Firebase Console (`gen-lang-client-0387472016` → Authentication → Sign-in method → Email/Password).

## 3. Modelo de Datos y Reglas de Seguridad (Firestore)

Cada usuario tiene su propio espacio aislado bajo su identificador de autenticación (`request.auth.uid`):

- `users/{uid}/clients/{clientId}`
- `users/{uid}/services/{serviceId}`
- `users/{uid}/appointments/{appointmentId}`
- `users/{uid}/timeBlocks/{blockId}`
- `users/{uid}/settings/{settingsId}`

Las reglas en `firestore.rules` aplican validación de propiedad estricta (`isOwner(uid)`), validación de campos/tipos y denegación por defecto para cualquier otra ruta. Fueron validadas localmente contra el emulador de Firestore (4/4 pruebas aprobadas) y desplegadas en el proyecto.

## 4. Ciclo de Sesión y Protección de Datos

1. `MainActivity` observa el estado de autenticación (`authStateFlow()`). Si no hay sesión activa, muestra `AuthScreen`.
2. Al iniciar sesión con Google, el `BelfosaViewModel` se instancia con `key = user.uid`, abriendo exclusivamente la base local `belfosa_nails_<uid>.db`.
3. `bootstrapCloudSync` hidrata cambios desde Firestore y mantiene *snapshot listeners* en tiempo real mientras la app está activa.
4. Al cerrar sesión, `flushBeforeSignOut()` guarda y sincroniza los cambios pendientes antes de ejecutar `signOutGoogle()` dentro de `NonCancellable`.
5. Los archivos JSON exportados desde Android y desde la PWA (`indexedDb.ts`) son compatibles entre sí para recuperación manual.

## 5. Identidad Visual

| Token | Hex | Uso |
| --- | --- | --- |
| Primary | `#76565D` | Botones principales, barra de tema PWA, iconos activos |
| Fondo Emblema / Icono iOS | `#795058` | Fondo opaco del icono `apple-touch-icon-180.png` y launcher Android |
| Rosa Empolvado | `#E8BFC7` | Contenedores destacados y pills de navegación |
| Rosa Claro | `#F8EDEF` | Tarjetas secundarias e inputs |
| Nude | `#E8D8CC` | Acentos cálidos y superficies elevadas |
| Blanco Cálido | `#FFFCFA` | Fondo principal y Splash Screens |
| Dorado Suave | `#C5A46D` | Detalles premium e indicadores de ingresos |
| Disponible | `#3B7A5E` / `#EBF5F0` | Horarios libres y citas confirmadas |
| Ocupado | `#A84250` / `#FCEBEE` | Horarios ocupados y cancelaciones |
| Pendiente | `#8F7340` / `#FDF5E4` | Citas pendientes de confirmación/cobro |

## 6. Diseño Responsive

- **Compacto (`< 600.dp` / Teléfonos Android e iPhone):** Barra de navegación inferior fija (`Inicio`, `Agenda`, `Clientas`, `Servicios`, `Más`), formularios táctiles, objetivos mínimos de `48.dp` y respeto de `env(safe-area-inset-*)` en iOS con `viewport-fit=cover`.
- **Medio/Expandido (`>= 600.dp` / Tablets y computadoras):** `BelfosaNavigationRail` lateral persistente y contenedores fluidos centrados (`maxWidth = 760.dp`).

## 7. Paquete PWA (`pwa/`) — Android e iPhone

> **Alcance actual:** El directorio `pwa/` provee el **App Shell instalable**, metadatos iOS/Android, Service Worker, almacenamiento persistente IndexedDB (`navigator.storage.persist()`), exportación/importación JSON y los adaptadores TypeScript de autenticación y sincronización (`authAdapter.ts`, `firestoreSyncAdapter.ts`). No constituye todavía un clon web completo de las 11+ pantallas interactivas de la aplicación Android.

- `index.html` — Detección de plataforma y modo `standalone`, `beforeinstallprompt` para Android, guía paso a paso para Safari en iPhone/iPad, metadatos `apple-mobile-web-app-*` y 5 etiquetas `apple-touch-startup-image`.
- `manifest.webmanifest` / `manifest.json` — Rutas relativas (`./`) compatibles con **GitHub Pages**, `display: standalone`, `theme_color: #76565D`, `background_color: #FFFCFA`, iconos `192px`, `512px` y `512px maskable`.
- `icons/apple-touch-icon-180.png` — PNG24 opaco (sin canal alfa) de `180×180`.
- `splash/` — 5 pantallas de inicio portrait sobre `#FFFCFA` (`1290×2796`, `1179×2556`, `1170×2532`, `1125×2436`, `750×1334`).
- `sw.js` (`belfosa-nails-v1.1-ios`) — Precaché del App Shell, *stale-while-revalidate* para estáticos, *network-first* para navegación y listeners `sync` / `push`.
- `src/db/indexedDb.ts` — Almacenes `clients`, `services`, `appointments`, `timeBlocks`, `settings` y `syncQueue`, solicitud de almacenamiento persistente y funciones `exportBackupJson()` / `importBackupJson()`.
- `src/services/authAdapter.ts` y `src/services/firestoreSyncAdapter.ts` — Contratos listos para conectar el SDK Web de Firebase en el despliegue web.

### Consideraciones específicas de iOS / Safari

- **Distribución:** iOS **no** permite instalar PWAs desde un ZIP o APK; se requiere servir `pwa/` por **HTTPS** (GitHub Pages, Netlify o Cloudflare Pages).
- **Instalación:** Desde Safari: **Compartir → Añadir a pantalla de inicio**.
- **Web Push:** Disponible desde **iOS 16.4+** cuando la PWA está instalada en pantalla de inicio.

## 8. Seguridad y Auditoría

- Auditoría de código en `app/src/main/`: 0 llamadas a `signInAnonymously`, `signInWithEmailAndPassword`, `createUserWithEmailAndPassword`, IDs OAuth hardcodeados ni instancias por defecto de Firestore sin `databaseId`.
- Los archivos ZIP de código fuente excluyen keystores (`*.keystore`, `*.jks`), `.env`, `local.properties`, logs de depuración y salidas de compilación.
