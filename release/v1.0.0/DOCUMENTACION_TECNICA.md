# Documentación Técnica — BELFOSA NAILS v1.0.0

## 1. Arquitectura General

El repositorio entrega una aplicación **Android nativa completamente funcional** (Kotlin + Jetpack Compose + Material 3 + Room) y un **paquete base PWA** (`pwa/`) con paridad de marca, esquema de datos y contrato de sincronización:

- **UI Android:** Jetpack Compose, Material 3, Navigation Compose, fuentes locales bundled (`Alata` y `Instrument Sans`), `Coil` para carga de avatares con respaldo de iniciales.
- **Estado y lógica:** `BelfosaViewModel` con `StateFlow<SalonUiState>` reactivo.
- **Persistencia local Android:** Room SQLite (`belfosa_nails.db`) con entidades `ClientEntity`, `ServiceEntity`, `AppointmentEntity`, `TimeBlockEntity` y `SalonSettingsEntity`.
- **Conectividad y sincronización:** `NetworkMonitor` (`ConnectivityManager` + `NetworkCallback`) y contrato `SyncGateway` (`LocalFirstSyncGateway` listo para sustituir por REST/Firebase/Supabase).

## 2. Identidad Visual

| Token | Hex | Uso |
| --- | --- | --- |
| Primary | `#76565D` | Botones principales, barra de tema PWA, iconos activos |
| Rosa Empolvado | `#E8BFC7` | Contenedores destacados y pills de navegación |
| Rosa Claro | `#F8EDEF` | Tarjetas secundarias e inputs |
| Nude | `#E8D8CC` | Acentos cálidos y superficies elevadas |
| Blanco Cálido | `#FFFCFA` | Fondo principal y Splash Screen |
| Dorado Suave | `#C5A46D` | Detalles premium e indicadores de ingresos |
| Disponible | `#3B7A5E` / `#EBF5F0` | Horarios libres y citas confirmadas |
| Ocupado | `#A84250` / `#FCEBEE` | Horarios ocupados y cancelaciones |
| Pendiente | `#8F7340` / `#FDF5E4` | Citas pendientes de confirmación/cobro |

## 3. Diseño Responsive

- **Compacto (`< 600.dp` / Teléfonos Android):** Barra de navegación inferior fija (`Inicio`, `Agenda`, `Clientas`, `Servicios`, `Más`), formularios táctiles y objetivos mínimos de `48.dp`.
- **Medio/Expandido (`>= 600.dp` / Tablets y computadoras):** `BelfosaNavigationRail` lateral persistente y contenedores fluidos centrados (`maxWidth = 760.dp`).

## 4. Paridad PWA (`pwa/`)

- `manifest.webmanifest` / `manifest.json` — `display: standalone`, `theme_color: #76565D`, `background_color: #FFFCFA`, iconos `192px`, `512px` y `512px maskable`, accesos directos (`Nueva cita`, `Agenda de hoy`, `Clientas`).
- `sw.js` — Precaché de App Shell, *stale-while-revalidate* para estáticos, *network-first* con fallback para navegación, listeners de `sync` y `push`/`notificationclick`.
- `src/db/indexedDb.ts` — Almacenes `clients`, `services`, `appointments` (índices `by_date`, `by_client`), `timeBlocks`, `settings` y `syncQueue`.
- `src/services/syncAdapter.ts` — Cola de sincronización automática al dispararse `online` o mensajes del Service Worker.

## 5. Seguridad

- No se incluyen claves privadas, contraseñas ni archivos `.env` en los paquetes de distribución.
- La validación de código fuente no detectó tokens ni credenciales embebidas.
- El APK adjunto (`debug`) utiliza únicamente el certificado estándar de depuración para pruebas internas; para Google Play debe firmarse con una clave de subida propia mediante variables de entorno (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).
