/**
 * Configuración compartida entre la app Android y la PWA (Android Chrome / iPhone Safari)
 * para sincronizar exactamente los mismos datos en Firebase Firestore.
 *
 * Nota de seguridad: No se incrustan claves privadas ni credenciales de servidor.
 * Los usuarios se autentican con Google Sign-In y las reglas en /firestore.rules
 * aíslan cada estudio en /users/{userId}/...
 */

export const BELFOSA_FIRESTORE_CONFIG = {
  projectId: "gen-lang-client-0387472016",
  databaseId: "ai-studio-android-b806bb62-e11a-4bd3-8843-e0167ed3bdf2",
  collections: {
    clients: (uid: string) => `users/${uid}/clients`,
    services: (uid: string) => `users/${uid}/services`,
    appointments: (uid: string) => `users/${uid}/appointments`,
    timeBlocks: (uid: string) => `users/${uid}/timeBlocks`,
    settings: (uid: string) => `users/${uid}/settings/salon`
  }
} as const;
