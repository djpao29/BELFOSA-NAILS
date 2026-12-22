# BELFOSA NAILS — v1.0.0

Aplicación de gestión elegante para estudios de uñas y belleza: citas, agenda diaria/semanal/mensual, bloqueos de horario, clientas, catálogo de servicios, control de pagos, estadísticas y configuración del salón.

## Contenido de este Release

- `belfosa-nails-v1.0.0-source.zip` — Código fuente limpio del proyecto Android (Kotlin + Jetpack Compose) y la arquitectura PWA (`pwa/`). Excluye claves, keystores y archivos `.env`.
- `belfosa-nails-v1.0.0-pwa-bundle.zip` — Paquete base PWA listo para alojar en HTTPS (`index.html`, `manifest.webmanifest`, `manifest.json`, `sw.js`, iconos `192/512/maskable`, esquema **IndexedDB** y adaptador de sincronización).
- `belfosa-nails-v1.0.0-android-debug.apk` — Compilación Android **real y funcional** (firmada con clave de depuración para instalación directa/pruebas; no es un APK firmado para Google Play).
- `DOCUMENTACION_TECNICA.md` — Arquitectura, modelo de datos, breakpoints responsive y guía de sincronización.
- `SHA256SUMS.txt` — Sumas de verificación SHA-256 de todos los adjuntos.

## Instalación en Android (APK de prueba)

1. Descarga `belfosa-nails-v1.0.0-android-debug.apk` en tu teléfono Android (Android 7.0 / API 24 o superior).
2. Abre el archivo y permite la instalación de aplicaciones desconocidas si el sistema lo solicita.
3. Abre **Belfosa Nails** e ingresa con el PIN inicial **`2026`** (puedes cambiarlo luego en **Más → Configuración del salón**).

## Instalación de la base PWA en Android (Google Chrome)

1. Descomprime `belfosa-nails-v1.0.0-pwa-bundle.zip` y publica la carpeta en un servidor con **HTTPS** (por ejemplo: GitHub Pages, Netlify o Cloudflare Pages) o pruébala localmente en `http://localhost`:
   ```bash
   python3 -m http.server 8080 --directory .
   ```
2. Abre la URL en **Google Chrome para Android**.
3. Toca **“Instalar BELFOSA NAILS en este dispositivo”** o el menú `⋮` → **Instalar aplicación / Añadir a la pantalla de inicio**.
4. La PWA se abrirá en modo `standalone` sin la barra del navegador, con icono propio y caché *offline* mediante `sw.js`.

## Compilar el proyecto Android desde código fuente

Requisitos: Android Studio (compatible con AGP 9.1.1 / Gradle Kotlin DSL) y JDK 17+.

```bash
./gradlew :app:assembleDebug
```
