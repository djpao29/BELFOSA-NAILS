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
- Monitoreo real de red con `ConnectivityManager` y arquitectura `SyncGateway` lista para conectar un backend real.
- Paquete base **PWA** validado (`index.html`, `manifest.webmanifest`, `manifest.json`, `sw.js`, iconos `192/512/maskable`, `IndexedDB` y adaptador de sincronización).
- Auditoría de seguridad limpia: sin claves, contraseñas ni archivos `.env` en los paquetes.

## Requisitos de instalación

- **Android (APK):** Android 7.0 (API 24) o superior.
- **PWA (navegador):** Google Chrome en Android (u otro navegador moderno) servido sobre **HTTPS** o `http://localhost`.

## Cómo instalar la PWA en Android

1. Descomprime `belfosa-nails-v1.0.0-pwa-bundle.zip` y publícalo en un hosting HTTPS (GitHub Pages, Netlify o Cloudflare Pages).
2. Ábrelo desde **Google Chrome en Android**.
3. Pulsa **Instalar** o menú `⋮` → **Instalar aplicación** para usarlo en modo independiente (`standalone`).

## Notas / problemas conocidos

- El archivo `belfosa-nails-v1.0.0-android-debug.apk` es un **APK real y funcional firmado con certificado de depuración** (ideal para instalación y pruebas directas). Para distribuirlo en Google Play, fírmalo con tu propio keystore de producción.
- El paquete `belfosa-nails-v1.0.0-pwa-bundle.zip` incluye el shell instalable, iconos, manifest, Service Worker, esquema **IndexedDB** y adaptador de sincronización; la interfaz completa interactiva de esta versión reside en la app Android nativa (Kotlin + Jetpack Compose).
- La sincronización remota en la nube y las notificaciones *push* requieren conectar un backend real al contrato `SyncGateway` / `BackendSyncAdapter`.
