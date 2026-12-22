# BELFOSA NAILS — v1.0.0

Aplicación de gestión elegante para estudios de uñas y belleza: citas, agenda diaria/semanal/mensual, bloqueos de horario, clientas, catálogo de servicios, control de pagos, estadísticas y configuración del salón.

## Contenido de este Release

- `belfosa-nails-v1.0.0-source.zip` — Código fuente limpio del proyecto Android (Kotlin + Jetpack Compose) y la arquitectura PWA (`pwa/`). Excluye claves, keystores y archivos `.env`.
- `belfosa-nails-v1.0.0-pwa-bundle.zip` — Paquete base PWA optimizado para **Android (Chrome)** e **iPhone (Safari)**: `index.html`, `manifest.webmanifest`, `manifest.json`, `sw.js`, iconos `192/512/maskable`, icono opaco iOS `apple-touch-icon-180.png`, 5 splash screens para iPhone, esquema **IndexedDB** y adaptador de sincronización.
- `belfosa-nails-v1.0.0-android-debug.apk` — Compilación Android **real y funcional** (firmada con clave de depuración para instalación directa/pruebas; no es un APK firmado para Google Play).
- `DOCUMENTACION_TECNICA.md` — Arquitectura, modelo de datos, breakpoints responsive, compatibilidad iOS Safari y guía de sincronización.
- `SHA256SUMS.txt` — Sumas de verificación SHA-256 de todos los adjuntos.

## Instalación en Android (APK de prueba)

1. Descarga `belfosa-nails-v1.0.0-android-debug.apk` en tu teléfono Android (Android 7.0 / API 24 o superior).
2. Abre el archivo y permite la instalación de aplicaciones desconocidas si el sistema lo solicita.
3. Abre **Belfosa Nails** e ingresa con el PIN inicial **`2026`** (puedes cambiarlo luego en **Más → Configuración del salón**).

## Instalación de la base PWA (Android e iPhone)

### Paso previo obligatorio: publicar en HTTPS
Tanto Android (para modo `standalone` y Service Worker) como **iPhone (obligatorio)** requieren abrir la PWA desde una **URL con HTTPS** (por ejemplo, gratis en **GitHub Pages**, **Netlify** o **Cloudflare Pages**).

- **No es posible instalar una PWA en iPhone desde un ZIP o APK descargado directamente de GitHub Releases.** El paquete `belfosa-nails-v1.0.0-pwa-bundle.zip` está listo con rutas relativas (`./`) para descomprimirse y publicarse en HTTPS (incluyendo subrutas de GitHub Pages).
- Para pruebas locales rápidas en computadora:
  ```bash
  python3 -m http.server 8080 --directory .
  ```

### En Android (Google Chrome)
1. Abre la URL HTTPS en **Google Chrome para Android**.
2. Toca **“Instalar BELFOSA NAILS en este dispositivo”** o el menú `⋮` → **Instalar aplicación / Añadir a la pantalla de inicio**.
3. La PWA se abrirá en modo `standalone` sin la barra del navegador, con icono propio y caché *offline* mediante `sw.js`.

### En iPhone / iPad (Safari)
1. Abre la URL HTTPS en **Safari** (si la abres en Chrome u otro navegador de iOS, la página te indicará cambiar a Safari).
2. Toca el botón **Compartir** (cuadro con flecha `↑`) en la barra inferior de Safari.
3. Selecciona **Añadir a pantalla de inicio** → **Añadir**.
4. Ábrela desde el nuevo icono **Belfosa Nails** en tu pantalla de inicio: se ejecutará en modo independiente, con su icono `180×180`, splash screen personalizado y soporte `safe-area-inset` para notch / Dynamic Island.

## Compilar el proyecto Android desde código fuente

Requisitos: Android Studio (compatible con AGP 9.1.1 / Gradle Kotlin DSL) y JDK 17+.

```bash
./gradlew :app:assembleDebug
```
