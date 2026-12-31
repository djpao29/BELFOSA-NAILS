import { initializeApp } from "firebase/app";
import { connectAuthEmulator, getAuth } from "firebase/auth";
import {
  CACHE_SIZE_UNLIMITED,
  connectFirestoreEmulator,
  initializeFirestore,
  persistentLocalCache,
  persistentMultipleTabManager,
} from "firebase/firestore";

declare const __EMULADOR__: boolean;

// Identifica el proyecto, no da acceso: el acceso lo deciden la sesión y firestore.rules.
const configuracion = {
  apiKey: "AIzaSyC1J6LGy_Y3Hajp25AIcCGN2B3Klk_nYSA",
  appId: "1:685181100788:web:a0226ceb5780de583b74a1",
  authDomain: "gen-lang-client-0387472016.firebaseapp.com",
  projectId: "gen-lang-client-0387472016",
};
const BASE_DE_DATOS = "ai-studio-android-b806bb62-e11a-4bd3-8843-e0167ed3bdf2";

export const configurado = __EMULADOR__ || configuracion.apiKey !== "";

const app = initializeApp(
  __EMULADOR__ ? { apiKey: "demo", authDomain: "localhost", projectId: "demo-belfosa" }
    // Sin clave, getAuth lanza un error y la pantalla no llegaría a mostrarse.
    : { ...configuracion, apiKey: configuracion.apiKey || "sin-configurar" },
);
export const auth = getAuth(app);
auth.languageCode = "es";
export const db = initializeFirestore(app, {
  localCache: persistentLocalCache({
    tabManager: persistentMultipleTabManager(),
    cacheSizeBytes: CACHE_SIZE_UNLIMITED,
  }),
}, BASE_DE_DATOS);

if (__EMULADOR__) {
  connectAuthEmulator(auth, "http://127.0.0.1:9099", { disableWarnings: true });
  connectFirestoreEmulator(db, "127.0.0.1", 8085);
}
