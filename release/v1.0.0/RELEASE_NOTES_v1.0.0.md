# BELFOSA NAILS v1.0.0

**Tag:** `v1.0.0`  
**Tipo:** Primera versión estable (`Latest Release`)  
**Repositorio:** `https://github.com/djpao29/BELFOSA-NAILS`

## Descripción

**BELFOSA NAILS v1.0.0** es la primera versión estable del sistema de gestión para estudios de uñas y belleza, con una experiencia móvil cuidada, paleta en rosa empolvado, nude, blanco cálido y dorado suave, y funcionamiento *offline-first*.

## Funcionalidades implementadas

- **Splash Screen y acceso por PIN** (PIN inicial: `2026`, editable en Configuración).
- **Dashboard (`Inicio`):** resumen del día, acceso rápido a *Nueva cita*, próxima cita, métricas (horarios libres, confirmadas, ingresos hoy) e indicador real de conexión (`En línea` / `Sin conexión`).
- **Agenda diaria, semanal y mensual:** línea de tiempo por hora, estados codificados por color (`Disponible`, `Ocupado`, `Pendiente`, `No laboral`) y bloqueo de horarios o días completos.
- **Registro y edición de citas:** selector de clienta (con creación rápida), servicio con cálculo automático de duración y precio en `RD$`, calendario interactivo, detección dinámica de conflictos y pantalla de confirmación.
- **Gestión de clientas:** listado con búsqueda en vivo por nombre o teléfono, métricas de visitas/gasto total, servicios frecuentes e historial completo.
- **Catálogo de servicios:** tarjetas con fotografía, estado `Activo`/`Inactivo`, alta y edición de precios y duración.
- **Control de pagos y estadísticas (`Más`):** registro de cobros (`Efectivo`, `Transferencia`, `Tarjeta`), desglose visual por método de pago, KPIs (`Citas activas`, `Completadas`, `Ticket promedio`, `Más solicitado`) y control de sincronización.
- **Configuración del salón:** días laborables interactivos, horario de atención, cambio de PIN, notificaciones y respaldo local.

## Mejoras de esta versión

- Navegación adaptable: barra inferior fija en teléfonos Android (`< 600.dp`) y `NavigationRail` lateral en tablets/computadoras (`>= 600.dp`).
- **Persistencia permanente y sincronización real en la nube:**
  - Base local permanente **Room SQLite** en Android (sin migraciones destructivas) y **IndexedDB + `navigator.storage.persist()`** en la base PWA (Android e iPhone).
  - Inicio de sesión con **Google Sign-In** (Jetpack Credential Manager) y sincronización en tiempo real con **Firebase Firestore** aislada por usuario (`/users/{userId}/...`).
  - Recuperación automática al reinstalar o cambiar de dispositivo, y cola offline que sincroniza al recuperar conexión.
  - **Copias de seguridad portables JSON** (Exportar / Restaurar sin permisos de almacenamiento) compatibles entre Android y PWA.
- Monitoreo real de red con `ConnectivityManager`.
- Paquete base **PWA** optimizado para **Android (Chrome)** e **iPhone (Safari)**:
  - `manifest.webmanifest` / `manifest.json` con rutas relativas compatibles con GitHub Pages.
  - `sw.js` con caché *offline* del App Shell (incluyendo `apple-touch-icon-180.png`).
  - Icono opaco `180×180` para iOS y 5 splash screens (`apple-touch-startup-image`) sobre `#FFFCFA`.
  - Detección automática de iOS Safari con guía paso a paso de instalación, soporte `safe-area-inset-*`, estado de `navigator.storage.persist()` y detección de modo `standalone`.
  - Esquema **IndexedDB** (`src/db/indexedDb.ts`) y adaptador compartido con Firestore (`src/services/firestoreSyncAdapter.ts`).
- Auditoría de seguridad limpia: reglas Firestore probadas en emulador (`4/4 pass`), sin claves privadas ni archivos `.env` en los paquetes.

## Requisitos de instalación

- **Android (APK):** Android 7.0 (API 24) o superior.
- **PWA (Android / iPhone):** servidor con **HTTPS** (p. ej. GitHub Pages, Netlify o Cloudflare Pages) o `http://localhost` para pruebas.
  - **Android:** Google Chrome.
  - **iPhone / iPad:** Safari (iOS 16.4+ si en el futuro se activan notificaciones *push*).

## Cómo instalar la PWA

> **Importante:** ni iPhone ni Chrome pueden instalar una PWA directamente desde un archivo ZIP o APK descargado de GitHub Releases. Primero publica el contenido de `belfosa-nails-v1.0.0-pwa-bundle.zip` en una URL con **HTTPS** (por ejemplo, activando **GitHub Pages** en este mismo repositorio).

- **Android (Chrome):** abre la URL HTTPS → pulsa **Instalar** o menú `⋮` → **Instalar aplicación**.
- **iPhone (Safari):** abre la URL HTTPS en **Safari** → toca **Compartir** (`↑`) → **Añadir a pantalla de inicio** → **Añadir**.

## Notas / problemas conocidos

- El archivo `belfosa-nails-v1.0.0-android-debug.apk` es un **APK real y funcional firmado con certificado de depuración** (ideal para instalación y pruebas directas). Para distribuirlo en Google Play, fírmalo con tu propio keystore de producción.
- El paquete `belfosa-nails-v1.0.0-pwa-bundle.zip` incluye el shell instalable para Android e iPhone, iconos, splash screens, manifest, Service Worker, esquema **IndexedDB** y adaptador de sincronización; la interfaz completa interactiva de esta versión reside en la app Android nativa (Kotlin + Jetpack Compose).
- En **Safari (iOS)**: no existe `beforeinstallprompt`, no se soporta *Background Sync API* (sincroniza al recuperar conexión o reabrir la app) y las notificaciones *push* requieren iOS 16.4+ una vez añadida la app a la pantalla de inicio.
- La sincronización remota en la nube y las notificaciones *push* requieren conectar un backend real al contrato `SyncGateway` / `BackendSyncAdapter`.
