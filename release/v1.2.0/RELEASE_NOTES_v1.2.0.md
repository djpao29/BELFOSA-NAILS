# BELFOSA NAILS v1.2.0

**Tag:** `v1.2.0`  
**Título:** `BELFOSA NAILS v1.2.0 — Limpieza de producción y Google Login real en PWA`  
**Tipo:** Versión estable (`Latest Release`)  
**Repositorio:** `https://github.com/djpao29/BELFOSA-NAILS`

## Limpieza de versiones anteriores

- Se eliminaron por completo `release/v1.0.0/` (7 archivos) y `release/v1.1.0/` (6 archivos).
- Esta carpeta contiene únicamente la nueva compilación **`v1.2.0`**.

## Novedades de v1.2.0

- **Inicio de sesión real con Google en la PWA (`pwa/app.js`):** conectado al proyecto Firebase real **`gen-lang-client-0387472016`** con Firebase Web SDK v11.6.0 (`GoogleAuthProvider`, `browserLocalPersistence`, `signInWithPopup`, respaldo automático a `signInWithRedirect` en Safari iOS standalone, `getRedirectResult`, `signOut` y mensajes de error claros en español).
- **Sincronización real en la nube desde la PWA y Android:** ambos clientes leen y escriben en la misma base Firestore (`ai-studio-android-b806bb62-e11a-4bd3-8843-e0167ed3bdf2`) bajo rutas aisladas `/users/{uid}/...` protegidas por `firestore.rules`.
- **Preparación para producción y limpieza de datos demo:** separación estricta mediante `isDemo` / `is_demo`, exclusión de registros demo en ingresos/estadísticas/conflictos de horario, respaldo JSON automático antes de limpiar y estados vacíos claros con CTAs.
- **APK Android actualizado (`versionCode = 3`, `versionName = "1.2.0"`):** compilado con Credential Manager Google Sign-In y firma SHA-1 verificada (`7F:47:B4:53:25:A1:C8:30:94:8D:BA:CC:A4:50:94:E7:42:D7:80:D3`).
- **Service Worker actualizado (`belfosa-nails-v1.2.0`)** y manifests con `id: "./"` estable.

## Pendiente de configuración externa

1. **Dominio `djpao29.github.io` y `localhost`:** no están registrados aún en *Authorized domains* de Firebase Authentication (`gen-lang-client-0387472016`). Si vas a publicar la PWA en GitHub Pages, agrégalo en **Firebase Console → Authentication → Settings → Authorized domains**. (Los dominios `belfosa-nails-pwa.netlify.app` y `belfosa-nails-pwa.pages.dev` **sí** están autorizados).
2. **Proveedor Email/Password:** opcional; si deseas login con correo y contraseña además de Google, habilítalo manualmente en **Firebase Console → Authentication → Sign-in method**.
3. **Prueba interactiva en dispositivo real:** verifica el flujo completo de Google Sign-In (inicio, recarga/reinicio y cierre de sesión) en un navegador real sobre el dominio HTTPS de producción y en un teléfono Android real antes de distribuir masivamente.
