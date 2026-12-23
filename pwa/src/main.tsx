import type { User } from "firebase/auth";
import { render } from "preact";
import { useEffect, useState } from "preact/hooks";
import { Acceso, Comprobacion } from "./pantallas/Acceso.tsx";
import { observarSesion } from "./sesion.ts";

function App() {
  const [usuario, setUsuario] = useState<User | null | undefined>();
  useEffect(() => observarSesion(setUsuario), []);
  if (usuario === undefined) return <p class="cargando" role="status">Cargando…</p>;
  return usuario ? <Comprobacion usuario={usuario} /> : <Acceso />;
}

render(<App />, document.getElementById("app")!);

if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("./sw.js").catch((error) => console.warn("Sin Service Worker:", error));
}
