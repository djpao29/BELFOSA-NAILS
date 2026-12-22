# BELFOSA NAILS — v1.1.0

Aplicación de gestión para estudios de uñas y belleza con **Google Sign-In**, **persistencia permanente en la nube (Firebase Firestore)**, almacenamiento local aislado por cuenta (**Room SQLite**) y copias de seguridad portables en **JSON**.

## Contenido de este paquete (`release/v1.1.0/`)

- `belfosa-nails-v1.1.0-android-debug.apk` — APK real compilado (`versionCode = 2`, `versionName = "1.1.0"`) con Google Sign-In y Firebase Firestore integrados (firmado con clave de depuración para instalación directa).
- `belfosa-nails-v1.1.0-pwa-bundle.zip` — Base Progressive Web App para **Android (Chrome)** e **iPhone (Safari)** con iconos, 5 splash screens de iOS, Service Worker offline, IndexedDB persistente (`navigator.storage.persist()`), respaldo JSON y contratos de auth/sync.
- `belfosa-nails-v1.1.0-source.zip` — Código fuente limpio del proyecto Android y `pwa/` (sin claves privadas, keystores ni archivos `.env`).
- `RELEASE_NOTES_v1.1.0.md` — Notas listas para pegar en GitHub Releases.
- `DOCUMENTACION_TECNICA.md` — Arquitectura, firma, reglas Firestore y compatibilidad iOS/Android.
- `SHA256SUMS.txt` — Sumas de verificación SHA-256.

## Instalación en Android (APK)

1. Descarga `belfosa-nails-v1.1.0-android-debug.apk` (Android 7.0 / API 24 o superior).
2. Instálalo (si tenías v1.0.0, se actualizará automáticamente por `versionCode = 2`).
3. Toca **Continuar con Google** para conectar tu cuenta y sincronizar tus datos en la nube.
4. Ingresa tu PIN local del estudio (PIN inicial: **`2026`**, editable en **Más → Configuración del salón**).

## Instalación de la base PWA (Android e iPhone)

1. Descomprime `belfosa-nails-v1.1.0-pwa-bundle.zip` y publícalo en un hosting con **HTTPS** (GitHub Pages, Netlify o Cloudflare Pages).
2. **Android (Chrome):** abre la URL HTTPS y pulsa **Instalar**.
3. **iPhone (Safari):** abre la URL HTTPS en **Safari** → **Compartir (`↑`)** → **Añadir a pantalla de inicio** → **Añadir**.

## Cómo publicar en GitHub Releases

1. Abre `https://github.com/djpao29/BELFOSA-NAILS/releases/new`.
2. Crea el tag **`v1.1.0`** y título **`BELFOSA NAILS v1.1.0`**.
3. Copia el texto de `RELEASE_NOTES_v1.1.0.md`.
4. Adjunta todos los archivos de `release/v1.1.0/` y pulsa **Publish release**.
