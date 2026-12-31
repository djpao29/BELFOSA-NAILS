export const DIRECCION_PRINCIPAL = "https://belfosa-nails-pwa.netlify.app/";

// github.io queda fuera a propósito: comparte almacenamiento con otros proyectos del mismo dominio.
const DOMINIOS_CON_ENTRADA = [
  "belfosa-nails-pwa.netlify.app",
  "belfosa-nails-pwa.pages.dev",
  "pruebas--belfosa-nails-pwa.netlify.app",
  "localhost",
];

export const entradaPermitida = (host: string): boolean => DOMINIOS_CON_ENTRADA.includes(host);

/** Texto para la usuaria, o "" si ella misma canceló. */
export function mensajeDeEntrada(codigo: string): string {
  switch (codigo) {
    case "auth/popup-closed-by-user":
    case "auth/cancelled-popup-request":
      return "";
    case "auth/popup-blocked":
      return "El navegador bloqueó la ventana de Google. Permite las ventanas emergentes para esta página y vuelve a intentarlo.";
    case "auth/network-request-failed":
      return "No hay conexión con Google. Revisa tu internet y vuelve a intentarlo.";
    case "auth/unauthorized-domain":
      return "Esta dirección no está autorizada en Firebase.";
    default:
      return `No se pudo entrar (${codigo}).`;
  }
}
