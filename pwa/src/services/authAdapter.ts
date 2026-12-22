/**
 * Contrato de autenticación multiplataforma (Android Chrome, iPhone Safari y escritorio)
 * para la versión PWA React/TypeScript de BELFOSA NAILS.
 *
 * Estado del backend (proyecto Firebase: gen-lang-client-0387472016):
 * - Google Sign-In: HABILITADO y activo en la app Android.
 * - Correo y contraseña (registro + recuperación): requiere habilitar manualmente el proveedor
 *   "Email/Password" en Firebase Console → Authentication → Sign-in method.
 *
 * Persistencia de sesión recomendada en Firebase Web SDK v10+:
 * - Usa `setPersistence(auth, browserLocalPersistence)` (IndexedDB/LocalStorage) para que la
 *   sesión permanezca activa al cerrar la PWA o reiniciar el teléfono.
 * - En Safari iOS (modo standalone), usa `signInWithRedirect` como respaldo si el navegador
 *   bloquea `signInWithPopup`.
 */

export interface AuthUserSummary {
  uid: string;
  email: string;
  displayName: string;
  provider: "google.com" | "password";
}

export interface BelfosaWebAuthAdapter {
  getCurrentUser(): AuthUserSummary | null;
  onAuthStateChanged(callback: (user: AuthUserSummary | null) => void): () => void;
  /** Inicia sesión con Google (popup en escritorio / redirect en Safari iOS standalone). */
  signInWithGoogle(): Promise<AuthUserSummary>;
  /** Requiere habilitar "Email/Password" manualmente en Firebase Console. */
  signInWithEmail(email: string, password: string): Promise<AuthUserSummary>;
  /** Requiere habilitar "Email/Password" manualmente en Firebase Console. */
  registerWithEmail(email: string, password: string, displayName: string): Promise<AuthUserSummary>;
  /** Envía enlace de recuperación de contraseña (requiere Email/Password habilitado). */
  sendPasswordReset(email: string): Promise<void>;
  /** Sincroniza cambios pendientes antes de cerrar sesión manualmente. */
  signOut(): Promise<void>;
}

/**
 * Detecta si la app corre en modo standalone dentro de iOS Safari, donde los popups
 * de OAuth pueden bloquearse y conviene usar flujo redirect.
 */
export function shouldPreferRedirectForGoogleSignIn(): boolean {
  const ua = navigator.userAgent || "";
  const isIos = /iPhone|iPad|iPod/i.test(ua) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
  const isStandalone =
    (window.navigator as Navigator & { standalone?: boolean }).standalone === true ||
    window.matchMedia("(display-mode: standalone)").matches;
  return isIos && isStandalone;
}
