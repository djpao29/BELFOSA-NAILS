# Documentación Técnica — BELFOSA NAILS v1.0.0

## 1. Arquitectura General

El repositorio entrega una aplicación **Android nativa completamente funcional** (Kotlin + Jetpack Compose + Material 3 + Room) y un **paquete base PWA** (`pwa/`) compatible con **Android (Chrome)** e **iPhone (Safari)**, con paridad de marca, esquema de datos y contrato de sincronización:

- **UI Android:** Jetpack Compose, Material 3, Navigation Compose, fuentes locales bundled (`Alata` y `Instrument Sans`), `Coil` para carga de avatares con respaldo de iniciales.
- **Estado y lógica:** `BelfosaViewModel` con `StateFlow<SalonUiState>` reactivo.
- **Persistencia local Android:** Room SQLite (`belfosa_nails.db`) con entidades `ClientEntity`, `ServiceEntity`, `AppointmentEntity`, `TimeBlockEntity` y `SalonSettingsEntity`.
- **Conectividad y sincronización:** `NetworkMonitor` (`ConnectivityManager` + `NetworkCallback`) y contrato `SyncGateway` (`LocalFirstSyncGateway` listo para sustituir por REST/Firebase/Supabase).

## 2. Identidad Visual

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

## 3. Diseño Responsive

- **Compacto (`< 600.dp` / Teléfonos Android e iPhone):** Barra de navegación inferior fija (`Inicio`, `Agenda`, `Clientas`, `Servicios`, `Más`), formularios táctiles, objetivos mínimos de `48.dp` y respeto de `env(safe-area-inset-*)` en iOS con `viewport-fit=cover`.
- **Medio/Expandido (`>= 600.dp` / Tablets y computadoras):** `BelfosaNavigationRail` lateral persistente y contenedores fluidos centrados (`maxWidth = 760.dp`).

## 4. Paridad PWA (`pwa/`) — Android e iPhone

- `index.html` — Detección de plataforma y modo `standalone`, `beforeinstallprompt` para Android, guía paso a paso para Safari en iPhone/iPad, metadatos `apple-mobile-web-app-*` y 5 etiquetas `apple-touch-startup-image` con `media` queries exactas.
- `manifest.webmanifest` / `manifest.json` — Rutas relativas (`./`) compatibles con subrutas de **GitHub Pages**, `display: standalone`, `theme_color: #76565D`, `background_color: #FFFCFA`, iconos `192px`, `512px` y `512px maskable`, accesos directos (`Nueva cita`, `Agenda de hoy`, `Clientas`).
- `icons/apple-touch-icon-180.png` — PNG24 opaco (sin canal alfa) de `180×180` para evitar bordes negros en iOS.
- `splash/` — Pantallas de inicio portrait sobre `#FFFCFA`:
  - `splash-1290x2796.png` (`430×932 @3x`)
  - `splash-1179x2556.png` (`393×852 @3x`)
  - `splash-1170x2532.png` (`390×844 @3x`)
  - `splash-1125x2436.png` (`375×812 @3x`)
  - `splash-750x1334.png` (`375×667 @2x`)
- `sw.js` (`belfosa-nails-v1.1-ios`) — Precaché de App Shell (incluye `apple-touch-icon-180.png`), *stale-while-revalidate* para estáticos, *network-first* con fallback para navegación, listeners de `sync` y `push`/`notificationclick` con rutas relativas.
- `src/db/indexedDb.ts` — Almacenes `clients`, `services`, `appointments` (índices `by_date`, `by_client`), `timeBlocks`, `settings` y `syncQueue`.
- `src/services/syncAdapter.ts` — Cola de sincronización automática al dispararse `online` o mensajes del Service Worker.

### Consideraciones específicas de iOS / Safari

- **Distribución:** iOS **no** permite instalar PWAs desde un archivo ZIP o APK en GitHub Releases; se requiere servir el paquete por **HTTPS** (p. ej. GitHub Pages, Netlify o Cloudflare Pages).
- **Instalación:** Safari no implementa `beforeinstallprompt`; el usuario instala desde **Compartir → Añadir a pantalla de inicio**.
- **Background Sync:** No soportado en Safari; la sincronización se ejecuta cuando vuelve la conexión (`online`) o al reabrir la app (`visibilitychange`).
- **Web Push:** Disponible desde **iOS 16.4+**, exclusivamente cuando la PWA está instalada en la pantalla de inicio.

## 5. Seguridad

- No se incluyen claves privadas, contraseñas ni archivos `.env` en los paquetes de distribución.
- La validación de código fuente no detectó tokens ni credenciales embebidas.
- El APK adjunto (`debug`) utiliza únicamente el certificado estándar de depuración para pruebas internas; para Google Play debe firmarse con una clave de subida propia mediante variables de entorno (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).
