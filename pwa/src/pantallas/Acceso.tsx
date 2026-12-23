import type { User } from "firebase/auth";
import { collection, doc, getDocFromServer, getDocsFromServer, limit, query } from "firebase/firestore";
import type { ComponentChildren } from "preact";
import { useEffect, useState } from "preact/hooks";
import { DIRECCION_PRINCIPAL, entradaPermitida, mensajeDeEntrada } from "../entorno.ts";
import { configurado, db } from "../firebase.ts";
import { esIos, esSafari, estaInstalada, instalar, observarInstalacion } from "../instalacion.ts";
import { entrar, salir } from "../sesion.ts";

const codigoDe = (error: unknown) => (error as { code?: string }).code ?? "desconocido";

const Marco = ({ children }: { children: ComponentChildren }) => (
  <main class="tarjeta">
    <img src="./icons/apple-touch-icon-180.png" alt="" class="emblema" width="88" height="88" />
    <h1>BELFOSA NAILS</h1>
    {children}
  </main>
);

function GuiaInstalacion() {
  const [disponible, setDisponible] = useState(false);
  useEffect(() => observarInstalacion(setDisponible), []);
  if (estaInstalada) return null;
  if (disponible) return <button type="button" class="boton secundario" onClick={() => void instalar()}>Instalar la app</button>;
  return (
    <details class="guia">
      <summary>Cómo instalar la app</summary>
      <ol>
        {esIos ? (
          <>
            {!esSafari && <li>Abre esta dirección en <strong>Safari</strong>.</li>}
            <li>Toca <strong>Compartir</strong> (cuadro con flecha hacia arriba).</li>
            <li>Elige <strong>Añadir a pantalla de inicio</strong> y luego <strong>Añadir</strong>.</li>
          </>
        ) : (
          <>
            <li>Si abriste el enlace desde WhatsApp, Instagram o Facebook, ábrelo en <strong>Chrome</strong>.</li>
            <li>Toca el menú <strong>⋮</strong> de Chrome.</li>
            <li>Elige <strong>Instalar aplicación</strong> o <strong>Añadir a pantalla de inicio</strong>.</li>
          </>
        )}
      </ol>
    </details>
  );
}

export function Acceso() {
  const [entrando, setEntrando] = useState(false);
  const [error, setError] = useState("");

  async function alEntrar() {
    setEntrando(true);
    setError("");
    try {
      await entrar();
    } catch (e) {
      setError(mensajeDeEntrada(codigoDe(e)));
    }
    setEntrando(false);
  }

  if (!entradaPermitida(location.hostname)) {
    return (
      <Marco>
        <p>La app se usa desde su dirección principal.</p>
        <a class="boton" href={DIRECCION_PRINCIPAL}>Abrir Belfosa Nails</a>
      </Marco>
    );
  }
  return (
    <Marco>
      <p>Entra con la misma cuenta de Google que usas en la app Android.</p>
      {configurado
        ? <button type="button" class="boton" disabled={entrando} onClick={alEntrar}>{entrando ? "Abriendo Google…" : "Entrar con Google"}</button>
        : <p class="aviso">Falta conectar la app con Firebase.</p>}
      <p class="aviso error" role="alert" hidden={!error}>{error}</p>
      <p class="nota">No entres desde un equipo compartido: los datos de tus clientas quedan guardados en él hasta que cierres sesión.</p>
      <GuiaInstalacion />
    </Marco>
  );
}

type Nube = "leyendo" | "vacia" | "incompleta" | { negocio: string } | { error: string };

async function leerNube(uid: string): Promise<Nube> {
  try {
    const ajustes = await getDocFromServer(doc(db, "users", uid, "settings", "salon"));
    if (ajustes.exists()) return { negocio: ajustes.get("businessName") };
    const clientas = await getDocsFromServer(query(collection(db, "users", uid, "clients"), limit(1)));
    return clientas.empty ? "vacia" : "incompleta";
  } catch (e) {
    return { error: codigoDe(e) };
  }
}

/** Etapa 0: comprueba que la sesión llega a los datos. La agenda la sustituirá en la etapa 2. */
export function Comprobacion({ usuario }: { usuario: User }) {
  const [nube, setNube] = useState<Nube>("leyendo");
  const [saliendo, setSaliendo] = useState(false);
  const [error, setError] = useState("");
  const leer = () => {
    setNube("leyendo");
    void leerNube(usuario.uid).then(setNube);
  };
  useEffect(leer, [usuario.uid]);

  async function alSalir() {
    setSaliendo(true);
    setError("");
    try {
      await salir();
    } catch {
      setError("No se pudieron borrar los datos de este dispositivo. Cierra las otras pestañas de Belfosa Nails y vuelve a intentarlo.");
      setSaliendo(false);
    }
  }

  return (
    <Marco>
      <p>Sesión de <strong>{usuario.email}</strong></p>
      <div aria-live="polite">
        {nube === "leyendo" && <p class="aviso">Leyendo tus datos…</p>}
        {nube === "vacia" && <p class="aviso">Esta cuenta no tiene datos. Abre la app Android con esta misma cuenta para subirlos, o cierra sesión y entra con otra.</p>}
        {nube === "incompleta" && <p class="aviso">La primera copia quedó a medias. Pulsa «Sincronizar» en la app Android.</p>}
        {typeof nube === "object" && "negocio" in nube && <p class="aviso ok">Conectada con los datos de {nube.negocio}.</p>}
        {typeof nube === "object" && "error" in nube && (
          <p class="aviso error">
            {nube.error === "unavailable" ? "Sin conexión con los datos." : `No se pudieron leer los datos (${nube.error}).`}
          </p>
        )}
      </div>
      {typeof nube === "object" && "error" in nube && <button type="button" class="boton" onClick={leer}>Reintentar</button>}
      <p class="aviso error" role="alert" hidden={!error}>{error}</p>
      <button type="button" class="boton secundario" disabled={saliendo} onClick={alSalir}>{saliendo ? "Cerrando…" : "Cerrar sesión"}</button>
      <GuiaInstalacion />
    </Marco>
  );
}
