# BELFOSA NAILS — Arquitectura PWA (Referencia Web / React + TypeScript)

Esta carpeta contiene los artefactos base listos para desplegar **BELFOSA NAILS** como una **Progressive Web App (PWA)** instalable desde Google Chrome en Android y adaptable a tablets y computadoras, manteniendo paridad exacta con la aplicación Android nativa (Kotlin + Jetpack Compose) de este proyecto.

## Archivos incluidos

- `manifest.webmanifest` — Nombre, modo `standalone`, paleta (`#76565D` / `#FFFCFA`), iconos `any` y `maskable`, y accesos directos de Android (`Nueva cita`, `Agenda de hoy`, `Clientas`).
- `sw.js` — Service Worker con caché del App Shell, navegación resiliente sin conexión, listener de `Background Sync` (`belfosa-sync-queue`) y soporte para `Push Notifications`.
- `src/db/indexedDb.ts` — Esquema tipado en **IndexedDB** (`clients`, `services`, `appointments`, `timeBlocks`, `settings`, `syncQueue`) espejo de la base de datos Room de Android.
- `src/services/syncAdapter.ts` — Interfaz `BackendSyncAdapter` preparada para conectar un backend real (REST API, Firebase o Supabase) con sincronización automática al recuperar conexión.

## Identidad visual aprobada

| Token | Hex |
| --- | --- |
| Primary (Rosa malva) | `#76565D` |
| Rosa empolvado | `#E8BFC7` |
| Rosa claro | `#F8EDEF` |
| Nude | `#E8D8CC` |
| Blanco cálido | `#FFFCFA` |
| Dorado suave | `#C5A46D` |
| Tipografía display | `Alata` |
| Tipografía UI / cuerpo | `Instrument Sans` |

## Adaptación responsive

- **Teléfonos Android (`< 600px`)**: barra de navegación inferior fija (`Inicio`, `Agenda`, `Clientas`, `Servicios`, `Más`), formularios táctiles y controles `>= 48px`.
- **Tablets y computadoras (`>= 600px`)**: navegación lateral (`NavigationRail`) persistente, contenedores fluidos centrados (`max-width: 760px`) y cuadrículas de métricas adaptables sin desplazamiento horizontal.
