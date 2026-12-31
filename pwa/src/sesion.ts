import { GoogleAuthProvider, onAuthStateChanged, signInWithPopup, signOut, type User } from "firebase/auth";
import { clearIndexedDbPersistence, terminate } from "firebase/firestore";
import { auth, db } from "./firebase.ts";

export const observarSesion = (cb: (usuario: User | null) => void) => onAuthStateChanged(auth, cb);

export async function entrar(): Promise<void> {
  const google = new GoogleAuthProvider();
  google.setCustomParameters({ prompt: "select_account" });
  await signInWithPopup(auth, google);
}

/** Borra la copia local antes de cerrar la sesión. Lanza un error si otra pestaña lo impide. */
export async function salir(): Promise<void> {
  await terminate(db);
  let aviso: number | undefined;
  try {
    // Otra pestaña abierta puede dejar el borrado esperando sin límite.
    await Promise.race([
      clearIndexedDbPersistence(db),
      new Promise((_, rechazar) => { aviso = window.setTimeout(() => rechazar(new Error("bloqueado")), 5000); }),
    ]);
  } finally {
    clearTimeout(aviso);
  }
  await signOut(auth);
  // Una instancia cerrada de Firestore no se puede reutilizar.
  location.reload();
}
