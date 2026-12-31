# Documentación Técnica — BELFOSA NAILS v1.2.0

## 1. Configuración Firebase y OAuth verificada en vivo

- **Proyecto Firebase:** `gen-lang-client-0387472016` (Project Number `685181100788`)
- **Base de datos Firestore:** `ai-studio-android-b806bb62-e11a-4bd3-8843-e0167ed3bdf2`
- **OAuth Web Client ID:** `685181100788-d5jau7gaja8teq4or2qhap5to5faqp51.apps.googleusercontent.com`
- **OAuth Redirect Handler:** `https://gen-lang-client-0387472016.firebaseapp.com/__/auth/handler` (verificado HTTP `200`)
- **Proveedor `google.com`:** ACTIVO (verificado con Identity Toolkit API `accounts:createAuthUri` → `authUri` generado en `accounts.google.com` con `openid` + `userinfo.email`)
- **Android APK SHA-1 (`debug.keystore`):** `7F:47:B4:53:25:A1:C8:30:94:8D:BA:CC:A4:50:94:E7:42:D7:80:D3` (coincide con `certificate_hash` en `app/google-services.json`)

## 2. Dominios autorizados en Firebase Authentication (verificados)

- `gen-lang-client-0387472016.firebaseapp.com` — ✅ Autorizado
- `gen-lang-client-0387472016.web.app` — ✅ Autorizado
- `belfosa-nails-pwa.netlify.app` — ✅ Autorizado
- `belfosa-nails-pwa.pages.dev` — ✅ Autorizado
- `pruebas--belfosa-nails-pwa.netlify.app` — ✅ Autorizado
- `ais-dev-owl5oeyjlgiinbpxdainzz-369891030115.us-west2.run.app` — ✅ Autorizado
- `ais-pre-owl5oeyjlgiinbpxdainzz-369891030115.us-west2.run.app` — ✅ Autorizado
- `djpao29.github.io` — ⚠️ **NO autorizado aún** (agregar en Firebase Console si usas GitHub Pages)
- `localhost` — ⚠️ **NO autorizado aún** (agregar en Firebase Console si pruebas localmente)

## 3. Pruebas ejecutadas en v1.2.0

| Prueba | Resultado |
| --- | --- |
| Identity Toolkit API (`projects?key=...`) | HTTP `200`, 17 dominios autorizados obtenidos |
| Identity Toolkit API (`accounts:createAuthUri`, `google.com`) | `authUri` válido en `accounts.google.com` |
| OAuth Handler (`/__/auth/handler`) | HTTP `200` |
| Firebase JS SDK v11.6.0 CDN (`app`, `auth`, `firestore`) | HTTP/2 `200` |
| Sintaxis ESM `pwa/app.js` (`node --input-type=module --check`) | OK |
| Sintaxis `pwa/sw.js` (`node --check`) | OK |
| Validación JSON y recursos en `manifest.json` / `manifest.webmanifest` | OK (3 iconos, 3 shortcuts, 5 splash screens) |
| Escaneo de secretos privados en `pwa/` | Sin claves privadas ni secretos |
| Compilación Android `compile_applet` (`v1.2.0`, `versionCode = 3`) | `Build succeeded` |
| Reglas Firestore (emulador en turno previo, sin cambios posteriores) | 5/5 PASS y desplegadas |
| Suite Robolectric/Unit (`:app:testDebugUnitTest`, sin cambios en Kotlin salvo versión) | 19/19 PASS |
| Flujo interactivo popup/redirect en navegador real con cuenta Google | **No ejecutable en este sandbox** (sin navegador ni sesión OAuth interactiva) |

## 4. Seguridad

- `pwa/app.js` solo contiene la configuración pública de cliente Firebase (`apiKey`, `authDomain`, `projectId`, `storageBucket`), sin secretos privados ni credenciales de servidor.
- Todas las rutas de Firestore exigen `request.auth != null && request.auth.uid == userId` (`firestore.rules`).
- Las escrituras en la PWA usan `serverTimestamp()` y cumplen las listas blancas de campos y tipos de `firestore.rules`.
