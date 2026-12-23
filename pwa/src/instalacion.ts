interface AvisoInstalacion extends Event {
  prompt(): Promise<void>;
  userChoice: Promise<{ outcome: "accepted" | "dismissed" }>;
}

const ua = navigator.userAgent;
export const esIos = /iPhone|iPad|iPod/i.test(ua) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
export const esSafari = /Safari/i.test(ua) && !/CriOS|FxiOS|EdgiOS|OPiOS/i.test(ua);
export const estaInstalada =
  (navigator as Navigator & { standalone?: boolean }).standalone === true || matchMedia("(display-mode: standalone)").matches;

let aviso: AvisoInstalacion | null = null;
let alCambiar = (_disponible: boolean) => {};

const cambiar = (nuevo: AvisoInstalacion | null) => {
  aviso = nuevo;
  alCambiar(nuevo !== null);
};

window.addEventListener("beforeinstallprompt", (evento) => {
  evento.preventDefault();
  cambiar(evento as AvisoInstalacion);
});
window.addEventListener("appinstalled", () => cambiar(null));

/** Avisa si el navegador permite instalar con un botón. El evento puede llegar antes que la pantalla. */
export function observarInstalacion(cb: (disponible: boolean) => void): () => void {
  alCambiar = cb;
  cb(aviso !== null);
  return () => { alCambiar = () => {}; };
}

export async function instalar(): Promise<void> {
  const actual = aviso;
  if (!actual) return;
  await actual.prompt();
  await actual.userChoice;
  cambiar(null);
}
