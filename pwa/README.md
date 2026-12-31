# BELFOSA NAILS — Arquitectura PWA (Android Chrome + iPhone Safari)

Esta carpeta contiene los artefactos base listos para desplegar **BELFOSA NAILS** como una **Progressive Web App (PWA)** instalable desde **Google Chrome en Android** y **Safari en iPhone/iPad**, adaptable a tablets y computadoras, manteniendo paridad de marca y esquema de datos con la aplicación Android nativa (Kotlin + Jetpack Compose) de este proyecto.

## Archivos incluidos

- `index.html` — Contenedor de la app: metadatos, iconos y pantallas de inicio.
- `app.js` y `styles.css` — Pantallas y estilos, a partir de la versión 1.2.0 de Google AI Studio.
- `src/` — Conexión y sesión. `entorno.ts` decide desde qué direcciones se puede entrar; `firebase.ts` conecta con el mismo proyecto que Android; `sesion.ts` entra y sale; `reglas.ts` tiene las reglas de citas, bloqueos y respaldos de Android; `iconos.ts`, los iconos (Lucide, licencia ISC).
- `fuentes/` e `img/` — Letras y fotos de la app de Android.
- `test/` — Pruebas (`npm test`). `build.mjs` las ejecuta siempre antes de publicar.
- `manifest.webmanifest` / `manifest.json` — Nombre, modo `standalone`, paleta (`#76565D` / `#FFFCFA`), rutas relativas compatibles con GitHub Pages, iconos `192/512/maskable` y accesos directos de Android.
- `icons/apple-touch-icon-180.png` — Icono opaco `180×180` PNG24 (fondo `#795058`) para la pantalla de inicio de iPhone/iPad.
- `splash/` — 5 pantallas de inicio (`apple-touch-startup-image`) sobre `#FFFCFA` para los tamaños portrait más comunes de iPhone (`1290×2796`, `1179×2556`, `1170×2532`, `1125×2436`, `750×1334`).
- `sw.js` — Service Worker que permite abrir la app sin conexión.

El diseño y sus etapas están en [`docs/egm/pwa-funcional.md`](../docs/egm/pwa-funcional.md). Ahora mismo tiene las funciones y el diseño de la app de Android, en pruebas y con datos ficticios.

## Probar en local

Con Node 24 y Java:

1. `npm ci`
2. `npx firebase-tools@16.0.1 emulators:start --project demo-belfosa --only auth,firestore` desde la raíz del repositorio.
3. `EMULADOR=1 node build.mjs` y servir `dist/` en `http://localhost`. Nunca se publica una versión compilada así.

## Despliegue

`npm ci && node build.mjs` genera `dist/`. Netlify y Cloudflare instalan las dependencias por su cuenta al ver `package-lock.json`; la versión de Node sale de `.node-version`. `BASE_PATH` es la única diferencia entre plataformas.

| | Netlify | GitHub Pages | Cloudflare Pages |
| --- | --- | --- | --- |
| Configuración | `/netlify.toml` | `/.github/workflows/deploy-pwa.yml` | Panel de Cloudflare |
| Rama | `main` | `main` | `main` |
| Directorio raíz | `pwa` | `pwa` | `pwa` |
| Comando | `node build.mjs` | `node build.mjs` | `node build.mjs` |
| Salida | `dist` | `dist` | `dist` |
| `BASE_PATH` | sin definir (`/`) | `/BELFOSA-NAILS/` | sin definir (`/`) |
| Rutas internas | redirección en `netlify.toml` | `404.html` | automático (no añadir `404.html`) |

- **Netlify:** *Add new project → Import from GitHub* → elegir el repositorio. El resto se lee de `netlify.toml`.
- **GitHub Pages:** *Settings → Pages → Source → GitHub Actions* (una sola vez).
- **Cloudflare Pages:** *Workers & Pages → Create → Pages → Connect to Git*, con *Framework preset: None* y los valores de la tabla.

No hay variables secretas: la configuración web de Firebase está en `src/firebase.ts` e identifica el proyecto, no da acceso. Cada dirección desde la que se entra debe figurar en `src/entorno.ts` y en *Firebase → Authentication → Settings → Authorized domains*. GitHub Pages queda fuera a propósito: su dominio comparte almacenamiento con otros proyectos, así que solo enlaza a la dirección principal.

## Autenticación y persistencia por cuenta

- **Google Sign-In** está provisionado y activo en la app Android, con sesión persistente y aislamiento por usuario tanto en **Firestore** (`/users/{userId}/...`) como en **Room SQLite** (un archivo de base local separado por cuenta).
- La PWA usa `signInWithPopup`. La redirección exige que la página de ayuda de Firebase esté en el mismo dominio que la app.
- Al cerrar sesión se borra la copia local de los datos.

## Importante: instalación en iPhone (Safari)

- **No es posible instalar una PWA en iPhone desde un ZIP o APK descargado de GitHub Releases.** iOS solo instala PWAs abriendo una **URL pública con HTTPS** en **Safari**.
- Aloja esta carpeta con HTTPS (por ejemplo, gratis en **GitHub Pages**, **Netlify** o **Cloudflare Pages**). Todas las rutas usan `./` para funcionar sin cambios en subrutas como `https://djpao29.github.io/BELFOSA-NAILS/`.
- **Pasos para usuarias de iPhone:**
  1. Abre la URL HTTPS en **Safari**.
  2. Toca **Compartir** (cuadro con flecha `↑`).
  3. Selecciona **Añadir a pantalla de inicio** → **Añadir**.
  4. Abre **Belfosa Nails** desde el icono de la pantalla de inicio para usarla en modo independiente con su splash screen.

### Limitaciones conocidas de Safari en iOS

- No existe el evento `beforeinstallprompt` en iOS, por lo que la pantalla de acceso incluye una guía para instalar desde **Compartir**.

## Identidad visual aprobada

| Token | Hex |
| --- | --- |
| Primary (Rosa malva) | `#76565D` |
| Fondo emblema / icono iOS | `#795058` |
| Rosa empolvado | `#E8BFC7` |
| Rosa claro | `#F8EDEF` |
| Nude | `#E8D8CC` |
| Blanco cálido | `#FFFCFA` |
| Dorado suave | `#C5A46D` |
| Tipografía display | `Alata` |
| Tipografía UI / cuerpo | `Instrument Sans` |

## Adaptación responsive

- **Teléfonos (`< 600px`)**: barra de navegación inferior fija (`Inicio`, `Agenda`, `Clientas`, `Servicios`, `Más`), formularios táctiles, controles `>= 48px` y soporte `env(safe-area-inset-*)` para notch, Dynamic Island e indicador de inicio en iPhone.
- **Tablets y computadoras (`>= 600px`)**: navegación lateral (`NavigationRail`) persistente, contenedores fluidos centrados (`max-width: 760px`) y cuadrículas de métricas adaptables sin desplazamiento horizontal.
