# BELFOSA NAILS — v1.2.0

Compilación limpia de producción de **BELFOSA NAILS** (`v1.2.0`, `versionCode = 3`) con **inicio de sesión real mediante Google (Firebase Authentication)**, **sincronización en tiempo real con Firebase Firestore**, **limpieza de datos de demostración (`isDemo`)** y **estados vacíos con CTAs**.

## Archivos incluidos en `release/v1.2.0/`

- `belfosa-nails-v1.2.0-pwa-bundle.zip` — PWA de producción (`pwa/`) con Firebase Web SDK v11.6.0, Google Sign-In real, persistencia de sesión, sincronización en vivo con Firestore, Service Worker `belfosa-nails-v1.2.0`, iconos y 5 splash screens de iOS.
- `belfosa-nails-v1.2.0-android-debug.apk` — APK Android recién compilado (`versionCode = 3`, `versionName = "1.2.0"`, SHA-1 coincidente con `app/google-services.json`).
- `belfosa-nails-v1.2.0-source.zip` — Código fuente limpio (sin keystores, `.env`, `build/` ni `release/`).
- `RELEASE_NOTES_v1.2.0.md` — Notas listas para publicar en GitHub Releases.
- `DOCUMENTACION_TECNICA.md` — Verificación OAuth, dominios autorizados, arquitectura y pendientes externos.
- `SHA256SUMS.txt` — Sumas de verificación SHA-256 de todos los archivos.

## Instalación rápida

### PWA (Android Chrome, iPhone Safari y escritorio)
1. Descomprime `belfosa-nails-v1.2.0-pwa-bundle.zip` y publícalo en un hosting con **HTTPS** (ya autorizados: `belfosa-nails-pwa.netlify.app`, `belfosa-nails-pwa.pages.dev`).
2. **Android (Chrome):** abre la URL HTTPS → **Continuar con Google** → pulsa **Instalar**.
3. **iPhone (Safari):** abre la URL HTTPS en **Safari** → **Compartir (`↑`)** → **Añadir a pantalla de inicio**.

### Android (APK)
1. Instala `belfosa-nails-v1.2.0-android-debug.apk` (Android 7.0 / API 24+).
2. Pulsa **Continuar con Google** para conectar tu cuenta y recuperar tus datos.
3. Ingresa el PIN del estudio (inicial: **`2026`**, editable en **Más → Configuración**).

## Importante: configuración externa de Google Login en GitHub Pages
Si despliegas la PWA en **`https://djpao29.github.io/BELFOSA-NAILS/`**, agrega primero **`djpao29.github.io`** en **Firebase Console → Authentication → Settings → Authorized domains** (aún no está en la lista).
