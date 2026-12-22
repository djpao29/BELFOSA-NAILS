# BELFOSA NAILS v1.1.0

**Tag sugerido:** `v1.1.0`  
**Título:** `BELFOSA NAILS v1.1.0 — Google Sign-In y persistencia en la nube`  
**Tipo:** Actualización estable (`Latest Release`)  
**Repositorio:** `https://github.com/djpao29/BELFOSA-NAILS`

## Novedades de v1.1.0

- **Inicio de sesión con Google (Jetpack Credential Manager)** integrado y verificado en el APK compilado (`AuthScreen`, `GetSignInWithGoogleOption`, `default_web_client_id`, `firestore_database_id` y firma SHA-1 coincidente con `google-services.json`).
- **Persistencia permanente en la nube con Firebase Firestore**, sincronización en tiempo real por usuario (`/users/{userId}/...`) y reglas de seguridad probadas en emulador (`4/4 pass`) y desplegadas.
- **Aislamiento local por cuenta en Room SQLite** (un archivo de base de datos por usuario): cerrar sesión, reiniciar el teléfono o cambiar de cuenta nunca mezcla ni borra registros.
- **Cierre de sesión seguro** en Configuración con sincronización previa de cambios pendientes y confirmación si hay modificaciones sin conexión.
- **Copias de seguridad portables en JSON** (Exportar / Restaurar sin permisos de almacenamiento) compatibles entre Android y PWA.
- **Base PWA optimizada para Android (Chrome) e iPhone (Safari)**: icono opaco `180×180`, 5 splash screens portrait, `safe-area-inset-*`, `navigator.storage.persist()`, contrato compartido de Firestore (`firestoreSyncAdapter.ts`) y contrato multiplataforma de autenticación (`authAdapter.ts`).

## Archivos adjuntos sugeridos para el Release

- `belfosa-nails-v1.1.0-android-debug.apk` — APK real recién compilado (`versionCode = 2`, `versionName = "1.1.0"`) con Google Sign-In y Firebase Firestore incluidos (firmado con clave de depuración para pruebas/instalación directa).
- `belfosa-nails-v1.1.0-pwa-bundle.zip` — Paquete base PWA listo para alojar en HTTPS (GitHub Pages, Netlify o Cloudflare Pages).
- `belfosa-nails-v1.1.0-source.zip` — Código fuente limpio (sin `.env`, keystores ni logs de depuración).
- `README.md` y `DOCUMENTACION_TECNICA.md` — Guías de instalación y arquitectura.
- `SHA256SUMS.txt` — Sumas de verificación SHA-256 de todos los archivos.

## Notas importantes y limitaciones conocidas

- **Correo y contraseña:** no está incluido en este APK porque el entorno solo provisiona Google Sign-In. Para activarlo manualmente en el proyecto **`gen-lang-client-0387472016`**, abre **Firebase Console → Authentication → Sign-in method → Email/Password → Habilitar** y luego agrega el flujo en Android/Web.
- **Paridad PWA vs. APK:** el APK Android incluye toda la interfaz interactiva completa (todas las pantallas, Room, Google Sign-In, Firestore y respaldo JSON). La carpeta `pwa/` incluye la base instalable (iconos, splash screens iOS, Service Worker, IndexedDB persistente y contratos de auth/sync), no una reimplementación React completa de las 11 pantallas.
- **Publicación en GitHub:** sube manualmente los archivos de esta carpeta en `https://github.com/djpao29/BELFOSA-NAILS/releases/new` usando el tag `v1.1.0`.
- **Verificación de firma:** el SHA-1 del APK de depuración coincide con el `certificate_hash` registrado en `app/google-services.json`. Se recomienda probar el botón **Continuar con Google** en un teléfono Android real antes de distribuirlo masivamente.
