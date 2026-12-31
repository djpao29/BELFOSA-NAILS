/**
 * BELFOSA NAILS PWA v1.2.0
 * - Autenticación REAL con Google mediante Firebase Authentication (ventana emergente; Safari bloquea la redirección)
 * - Sincronización real en tiempo real con Firebase Firestore (aislada por usuario en /users/{uid}/...)
 * - Separación estricta de registros reales vs demostración (isDemo)
 * - Respaldo y restauración JSON portable 1:1 con Android BackupManager.kt
 */

import { auth, db } from "./src/firebase.ts";
import { icono } from "./src/iconos.ts";
import * as R from "./src/reglas.ts";
import { entrar, salir } from "./src/sesion.ts";
import { entradaPermitida, mensajeDeEntrada, DIRECCION_PRINCIPAL } from "./src/entorno.ts";
import { browserLocalPersistence, onAuthStateChanged, setPersistence } from "firebase/auth";
import {
  collection,
  deleteDoc,
  doc,
  onSnapshot,
  serverTimestamp,
  setDoc,
  updateDoc,
  waitForPendingWrites,
  writeBatch
} from "firebase/firestore";

const APP_VERSION = "1.2.0";

const THEME_STORAGE_KEY = "belfosa_theme";
function applyTheme(mode) {
  const dark = mode === "dark";
  document.querySelector('meta[name="theme-color"]')?.setAttribute("content", dark ? "#000000" : "#FFFCFA");
  document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
  try { localStorage.setItem(THEME_STORAGE_KEY, dark ? "dark" : "light"); } catch (_) {}
  return dark;
}
const initialDark = (() => {
  try { return localStorage.getItem(THEME_STORAGE_KEY) === "dark"; } catch (_) { return false; }
})();
applyTheme(initialDark ? "dark" : "light");

const state = {
  user: null,
  darkTheme: initialDark,
  tab: "inicio",
  clients: [],
  services: [],
  appointments: [],
  timeBlocks: [],
  settings: {
    businessName: "BELFOSA NAILS",
    currencyLabel: "Pesos (RD$)",
    pinCode: "2026",
    openHour: 9,
    openMinute: 0,
    closeHour: 19,
    closeMinute: 0,
    lunchStartHour: 13,
    lunchStartMinute: 0,
    lunchEndHour: 14,
    lunchEndMinute: 0,
    bufferMinutes: 15,
    workingDaysCsv: "1,2,3,4,5,6",
    notificationsEnabled: true,
    lastBackupLabel: "Sin respaldos aún"
  },
  unsubscribers: [],
  deferredInstallPrompt: null,
  searchClient: "",
  pila: [],
  modoAgenda: "dia",
  verArchivadas: false,
  fecha: currentIsoDate(),
  mes: currentIsoDate().slice(0, 7),
  ajustesListos: false,
  ajustesExisten: false,
  errorDeCarga: false,
  desbloqueado: false
};

// --- Detección de plataforma ---
const ua = navigator.userAgent || "";
const isIos = /iPhone|iPad|iPod/i.test(ua) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
const isSafari = /Safari/i.test(ua) && !/CriOS|FxiOS|EdgiOS|OPiOS/i.test(ua);
const isStandalone = window.navigator.standalone === true || window.matchMedia("(display-mode: standalone)").matches;

// --- Referencias DOM ---
const authView = document.getElementById("auth-view");
const lockView = document.getElementById("lock-view");
const appView = document.getElementById("app-view");
const statusBadge = document.getElementById("status-badge");
const authErrorBox = document.getElementById("auth-error");
const googleBtn = document.getElementById("google-signin-btn");
const googleBtnLabel = document.getElementById("google-signin-label");
const installBtn = document.getElementById("install-btn");
const iosGuide = document.getElementById("ios-guide");
const iosGuideTitle = document.getElementById("ios-guide-title");
const iosGuideSteps = document.getElementById("ios-guide-steps");
const mainContent = document.getElementById("main-content");
const modalRoot = document.getElementById("modal-root");
const toastEl = document.getElementById("toast");

let toastTimer = null;
function showToast(msg) {
  if (!toastEl) return;
  toastEl.textContent = msg;
  toastEl.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toastEl.classList.add("hidden"), 3200);
}

function showAuthError(msg) {
  if (!authErrorBox) return;
  if (!msg) {
    authErrorBox.classList.add("hidden");
    authErrorBox.textContent = "";
    return;
  }
  authErrorBox.textContent = msg;
  authErrorBox.classList.remove("hidden");
}

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function formatRD(amount) {
  const n = Number(amount || 0);
  return `RD$ ${n.toLocaleString("es-DO")}`;
}

function currentIsoDate() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function updateNetworkStatus() {
  statusBadge?.classList.toggle("hidden", navigator.onLine);
  if (state.user) renderApp();
}

function updateInstallGuidance() {
  if (!iosGuide) return;
  if (isIos && !isStandalone) {
    iosGuide.classList.remove("hidden");
    if (!isSafari && iosGuideTitle && iosGuideSteps) {
      iosGuideTitle.textContent = "Abre en Safari para instalar en iPhone";
      iosGuideSteps.innerHTML =
        "<li>Copia esta URL HTTPS y ábrela en <strong>Safari</strong>.</li>" +
        "<li>Toca <strong>Compartir</strong> (cuadro con flecha <strong>↑</strong>).</li>" +
        "<li>Elige <strong>Añadir a pantalla de inicio</strong> → <strong>Añadir</strong>.</li>";
    }
  } else {
    iosGuide.classList.add("hidden");
  }
}

// --- Service Worker & Almacenamiento persistente ---
if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("./sw.js").catch((err) => console.warn("[sin conexión]", err));
}

if (navigator.storage?.persist) {
  navigator.storage.persisted()
    .then((p) => p || navigator.storage.persist())
    .catch(() => false);
}

window.addEventListener("online", updateNetworkStatus);
window.addEventListener("offline", updateNetworkStatus);
window.addEventListener("beforeinstallprompt", (e) => {
  e.preventDefault();
  state.deferredInstallPrompt = e;
  if (!isStandalone && installBtn) {
    installBtn.classList.remove("hidden");
  }
});
window.addEventListener("appinstalled", () => {
  state.deferredInstallPrompt = null;
  installBtn?.classList.add("hidden");
  iosGuide?.classList.add("hidden");
  showToast("BELFOSA NAILS instalada correctamente.");
});
installBtn?.addEventListener("click", async () => {
  if (!state.deferredInstallPrompt) return;
  state.deferredInstallPrompt.prompt();
  await state.deferredInstallPrompt.userChoice;
  state.deferredInstallPrompt = null;
  installBtn.classList.add("hidden");
});

document.querySelectorAll("[data-icono]").forEach((el) => el.insertAdjacentHTML("afterbegin", icono(el.dataset.icono)));

// --- Inicialización de Auth persistente ---
setPersistence(auth, browserLocalPersistence).catch(() => {
  // Fallback silencioso si el navegador restringe almacenamiento
});

googleBtn?.addEventListener("click", async () => {
  if (!entradaPermitida(location.hostname)) {
    showAuthError("La app se usa desde su dirección principal: " + DIRECCION_PRINCIPAL);
    return;
  }
  showAuthError("");
  googleBtn.disabled = true;
  if (googleBtnLabel) googleBtnLabel.textContent = "Conectando con Google...";

  try {
    // Quien acaba de entrar con Google ya demostró quién es: no se le pide el PIN (y sirve si lo olvidó).
    state.desbloqueado = true;
    await entrar();
  } catch (err) {
    showAuthError(mensajeDeEntrada(err?.code ?? "desconocido"));
  } finally {
    googleBtn.disabled = false;
    if (googleBtnLabel) googleBtnLabel.textContent = "Continuar con Google";
  }
});

function clearSubscriptions() {
  state.unsubscribers.forEach((fn) => {
    try { fn(); } catch { /* noop */ }
  });
  state.unsubscribers = [];
}

function attachUserListeners(uid) {
  clearSubscriptions();

  const onSubError = (label) => (err) => {
    console.error(`[Firestore ${label}]`, err);
    state.errorDeCarga = true;
    renderApp();
  };

  state.unsubscribers.push(
    onSnapshot(collection(db, `users/${uid}/clients`), (snap) => {
      state.clients = snap.docs
        .map((d) => ({ docId: d.id, ...d.data() }))
        .sort((a, b) => String(a.name || "").localeCompare(String(b.name || ""), "es"));
      renderApp();
    }, onSubError("clients")),

    onSnapshot(collection(db, `users/${uid}/services`), (snap) => {
      state.services = snap.docs
        .map((d) => ({ docId: d.id, ...d.data() }))
        .sort((a, b) => String(a.name || "").localeCompare(String(b.name || ""), "es"));
      renderApp();
    }, onSubError("services")),

    onSnapshot(collection(db, `users/${uid}/appointments`), (snap) => {
      state.appointments = snap.docs
        .map((d) => ({ docId: d.id, ...d.data() }))
        .sort((a, b) => `${a.dateIso} ${String(a.startHour).padStart(2, "0")}:${String(a.startMinute).padStart(2, "0")}`
          .localeCompare(`${b.dateIso} ${String(b.startHour).padStart(2, "0")}:${String(b.startMinute).padStart(2, "0")}`));
      renderApp();
    }, onSubError("appointments")),

    onSnapshot(collection(db, `users/${uid}/timeBlocks`), (snap) => {
      state.timeBlocks = snap.docs.map((d) => ({ docId: d.id, ...d.data() }));
      renderApp();
    }, onSubError("timeBlocks")),

    onSnapshot(doc(db, `users/${uid}/settings/salon`), (snap) => {
      state.ajustesExisten = snap.exists();
      state.ajustesListos = true;
      if (snap.exists()) state.settings = { ...state.settings, ...snap.data() };
      renderApp();
    }, onSubError("settings"))
  );
}

onAuthStateChanged(auth, (user) => {
  state.user = user;
  if (user) {
    showAuthError("");
    authView?.classList.add("hidden");
    appView?.classList.remove("hidden");
    attachUserListeners(user.uid);
    renderApp();
  } else {
    clearSubscriptions();
    state.clients = [];
    state.services = [];
    state.appointments = [];
    state.timeBlocks = [];
    appView?.classList.add("hidden");
    authView?.classList.remove("hidden");
  }
  updateNetworkStatus();
});

// --- Cómputos reales vs demo ---
function getSummary() {
  const realClients = state.clients.filter((c) => !c.isDemo);
  const realServices = state.services.filter((s) => !s.isDemo);
  const realAppointments = state.appointments.filter((a) => !a.isDemo);
  const demoClients = state.clients.filter((c) => !!c.isDemo);
  const demoServices = state.services.filter((s) => !!s.isDemo);
  const demoAppointments = state.appointments.filter((a) => !!a.isDemo);
  const demoBlocks = state.timeBlocks.filter((b) => !!b.isDemo);
  const today = currentIsoDate();
  const todayReal = realAppointments.filter((a) => a.dateIso === today && a.status !== "CANCELADA");
  const paidRealTotal = realAppointments
    .filter((a) => a.status !== "CANCELADA" && a.paymentStatus === "PAGADO")
    .reduce((sum, a) => sum + Number(a.price || 0), 0);
  const todayIncome = todayReal
    .filter((a) => a.paymentStatus === "PAGADO")
    .reduce((sum, a) => sum + Number(a.price || 0), 0);

  return {
    realClients,
    realServices,
    realAppointments,
    demoTotal: demoClients.length + demoServices.length + demoAppointments.length + demoBlocks.length,
    demoCounts: {
      clients: demoClients.length,
      services: demoServices.length,
      appointments: demoAppointments.length,
      timeBlocks: demoBlocks.length
    },
    todayReal,
    paidRealTotal,
    todayIncome
  };
}

function demoBannerHtml(summary) {
  if (summary.demoTotal === 0) return "";
  return `
    <div class="demo-banner">
      <span><strong>Ejemplo de demostración activo:</strong> No se incluye en ingresos ni estadísticas reales.</span>
      <button type="button" class="btn-danger" data-action="open-demo-cleanup">Eliminar</button>
    </div>
  `;
}

// --- Renderizado de vistas ---
const PIN_ABIERTO = R.PIN_DE_FABRICA;
const porId = (lista, id) => lista.find((x) => Number(x.localId) === Number(id));
const clientaDe = (a) => porId(state.clients, a.clientId);
const servicioDe = (a) => porId(state.services, a.serviceId);
const inicioDe = (a) => Number(a.startHour) * 60 + Number(a.startMinute);
const demoPill = (x) => (x.isDemo ? `<span class="demo-pill">DEMO</span>` : "");
const boton = (accion, texto, { id = "", clase = "btn-secondary", extra = "" } = {}) =>
  `<button type="button" class="${clase}" data-action="${accion}" data-id="${escapeHtml(id)}" ${extra}>${texto}</button>`;
const estadoPill = (s) => `<span class="status-pill ${{ PENDIENTE: "pending", CANCELADA: "err" }[s] || ""}">${escapeHtml(R.ESTADOS[s] || s)}</span>`;
const pagoTexto = (a) => (a.paymentStatus === "PAGADO" ? `Pagado · ${R.METODOS[a.paymentMethod] || "Efectivo"}` : "Pendiente de cobro");

function renderApp() {
  if (!state.user || !mainContent) return;
  const pidePin = state.ajustesListos && !state.desbloqueado && state.settings.pinCode !== PIN_ABIERTO;
  lockView?.classList.toggle("hidden", !pidePin);
  appView?.classList.toggle("hidden", pidePin);
  if (pidePin) {
    document.getElementById("lock-business").textContent = state.settings.businessName;
    mainContent.innerHTML = "";
    closeModal();
    return;
  }
  if (!state.ajustesListos) {
    mainContent.innerHTML = `<div class="empty-state"><h3>${state.errorDeCarga ? "No se pudieron cargar tus datos" : "Cargando tu agenda…"}</h3>${state.errorDeCarga ? "<p>Revisa la conexión y vuelve a abrir la app.</p>" : ""}</div>`;
    return;
  }
  document.querySelectorAll(".nav-btn").forEach((btn) => {
    const activa = btn.dataset.tab === state.tab;
    btn.classList.toggle("active", activa);
    if (activa) btn.setAttribute("aria-current", "page"); else btn.removeAttribute("aria-current");
  });
  const vista = state.pila.at(-1);
  if (vista) {
    mainContent.innerHTML = `<header class="view-head">${botonIcono("back", "volver", "Volver")}<h1>${vistas[vista.nombre].titulo}</h1>${vistas[vista.nombre].extra?.(vista.id) || "<span></span>"}</header>${vistas[vista.nombre].html(vista.id)}`;
    return;
  }
  pestanas[state.tab]();
}

function abrirVista(nombre, id) {
  state.pila.push({ nombre, id });
  renderApp();
  window.scrollTo(0, 0);
}

function vacio(titulo, texto, accion = "", dibujo = "libre") {
  return `<div class="empty-state"><span class="empty-icon">${icono(dibujo, 26)}</span><h3>${titulo}</h3><p>${texto}</p>${accion}</div>`;
}
const botonIcono = (accion, dibujo, nombre, { id = "", clase = "" } = {}) =>
  `<button type="button" class="icon-btn ${clase}" data-action="${accion}" data-id="${escapeHtml(id)}" aria-label="${escapeHtml(nombre)}" title="${escapeHtml(nombre)}">${icono(dibujo)}</button>`;
const conIcono = (dibujo, texto) => `${icono(dibujo, 18)}<span>${texto}</span>`;
const botonTema = () => botonIcono("toggle-theme", state.darkTheme ? "sol" : "luna", state.darkTheme ? "Cambiar a modo claro" : "Cambiar a modo negro");
const pildoraRed = () => (state.errorDeCarga
  ? `<span class="sync-pill offline">${icono("sinred", 14)}Error al sincronizar</span>`
  : navigator.onLine ? `<span class="sync-pill">${icono("nube", 14)}En línea</span>` : `<span class="sync-pill offline">${icono("sinred", 14)}Sin conexión</span>`);
const cabecera = (titulo, texto, botones = "") => `<header class="page-head"><div><h1>${titulo}</h1><p>${texto}</p>${navigator.onLine && !state.errorDeCarga ? "" : pildoraRed()}</div><div class="head-actions">${botones}${botonTema()}</div></header>`;
const iniciales = (nombre) => String(nombre || "").trim().split(/\s+/).slice(0, 2).map((x) => [...x][0]?.toUpperCase() || "").join("") || "BN";
const avatar = (c, clase = "") => `<span class="avatar ${clase}" aria-hidden="true">${escapeHtml(iniciales(c?.name))}</span>`;
const botonWhatsApp = (a) => botonIcono("whatsapp-reminder", "mensaje", "Enviar recordatorio por WhatsApp", { id: a.docId, clase: "wa" });

const pestanas = {
  inicio() {
    const summary = getSummary();
    const hoy = currentIsoDate();
    const citas = summary.todayReal;
    const ahora = new Date().getHours() * 60 + new Date().getMinutes();
    const pendientes = citas.filter((a) => a.status !== "COMPLETADA");
    const proxima = pendientes.find((a) => inicioDe(a) + a.durationMinutes > ahora) || pendientes[0];
    mainContent.innerHTML = `
      <header class="page-head">
        <div><div class="date-line"><span>${escapeHtml(R.fechaLarga(hoy))}</span>${pildoraRed()}</div>
        <h1 class="brand">${escapeHtml(state.settings.businessName)}</h1></div>
        <div class="head-actions">${botonTema()}${botonIcono("open-settings", "ajustes", "Configuración del salón")}</div>
      </header>
      ${demoBannerHtml(summary)}
      <button type="button" class="cta" data-action="new-appointment">
        <span class="cta-icon">${icono("sumar", 22)}</span><span><strong>Nueva cita</strong><small>Agendar horario para hoy</small></span>${icono("flecha", 22)}
      </button>
      ${proxima ? `
        <section class="next">
          <div class="row-between"><h2>Próxima cita</h2><div class="btn-row">${estadoPill(proxima.status)}${botonWhatsApp(proxima)}</div></div>
          <button type="button" class="next-main" data-action="open-appointment" data-id="${escapeHtml(proxima.docId)}">
            <span><strong>${escapeHtml(clientaDe(proxima)?.name || "Clienta")}</strong><small>${escapeHtml(servicioDe(proxima)?.name || "Servicio")} · ${proxima.durationMinutes} min</small></span>
            <span class="next-time"><strong>${R.hora12(inicioDe(proxima))}</strong><small>Ver detalles</small></span>
          </button>
        </section>` : ""}
      <div class="metrics">
        ${metrica("libre", "ok", R.lineaDelDia(state, hoy).filter((t) => t.tipo === "libre").length, "Horarios libres")}
        ${metrica("listo", "", citas.filter((a) => ["CONFIRMADA", "COMPLETADA"].includes(a.status)).length, "Confirmadas")}
        ${metrica("dinero", "gold", formatRD(summary.todayIncome), "Cobrado hoy", "compact")}
      </div>
      <div class="section-header"><h2>Agenda de hoy</h2><button type="button" class="link-btn" data-tab="agenda">Ver agenda</button></div>
      ${citas.length === 0
        ? vacio("No tienes citas programadas", "Tu agenda para hoy está libre. Agenda tu primera cita cuando estés lista.", boton("new-appointment", "Agendar cita", { clase: "btn-primary" }))
        : citas.map(filaDeHoy).join("")}`;
  },

  agenda() {
    const f = state.fecha;
    const hoy = currentIsoDate();
    const modo = (id, texto) => `<button type="button" data-action="agenda-mode" data-id="${id}" aria-pressed="${state.modoAgenda === id}">${texto}</button>`;
    mainContent.innerHTML = `
      ${cabecera("Agenda", "Control de horarios y citas", `${botonIcono("open-calendar", "bloqueo", "Bloquear horarios")}${botonIcono("new-appointment", "sumar", "Nueva cita", { clase: "solid" })}`)}
      ${demoBannerHtml(getSummary())}
      <div class="segmented" role="group" aria-label="Vista de la agenda">${modo("dia", "Día")}${modo("semana", "Semana")}<button type="button" data-action="open-calendar">Mes</button></div>
      <section class="week">
        <div class="week-head">${botonIcono("shift-day", "izq", "Semana anterior", { id: -7 })}
          <strong>${R.nombreDelMes(f.slice(0, 7))}</strong>
          ${botonIcono("shift-day", "der", "Semana siguiente", { id: 7 })}</div>
        <div class="week-strip">${R.semanaDe(f).map((d) => diaHtml(d, d === f, d === hoy)).join("")}</div>
      </section>
      <div class="section-header"><h2>${state.modoAgenda === "dia" ? escapeHtml(R.fechaLarga(f)) : "Esta semana"}</h2>${f === hoy ? "" : `<button type="button" class="link-btn" data-action="pick-day" data-id="${hoy}">Ir a hoy</button>`}</div>
      ${state.modoAgenda === "dia" ? `
        <div class="legend"><span class="l-ok">Disponible</span><span class="l-busy">Ocupado</span><span class="l-wait">Pendiente</span><span class="l-off">No laboral</span></div>
        <div class="timeline">${R.lineaDelDia(state, f).map(tramoHtml).join("")}</div>`
      : R.semanaDe(f).map((d) => {
        const citas = R.citasDelDia(d, state);
        const cierre = state.timeBlocks.find((b) => b.fullDay && b.dateIso === d)?.reason || (R.esLaborable(d, state.settings) ? "" : "No laboral");
        return `<section class="week-day ${cierre ? "closed" : ""} ${d === f ? "on" : ""}">
          <button type="button" class="row-between" data-action="open-day" data-id="${d}"><strong>${R.fechaCorta(d)}</strong><small>${escapeHtml(cierre || (citas.length ? `${citas.length} cita${citas.length === 1 ? "" : "s"}` : "Libre"))}</small></button>
          ${citas.map((a) => `<button type="button" class="week-appt" data-action="open-appointment" data-id="${escapeHtml(a.docId)}"><span>${R.hora12(inicioDe(a))} · ${escapeHtml(clientaDe(a)?.name || "Clienta")}</span>${demoPill(a)}${estadoPill(a.status)}</button>`).join("")}
        </section>`;
      }).join("")}`;
  },

  clientas() {
    const query = state.searchClient.trim().toLowerCase();
    const digitos = query.replace(/\D/g, "");
    const coincide = (c) => !query || String(c.name).toLowerCase().includes(query) || String(c.phone).toLowerCase().includes(query)
      || (digitos && String(c.phone).replace(/\D/g, "").includes(digitos));
    const grupo = (archivadas) => state.clients.filter((c) => Boolean(c.archived) === archivadas);
    const activas = grupo(false);
    const archivadas = grupo(true);
    const lista = (state.verArchivadas ? archivadas : activas).filter(coincide);
    const reales = activas.filter((c) => !c.isDemo).length;
    const fila = (c) => {
      const h = R.resumenDeClienta(c, state.appointments).historial.filter((a) => !a.isDemo && a.status !== "CANCELADA");
      const hoy = currentIsoDate();
      const ultima = h.find((a) => a.dateIso <= hoy);
      return `<button type="button" class="list-item list-btn" data-action="open-client" data-id="${escapeHtml(c.docId)}">
        ${avatar(c)}<span class="grow"><span class="item-title">${escapeHtml(c.name)} ${demoPill(c)}</span>
        <span class="item-meta">${escapeHtml(c.phone || "Sin teléfono")}</span>
        <span class="item-meta small">${ultima ? `Última visita: ${R.fechaCorta(ultima.dateIso)}` : "Sin visitas"} · ${h.length} cita${h.length === 1 ? "" : "s"}</span></span>${icono("der", 18)}</button>`;
    };
    const chip = (id, texto) => `<button type="button" class="filter-chip" data-action="show-archived" data-id="${id}" aria-pressed="${state.verArchivadas === Boolean(id)}">${texto}</button>`;
    mainContent.innerHTML = `
      ${cabecera("Clientas", `${reales} activa${reales === 1 ? "" : "s"}${archivadas.length ? ` · ${archivadas.length} archivada${archivadas.length === 1 ? "" : "s"}` : ""}`)}
      <label class="search">${icono("buscar")}<input id="client-search-input" type="search" aria-label="Buscar clienta" placeholder="Buscar por nombre o teléfono..." value="${escapeHtml(state.searchClient)}"></label>
      <div class="chips">${chip("", `Activas (${activas.length})`)}${chip("1", `Archivadas (${archivadas.length})`)}</div>
      ${lista.map(fila).join("") || (query ? vacio("Sin coincidencias", "No encontramos clientas con ese criterio de búsqueda.", "", "clientas")
        : state.verArchivadas ? vacio("Sin clientas archivadas", "Las clientas con historial que archives aparecerán aquí sin perder sus citas ni pagos.", "", "archivo")
          : vacio("Todavía no tienes clientas registradas", "Registra tu primera clienta para guardar su contacto, preferencias e historial.", "", "clientas"))}
      <button type="button" class="fab" data-action="new-client">${conIcono("nueva", "Nueva clienta")}</button>`;
    document.getElementById("client-search-input").addEventListener("input", (e) => {
      const cursor = e.target.selectionStart;
      state.searchClient = e.target.value;
      renderApp();
      const campo = document.getElementById("client-search-input");
      campo.focus();
      campo.setSelectionRange(cursor, cursor);
    });
  },

  servicios() {
    mainContent.innerHTML = `
      ${cabecera("Servicios", "Catálogo y tarifas del salón", boton("new-service", conIcono("sumar", "Agregar"), { clase: "btn-primary small" }))}
      ${state.services.length === 0
        ? vacio("Todavía no has registrado servicios", "Crea tu catálogo de servicios para empezar a agendar citas.", boton("new-service", "Agregar primer servicio", { clase: "btn-primary" }), "servicios")
        : state.services.map((s) => {
          const foto = { manicura: "manicura", pedicura: "pedicura", acrilicas: "acrilicas", polygel: "acrilicas" }[s.imageKey];
          return `<div class="list-item ${foto ? "" : "low"}">
            ${foto ? `<img class="thumb" src="./img/${foto}.webp" alt="" width="80" height="80">` : ""}
            <div class="grow"><div class="item-title">${escapeHtml(s.name)} ${demoPill(s)}</div>
            <div class="item-meta">${escapeHtml(s.durationMinutes)} min · ${escapeHtml(formatRD(s.price))}</div>
            <div class="service-foot"><span class="status-pill ${s.active ? "" : "off"}">${s.active ? "Activo" : "Inactivo"}</span></div></div>
            <div class="icon-pair">${botonIcono("edit-service", "editar", `Editar ${s.name}`, { id: s.docId })}${s.active ? botonIcono("delete-service", "borrar", `Eliminar ${s.name}`, { id: s.docId, clase: "danger" }) : ""}</div>
          </div>`;
        }).join("")}`;
  },

  mas() {
    const activas = state.appointments.filter((a) => !a.isDemo && a.status !== "CANCELADA");
    const suma = (xs) => xs.reduce((t, a) => t + Number(a.price || 0), 0);
    const pagadas = activas.filter((a) => a.paymentStatus === "PAGADO");
    const cobrado = suma(pagadas);
    const recientes = [...pagadas].sort((a, b) => b.dateIso.localeCompare(a.dateIso) || inicioDe(b) - inicioDe(a)).slice(0, 5);
    mainContent.innerHTML = `
      ${cabecera("Ingresos y más", "Resumen financiero y gestión del estudio")}
      <section class="total"><h2>Total cobrado</h2><strong>${escapeHtml(formatRD(cobrado))}</strong>
        <div><span>Hoy: ${escapeHtml(formatRD(getSummary().todayIncome))}</span><span>Por cobrar: ${escapeHtml(formatRD(suma(activas) - cobrado))}</span></div></section>
      <div class="kpi-grid">
        ${kpi("Ticket promedio", formatRD(activas.length ? Math.trunc(suma(activas) / activas.length) : 0))}
        ${kpi("Citas activas", activas.length)}
        ${kpi("Completadas", activas.filter((a) => a.status === "COMPLETADA").length)}
        ${kpi("Clientas activas", state.clients.filter((c) => !c.isDemo && !c.archived).length)}
      </div>
      ${renderStatsChartsHtml(new Map(state.services.map((s) => [Number(s.localId), s])))}
      <div class="card"><div class="item-title" style="margin-bottom:10px">Métodos de pago</div>
        ${Object.entries(R.METODOS).map(([clave, nombre]) => {
          const monto = suma(pagadas.filter((a) => a.paymentMethod === clave));
          return `<div style="margin-bottom:10px"><div class="row-between item-meta"><span>${nombre}</span><span>${escapeHtml(formatRD(monto))}</span></div>
            <div class="bar"><div style="width:${cobrado ? Math.round((monto / cobrado) * 100) : 0}%"></div></div></div>`;
        }).join("")}
      </div>
      <div class="section-header sub"><h2>Administración</h2></div>
      ${filaMenu("open-settings", "ajustes", "Configuración del salón", "Nombre, horarios, días laborables, PIN y respaldos")}
      ${filaMenu("open-calendar", "bloqueo", "Calendario y bloqueos", "Días feriados, almuerzos y pausas")}
      ${filaMenu("toggle-theme", state.darkTheme ? "sol" : "luna", "Apariencia", state.darkTheme ? "Modo negro activado · toca para cambiar a claro" : "Modo claro activado · toca para cambiar a negro")}
      ${filaMenu("lock", "candado", "Bloquear estudio", "Volver a la pantalla de acceso con PIN")}
      <div class="section-header sub"><h2>Cobros recientes</h2></div>
      ${recientes.length ? recientes.map(renderAppointmentRow).join("") : vacio("No hay pagos registrados", "Cuando registres el cobro de una cita real aparecerá aquí.")}`;
  }
};

const kpi = (nombre, valor) => `<div class="card"><div class="kpi-label">${nombre}</div><div class="kpi-value">${escapeHtml(valor)}</div></div>`;
const filaMenu = (accion, dibujo, titulo, texto) => `<button type="button" class="list-item list-btn" data-action="${accion}"><span class="round">${icono(dibujo)}</span><span class="grow"><span class="item-title">${titulo}</span><span class="item-meta">${texto}</span></span>${icono("der", 18)}</button>`;
const metrica = (dibujo, color, valor, nombre, clase = "") => `<div class="metric ${color} ${clase}">${icono(dibujo)}<span><strong>${escapeHtml(valor)}</strong><small>${nombre}</small></span></div>`;
const dato = (nombre, valor) => `<div class="row-between fact"><span class="item-meta">${nombre}</span><strong>${escapeHtml(valor)}</strong></div>`;

function diaHtml(iso, elegido, esHoy, fuera = false) {
  const citas = R.citasDelDia(iso, state).filter((a) => !a.isDemo).length;
  const cerrado = !R.esLaborable(iso, state.settings) || state.timeBlocks.some((b) => b.fullDay && b.dateIso === iso);
  const nota = [citas ? `${citas} cita${citas === 1 ? "" : "s"}` : "", cerrado ? "cerrado" : ""].filter(Boolean).join(", ");
  return `<button type="button" class="day ${elegido ? "on" : ""} ${esHoy ? "today" : ""} ${cerrado ? "closed" : ""} ${fuera ? "out" : ""}" data-action="pick-day" data-id="${iso}" aria-pressed="${elegido}" aria-label="${escapeHtml(R.fechaLarga(iso))}${nota ? `, ${nota}` : ""}">
    <small>${"LMXJVSD"[R.diaDeSemana(iso) - 1]}</small>${Number(iso.slice(8))}<i class="${citas ? "has" : ""}"></i></button>`;
}

const vistas = {
  cita: {
    titulo: "Detalles de cita",
    extra: (id) => (state.appointments.some((x) => x.docId === id) ? botonIcono("edit-appointment", "editar", "Editar cita", { id }) : ""),
    html(id) {
      const a = state.appointments.find((x) => x.docId === id);
      if (!a) return vacio("Cita no encontrada", "Puede que se haya eliminado en otro dispositivo.");
      const c = clientaDe(a);
      const cancelada = a.status === "CANCELADA";
      const op = (accion, texto, clase) => boton(accion, texto, { id, clase });
      return `
        <div class="card">
          <div class="person">${avatar(c)}<div class="grow"><div class="person-name">${escapeHtml(c?.name || "Clienta")}</div>
          <div class="item-meta">${escapeHtml(c?.phone || "Sin teléfono")}</div></div>${demoPill(a)}${estadoPill(a.status)}</div>
          <div class="divider"></div>
          ${dato("Servicio", servicioDe(a)?.name || "Servicio")}
          ${dato("Fecha", R.fechaCorta(a.dateIso))}
          ${dato("Hora", R.rango12(inicioDe(a), inicioDe(a) + a.durationMinutes))}
          ${dato("Duración", `${a.durationMinutes} minutos`)}
          ${dato("Total", formatRD(a.price))}
          ${dato("Pago", pagoTexto(a))}
          <div class="divider"></div>
          <div class="item-meta">Observaciones</div>
          <p class="notes">${escapeHtml(a.notes || "Sin observaciones para esta cita.")}</p>
        </div>
        <div class="action-grid">
          ${a.paymentStatus !== "PAGADO" && !cancelada ? op("pay", conIcono("dinero", "Registrar pago"), "btn-primary wide") : ""}
          ${cancelada ? "" : op("whatsapp-reminder", conIcono("mensaje", "Enviar recordatorio por WhatsApp"), "btn-ok wide")}
          ${a.status === "PENDIENTE" ? op("confirm-appointment", "Confirmar") : ""}
          ${["PENDIENTE", "CONFIRMADA"].includes(a.status) ? op("complete-appointment", "Completar") : ""}
          ${cancelada ? op("edit-appointment", "Reprogramar") : ""}
          ${op("receipt", conIcono("recibo", "Ver comprobante"))}
          ${a.isDemo ? op("delete-appointment", "Quitar demo", "btn-danger") : cancelada ? "" : op("delete-appointment", "Cancelar cita", "btn-danger")}
        </div>`;
    }
  },

  clienta: {
    titulo: "Perfil de clienta",
    extra: (id) => (state.clients.some((x) => x.docId === id) ? botonIcono("edit-client", "editar", "Editar clienta", { id }) : ""),
    html(id) {
      const c = state.clients.find((x) => x.docId === id);
      if (!c) return vacio("Clienta no encontrada", "Puede que se haya eliminado en otro dispositivo.");
      const r = R.resumenDeClienta(c, state.appointments);
      const reales = r.historial.filter((a) => !a.isDemo).length;
      return `
        <div class="card card-low person">${avatar(c, "big")}<div class="grow">
          <div class="person-name">${escapeHtml(c.name)} ${demoPill(c)} ${c.archived ? `<span class="status-pill off">Archivada</span>` : ""}</div>
          <div class="item-meta">${escapeHtml(c.phone || "Sin teléfono registrado")}</div>
          ${c.memberSince ? `<div class="item-meta small">Clienta desde ${escapeHtml(c.memberSince)}</div>` : ""}</div></div>
        <div class="kpi-grid pair">${kpi("Total gastado", formatRD(r.gastado))}${kpi("Citas realizadas", `${r.visitas} visita${r.visitas === 1 ? "" : "s"}`)}</div>
        <div class="card">
          ${r.servicios.length ? `<div class="tags">${r.servicios.map((s) => `<span>${escapeHtml(porId(state.services, s)?.name || "Servicio")}</span>`).join("")}</div>` : ""}
          <div class="item-title">Observaciones y preferencias</div>
          <p class="notes">${escapeHtml(c.notes || "Sin observaciones registradas.")}</p>
        </div>
        <div class="action-grid">
          ${c.archived ? boton("restore-client", "Reactivar clienta", { id, clase: "btn-primary wide" })
            : boton("new-appointment", "Reservar nueva cita", { clase: "btn-primary wide", extra: `data-clienta="${c.localId}"` })}
          ${c.archived ? "" : boton("delete-client", reales ? "Archivar clienta" : "Eliminar clienta", { id, clase: "btn-danger wide" })}
        </div>
        <div class="section-header sub"><h2>Historial de citas y pagos</h2></div>
        ${r.historial.length ? r.historial.map(renderAppointmentRow).join("") : vacio("Sin historial aún", `Agenda la primera visita de ${escapeHtml(c.name)}.`)}`;
    }
  },

  calendario: {
    titulo: "Calendario y bloqueos",
    html() {
      const hoy = currentIsoDate();
      const bloqueos = state.timeBlocks.filter((b) => b.dateIso === state.fecha)
        .sort((a, b) => inicioDe(a) - inicioDe(b));
      return `
        <section class="week"><div class="week-head">
          ${botonIcono("shift-month", "izq", "Mes anterior", { id: -1 })}
          <strong>${R.nombreDelMes(state.mes)}</strong>
          ${botonIcono("shift-month", "der", "Mes siguiente", { id: 1 })}
        </div>
        <div class="month-grid">${R.cuadriculaDelMes(state.mes).map((d) => diaHtml(d, d === state.fecha, d === hoy, !d.startsWith(state.mes))).join("")}</div></section>
        <div class="section-header sub"><h2>${escapeHtml(R.fechaLarga(state.fecha))}</h2></div>
        <div class="action-grid">${boton("new-block", "Bloquear horario", { clase: "btn-primary" })}${boton("open-day", "Ver agenda")}</div>
        ${bloqueos.length ? bloqueos.map((b) => `
          <div class="list-item"><div><div class="item-title">${escapeHtml(b.reason)} ${demoPill(b)}</div>
          <div class="item-meta">${b.fullDay ? "Todo el día" : R.rango12(inicioDe(b), b.endHour * 60 + b.endMinute)}</div></div>
          ${boton("delete-block", "Quitar", { id: b.docId, clase: "btn-danger" })}</div>`).join("")
          : `<p class="item-meta" style="margin-top:12px">Sin bloqueos este día.</p>`}`;
    }
  },

  ajustes: {
    titulo: "Configuración",
    html() {
      const s = state.settings;
      const summary = getSummary();
      const dias = s.workingDaysCsv.split(",").map((n) => ["Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"][n - 1]).filter(Boolean).join(", ");
      return `
        <div class="card"><div class="row-between"><div><div class="item-title">Nombre del negocio</div><div class="item-meta">${escapeHtml(s.businessName)}</div></div>${boton("edit-name", "Cambiar")}</div></div>
        <div class="card">
          <div class="row-between"><div class="item-title">Horario de atención</div>${boton("edit-hours", "Cambiar")}</div>
          ${dato("Apertura", R.hora12(s.openHour * 60 + s.openMinute))}
          ${dato("Cierre", R.hora12(s.closeHour * 60 + s.closeMinute))}
          ${dato("Días laborables", dias)}
          <div class="item-meta">Para el almuerzo u otras pausas, crea un bloqueo en el calendario.</div>
        </div>
        <div class="card"><div class="row-between"><div><div class="item-title">PIN de acceso</div>
          <div class="item-meta">${s.pinCode === PIN_ABIERTO ? "Sin proteger: elige un PIN propio para que la app lo pida al abrir." : "Activo: se pide al abrir la app."}</div></div>${boton("edit-pin", "Cambiar")}</div></div>
        <div class="card">
          <div class="item-title">Respaldo (JSON)</div>
          <div class="item-meta" style="margin-bottom:10px">El mismo archivo sirve en Android y en iPhone. Incluye datos de clientas y tu PIN: guárdalo en un lugar seguro.</div>
          <div class="btn-row">${boton("export-json", "Exportar")}${boton("import-json", "Restaurar")}</div>
        </div>
        <div class="card">
          <div class="item-title">Registros reales</div>
          <div class="item-meta">${summary.realClients.length} clienta(s) · ${summary.realServices.length} servicio(s) · ${summary.realAppointments.length} cita(s)</div>
          ${summary.demoTotal > 0 ? `<div class="divider"></div><div class="item-meta" style="margin-bottom:10px">Hay ${summary.demoTotal} registro(s) de demostración.</div>${boton("open-demo-cleanup", "Eliminar datos de demostración", { clase: "btn-danger" })}` : ""}
        </div>
        <div class="card card-low"><div class="row-between"><div style="min-width:0"><div class="item-title">Cuenta conectada</div>
          <div class="item-meta" style="overflow-wrap:anywhere">${escapeHtml(state.user.email || state.user.displayName || "")}</div>
          <div class="item-meta">PWA v${APP_VERSION}</div></div>${boton("sign-out", "Cerrar sesión", { clase: "btn-danger" })}</div></div>`;
    }
  }
};

function renderStatsChartsHtml(serviceById) {
  const realActive = state.appointments.filter((a) => !a.isDemo && a.status !== "CANCELADA");
  const monthsEs = ["Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"];
  const now = new Date();
  let endYear = now.getFullYear();
  let endMonth = now.getMonth();
  realActive.forEach((a) => {
    const parts = String(a.dateIso || "").split("-");
    const y = parseInt(parts[0], 10);
    const m = parseInt(parts[1], 10) - 1;
    if (y > 2000 && m >= 0 && m <= 11 && (y * 12 + m) > (endYear * 12 + endMonth)) {
      endYear = y;
      endMonth = m;
    }
  });
  const monthPoints = [];
  for (let i = 5; i >= 0; i--) {
    const d = new Date(endYear, endMonth - i, 1);
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
    const items = realActive.filter((a) => String(a.dateIso || "").startsWith(key));
    const paid = items.filter((a) => a.paymentStatus === "PAGADO").reduce((acc, x) => acc + Number(x.price || 0), 0);
    monthPoints.push({ key, label: monthsEs[d.getMonth()], paid, count: items.length });
  }
  const maxPaid = Math.max(1, ...monthPoints.map((p) => p.paid));
  const totalPaid = monthPoints.reduce((acc, p) => acc + p.paid, 0);
  const barsSvg = monthPoints.map((p, idx) => {
    const barH = p.paid > 0 ? Math.max(6, Math.round((p.paid / maxPaid) * 90)) : 2;
    const x = 14 + idx * 52;
    const y = 100 - barH;
    const fill = p.paid > 0 ? "var(--primary)" : "var(--border)";
    return `
      <g>
        <rect x="${x}" y="${y}" width="32" height="${barH}" rx="6" fill="${fill}"></rect>
        <text x="${x + 16}" y="118" text-anchor="middle" font-size="11" fill="var(--muted)">${p.label}</text>
      </g>
    `;
  }).join("");

  const svcMap = new Map();
  realActive.forEach((a) => {
    const sid = Number(a.serviceId);
    const prev = svcMap.get(sid) || { count: 0, revenue: 0 };
    svcMap.set(sid, { count: prev.count + 1, revenue: prev.revenue + Number(a.price || 0) });
  });
  const topServices = Array.from(svcMap.entries())
    .map(([sid, info]) => ({
      name: serviceById.get(sid)?.name || "Servicio",
      count: info.count,
      revenue: info.revenue
    }))
    .sort((a, b) => (b.count - a.count) || (b.revenue - a.revenue))
    .slice(0, 5);
  const maxCount = Math.max(1, ...topServices.map((s) => s.count));
  const palette = ["var(--primary)", "#3B7A5E", "#C5A46D", "#8F7340", "#E8BFC7"];

  return `
    <div class="card">
      <div class="item-title">Ingresos mensuales</div>
      <div class="item-meta" style="margin-bottom:8px">Últimos 6 meses cobrados · ${escapeHtml(formatRD(totalPaid))}</div>
      <svg viewBox="0 0 326 126" style="width:100%;height:auto;display:block" role="img" aria-label="Gráfico de ingresos mensuales">
        <line x1="0" y1="100" x2="326" y2="100" stroke="var(--border)" stroke-width="1"></line>
        <line x1="0" y1="55" x2="326" y2="55" stroke="var(--border)" stroke-dasharray="4 4" stroke-width="1"></line>
        ${barsSvg}
      </svg>
    </div>
    <div class="card">
      <div class="item-title">Servicios más populares</div>
      <div class="item-meta" style="margin-bottom:8px">Ranking por citas reales reservadas</div>
      ${topServices.length === 0 ? `<div class="item-meta">Agenda citas reales para visualizar el ranking.</div>` : topServices.map((s, idx) => `
        <div style="margin-bottom:10px">
          <div style="display:flex;justify-content:space-between;font-size:13px;margin-bottom:4px">
            <span>${idx + 1}. ${escapeHtml(s.name)}</span>
            <span style="color:var(--muted)">${s.count} cita${s.count === 1 ? "" : "s"} · ${escapeHtml(formatRD(s.revenue))}</span>
          </div>
          <div style="height:8px;background:var(--rosa-claro);border-radius:999px;overflow:hidden">
            <div style="height:100%;width:${Math.max(8, Math.round((s.count / maxCount) * 100))}%;background:${palette[idx] || "#76565D"};border-radius:999px"></div>
          </div>
        </div>
      `).join("")}
    </div>
  `;
}

function normalizeWhatsAppPhone(rawPhone) {
  let digits = String(rawPhone || "").replace(/\D+/g, "");
  if (digits.startsWith("00")) digits = digits.slice(2);
  if (digits.length < 7) return null;
  if (digits.length === 10) digits = "1" + digits;
  return digits;
}

function buildWhatsAppReminderUrl(appt, client, service, businessName) {
  const normalized = normalizeWhatsAppPhone(client?.phone);
  if (!normalized) return null;
  const brand = String(businessName || "BELFOSA NAILS").trim() || "BELFOSA NAILS";
  const clientName = String(client?.name || "clienta").trim() || "clienta";
  const serviceName = String(service?.name || "Servicio reservado").trim() || "Servicio reservado";
  const statusLabel = R.ESTADOS[appt.status] || "Confirmada";
  const timeRange = R.rango12(inicioDe(appt), inicioDe(appt) + Number(appt.durationMinutes || 60));
  const lines = [
    `Hola ${clientName} ✨`,
    "",
    `Te recordamos tu cita en *${brand}*:`,
    "",
    `• *Servicio:* ${serviceName}`,
    `• *Fecha:* ${R.fechaCorta(appt.dateIso)}`,
    `• *Hora:* ${timeRange}`,
    `• *Duración:* ${appt.durationMinutes} min`,
    `• *Estado:* ${statusLabel}`,
    `• *Total:* ${formatRD(appt.price)}`
  ];
  const notes = String(appt.notes || "").trim();
  if (notes) lines.push(`• *Notas:* ${notes}`);
  lines.push("", "Por favor avísanos si necesitas confirmar o reprogramar. ¡Te esperamos!");
  return `https://wa.me/${normalized}?text=${encodeURIComponent(lines.join("\n"))}`;
}

function renderAppointmentRow(a) {
  return `<button type="button" class="list-item list-btn" data-action="open-appointment" data-id="${escapeHtml(a.docId)}">
    <span class="grow">
      <span class="item-title">${escapeHtml(servicioDe(a)?.name || "Servicio")} ${demoPill(a)}</span>
      <span class="item-meta">${escapeHtml(clientaDe(a)?.name || "Clienta")} · ${escapeHtml(R.fechaCorta(a.dateIso))} · ${R.hora12(inicioDe(a))}</span>
      <span class="item-meta small">${pagoTexto(a)}</span>
    </span><span class="end"><strong>${escapeHtml(formatRD(a.price))}</strong>${estadoPill(a.status)}</span></button>`;
}

function filaDeHoy(a) {
  const [hora, sufijo] = R.hora12(inicioDe(a)).split(/ (.*)/);
  return `<div class="list-item"><button type="button" class="row-main" data-action="open-appointment" data-id="${escapeHtml(a.docId)}">
    <span class="time-box"><strong>${hora}</strong><small>${sufijo}</small></span>
    <span class="grow"><span class="item-title">${escapeHtml(clientaDe(a)?.name || "Clienta")}</span><span class="item-meta">${escapeHtml(servicioDe(a)?.name || "Servicio")}</span>${estadoPill(a.status)}</span></button>
    ${botonWhatsApp(a)}</div>`;
}

function tramoHtml(t) {
  const caja = t.tipo === "libre"
    ? `<button type="button" class="slot free" data-action="new-appointment" data-hora="${R.hora24(t.desde)}"><span class="grow"><strong>Horario disponible</strong><small>${R.rango12(t.desde, t.hasta)}</small></span><span class="reserve">Reservar</span></button>`
    : t.tipo === "cerrado"
      ? `<div class="slot off"><span class="grow">${escapeHtml(t.motivo)}</span><small>${R.hora24(t.desde)} – ${R.hora24(t.hasta)}</small></div>`
      : `<div class="slot ${t.cita.status === "PENDIENTE" ? "wait" : "busy"}"><button type="button" class="row-main" data-action="open-appointment" data-id="${escapeHtml(t.cita.docId)}">
          <span class="grow"><strong>${escapeHtml(clientaDe(t.cita)?.name || "Clienta")} ${demoPill(t.cita)}</strong><span>${escapeHtml(servicioDe(t.cita)?.name || "Servicio")}</span><small>${R.rango12(t.desde, t.hasta)}</small>
          <span class="slot-pill">${t.cita.status === "CONFIRMADA" ? "Ocupado" : R.ESTADOS[t.cita.status]}</span></span></button>${botonWhatsApp(t.cita)}</div>`;
  return `<div class="tl-row"><time>${R.hora24(t.desde)}</time>${caja}</div>`;
}

// --- Escritura ---
const ruta = (coleccion, id) => doc(db, `users/${state.user.uid}/${coleccion}/${id}`);

/** No espera al servidor: sin conexión, Firestore guarda en el teléfono y sube el cambio después. */
function guardar(escribir, mensaje) {
  escribir().catch((err) => {
    console.error("[guardar]", err);
    showToast("No se pudo guardar el último cambio. Revísalo e inténtalo otra vez.");
  });
  showToast(navigator.onLine ? mensaje : `${mensaje} Se subirá al volver la conexión.`);
}
const crear = (coleccion, datos, mensaje) => {
  const localId = R.nuevoId();
  guardar(() => setDoc(ruta(coleccion, localId), {
    ...datos, userId: state.user.uid, localId, isDemo: false, createdAt: serverTimestamp(), updatedAt: serverTimestamp()
  }), mensaje);
  // Disponible al momento para la pantalla que sigue; el aviso de Firestore lo reemplaza enseguida.
  state[coleccion].push({ ...datos, docId: String(localId), localId, isDemo: false });
  return localId;
};
const cambiar = (coleccion, id, datos, mensaje) =>
  guardar(() => updateDoc(ruta(coleccion, id), { ...datos, updatedAt: serverTimestamp() }), mensaje);
const borrar = (coleccion, id, mensaje) => guardar(() => deleteDoc(ruta(coleccion, id)), mensaje);

function ajustesNuevos(cambios) {
  const { createdAt, updatedAt, userId, ...actuales } = state.settings;
  return { ...actuales, ...cambios, userId: state.user.uid, createdAt: serverTimestamp(), updatedAt: serverTimestamp() };
}
function guardarAjustes(cambios, mensaje) {
  if (state.ajustesExisten) cambiar("settings", "salon", cambios, mensaje);
  else guardar(() => setDoc(ruta("settings", "salon"), ajustesNuevos(cambios)), mensaje);
}

// --- Modales ---
let focoAnterior = null;
function closeModal() {
  if (!modalRoot?.innerHTML) return;
  modalRoot.innerHTML = "";
  if (focoAnterior?.isConnected) focoAnterior.focus();
  focoAnterior = null;
}

function openModal(html) {
  if (!modalRoot) return;
  if (!modalRoot.innerHTML) focoAnterior = document.activeElement;
  modalRoot.innerHTML = `<div class="modal-backdrop" data-action="close-modal"><div class="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title" tabindex="-1">${html.replace("<h3>", '<h3 id="modal-title">')}</div></div>`;
  modalRoot.querySelector(".modal").focus();
}
document.addEventListener("keydown", (e) => { if (e.key === "Escape") closeModal(); });

const campo = (nombre, control) => `<label class="field"><span>${nombre}</span>${control}</label>`;
const botones = (texto) => `<div class="modal-actions">${boton("close-modal", "Cancelar")}<button type="submit" class="btn-primary" style="width:auto">${texto}</button></div>`;
/** alEnviar recibe los campos; si devuelve false, la ventana sigue abierta. */
function formulario(id, titulo, campos, textoGuardar, alEnviar) {
  openModal(`<h3>${titulo}</h3><form id="${id}" class="form-grid">${campos}${botones(textoGuardar)}</form>`);
  const form = document.getElementById(id);
  form.addEventListener("submit", (e) => {
    e.preventDefault();
    if (!state.user) return;
    const fd = new FormData(form);
    const t = (k) => String(fd.get(k) ?? "").trim();
    if (alEnviar(t, fd) !== false && document.getElementById(id) === form) closeModal();
  });
  return form;
}

function openClientModal(existing = null, alCrear = null) {
  formulario("client-form", existing ? "Editar clienta" : "Nueva clienta", `
    ${campo("Nombre completo *", `<input name="name" required maxlength="120" autocomplete="off" value="${escapeHtml(existing?.name || "")}">`)}
    ${campo("Teléfono", `<input name="phone" type="tel" maxlength="40" autocomplete="off" value="${escapeHtml(existing?.phone || "")}">`)}
    ${campo("Observaciones", `<textarea name="notes" rows="3" maxlength="1000">${escapeHtml(existing?.notes || "")}</textarea>`)}`, "Guardar", (t) => {
    const datos = { name: t("name"), phone: t("phone"), notes: t("notes") };
    if (!datos.name) { showToast("Escribe el nombre de la clienta."); return false; }
    if (existing) return cambiar("clients", existing.docId, datos, "Clienta actualizada.");
    const nueva = crear("clients", {
      ...datos, memberSince: new Intl.DateTimeFormat("es-DO", { month: "short", year: "numeric" }).format(new Date()),
      avatarUrl: "", baseVisitsCount: 0, baseTotalSpent: 0, archived: false
    }, "Clienta guardada.");
    alCrear?.(nueva);
  });
}

function openServiceModal(existing = null) {
  formulario("service-form", existing ? "Editar servicio" : "Nuevo servicio", `
    ${campo("Nombre del servicio *", `<input name="name" required maxlength="120" placeholder="Ej. Manicura semipermanente" value="${escapeHtml(existing?.name || "")}">`)}
    <div class="field-row">
      ${campo("Duración (min)", `<input name="durationMinutes" type="number" inputmode="numeric" min="5" max="600" value="${existing?.durationMinutes ?? 60}" required>`)}
      ${campo("Precio (RD$)", `<input name="price" type="number" inputmode="numeric" min="0" max="10000000" value="${existing?.price ?? 1200}" required>`)}
    </div>
    ${existing ? `<label class="check"><input name="active" type="checkbox" ${existing.active ? "checked" : ""}> Disponible para nuevas citas</label>` : ""}`, "Guardar", (t, fd) => {
    const datos = { name: t("name"), durationMinutes: Number(t("durationMinutes")), price: Number(t("price")) };
    if (!datos.name) { showToast("Escribe el nombre del servicio."); return false; }
    if (existing) cambiar("services", existing.docId, { ...datos, active: fd.has("active") }, "Servicio actualizado.");
    else crear("services", { ...datos, active: true, imageKey: "" }, "Servicio agregado.");
  });
}

/** previa: datos ya escritos (hora elegida en la agenda, clienta recién creada…). */
function openAppointmentModal(existing = null, previa = {}) {
  const v = {
    clientId: existing?.clientId ?? "", serviceId: existing?.serviceId ?? "", dateIso: existing?.dateIso ?? state.fecha,
    time: existing ? R.hora24(inicioDe(existing)) : "", status: existing && existing.status !== "CANCELADA" ? existing.status : "CONFIRMADA",
    notes: existing?.notes ?? "", ...previa
  };
  const clientas = state.clients.filter((c) => !c.archived || Number(c.localId) === Number(v.clientId));
  const servicios = state.services.filter((s) => s.active || Number(s.localId) === Number(v.serviceId));
  if (servicios.length === 0) {
    openModal(`<h3>Falta un servicio</h3><p class="notes">Registra al menos un servicio antes de agendar una cita.</p>
      <div class="modal-actions">${boton("close-modal", "Cancelar")}${boton("new-service", "Agregar servicio", { clase: "btn-primary", extra: 'style="width:auto"' })}</div>`);
    return;
  }
  const opciones = (lista, elegido, texto) => lista.map((x) => `<option value="${x.localId}" ${Number(x.localId) === Number(elegido) ? "selected" : ""}>${escapeHtml(texto(x))}${x.isDemo ? " (DEMO)" : ""}</option>`).join("");
  const duracionYPrecio = (serviceId) => {
    // Una cita ya guardada conserva lo acordado mientras no cambie de servicio.
    const base = existing && Number(existing.serviceId) === serviceId ? existing : porId(state.services, serviceId);
    return { durationMinutes: Number(base?.durationMinutes || 60), price: Number(base?.price || 0) };
  };
  const leer = () => {
    const fd = new FormData(form);
    const serviceId = Number(fd.get("serviceId"));
    const datos = { clientId: Number(fd.get("clientId")), serviceId, dateIso: String(fd.get("dateIso")), status: String(fd.get("status")), notes: String(fd.get("notes")).trim(), ...duracionYPrecio(serviceId) };
    const inicio = R.leerHora(String(fd.get("time")));
    const validacion = datos.status === "CANCELADA" && inicio !== null && datos.dateIso
      ? { valido: true, autorizable: false, mensaje: "La cita se guardará como cancelada y no ocupará el horario." }
      : R.validarHorario(state, datos.dateIso, inicio, datos.durationMinutes, existing ? Number(existing.localId) : undefined, fd.has("autorizar"));
    return { datos, inicio, validacion };
  };

  const form = formulario("appt-form", existing ? "Editar cita" : "Nueva cita", `
    ${campo("Clienta", `<select name="clientId" required><option value="">Selecciona una clienta</option>${opciones(clientas, v.clientId, (c) => c.name)}</select>`)}
    <button type="button" class="link-btn" id="appt-new-client">+ Agregar nueva clienta</button>
    ${campo("Servicio", `<select name="serviceId" required>${opciones(servicios, v.serviceId, (s) => `${s.name} · ${s.durationMinutes} min · ${formatRD(s.price)}`)}</select>`)}
    <div class="field-row">
      ${campo("Fecha", `<input name="dateIso" type="date" value="${escapeHtml(v.dateIso)}" required>`)}
      ${campo("Hora", `<input name="time" type="time" value="${escapeHtml(v.time)}" required>`)}
    </div>
    <div class="chips" id="appt-slots" role="group" aria-label="Horarios sugeridos"></div>
    <div id="appt-check" class="check-msg" role="status"></div>
    <label class="check hidden" id="appt-override"><input name="autorizar" type="checkbox" ${v.autorizar ? "checked" : ""}> Autorizar este horario especial</label>
    ${campo("Estado de la cita", `<select name="status">${Object.entries(R.ESTADOS).map(([k, n]) => `<option value="${k}" ${k === v.status ? "selected" : ""}>${n}</option>`).join("")}</select>`)}
    ${campo("Observaciones", `<textarea name="notes" rows="2" maxlength="1000">${escapeHtml(v.notes)}</textarea>`)}`,
  existing ? "Guardar cambios" : "Guardar cita", () => {
    const { datos, inicio, validacion } = leer();
    if (!datos.clientId) { showToast("Selecciona una clienta."); return false; }
    if (!validacion.valido) { showToast(validacion.mensaje); return false; }
    const cita = { ...datos, startHour: Math.floor(inicio / 60), startMinute: inicio % 60 };
    state.fecha = datos.dateIso;
    if (existing) cambiar("appointments", existing.docId, cita, "Cita actualizada.");
    else {
      const id = crear("appointments", { ...cita, paymentStatus: "PENDIENTE", paymentMethod: "EFECTIVO" }, `Cita guardada (${R.ESTADOS[cita.status].toLowerCase()}).`);
      abrirVista("cita", String(id));
    }
  });

  const actualizar = () => {
    const { datos, inicio, validacion } = leer();
    document.getElementById("appt-slots").innerHTML = datos.dateIso ? R.horasSugeridas(state, datos.dateIso, datos.durationMinutes, existing ? Number(existing.localId) : undefined)
      .map((h) => `<button type="button" class="slot-chip ${h.inicio === inicio ? "on" : ""}" data-hora="${R.hora24(h.inicio)}" aria-pressed="${h.inicio === inicio}" ${h.libre ? "" : "disabled"}>${R.hora12(h.inicio)}</button>`).join("") : "";
    const aviso = document.getElementById("appt-check");
    aviso.textContent = inicio === null ? "Elige una hora sugerida o escribe otra." : validacion.mensaje;
    aviso.classList.toggle("bad", inicio !== null && !validacion.valido);
    document.getElementById("appt-override").classList.toggle("hidden", !validacion.autorizable);
  };
  form.addEventListener("input", (e) => {
    // Una autorización vale solo para la fecha, hora y servicio que se autorizó.
    if (["dateIso", "time", "serviceId"].includes(e.target.name)) form.elements.autorizar.checked = false;
    actualizar();
  });
  form.addEventListener("click", (e) => {
    const chip = e.target.closest(".slot-chip");
    if (!chip) return;
    form.elements.time.value = chip.dataset.hora;
    form.elements.autorizar.checked = false;
    actualizar();
  });
  document.getElementById("appt-new-client").addEventListener("click", () => {
    const borrador = Object.fromEntries(new FormData(form));
    openClientModal(null, (id) => openAppointmentModal(existing, { ...borrador, clientId: id }));
  });
  actualizar();
}

function openPaymentModal(a) {
  formulario("pay-form", "Registrar pago", `
    <p class="notes">Monto total: <strong>${escapeHtml(formatRD(a.price))}</strong></p>
    <fieldset class="options"><legend>Método de pago</legend>
      ${Object.entries(R.METODOS).map(([k, n]) => `<label class="check"><input type="radio" name="metodo" value="${k}" ${k === "EFECTIVO" ? "checked" : ""}> ${n}</label>`).join("")}
    </fieldset>`, "Confirmar cobro", (t) => {
    const metodo = t("metodo");
    cambiar("appointments", a.docId, {
      paymentStatus: "PAGADO", paymentMethod: metodo, ...(a.status === "PENDIENTE" ? { status: "COMPLETADA" } : {})
    }, `Pago registrado (${R.METODOS[metodo]}).`);
  });
}

function openBlockModal() {
  const dia = state.fecha;
  const form = formulario("block-form", "Bloquear horario", `
    <p class="notes">${escapeHtml(R.fechaLarga(dia))}</p>
    <label class="check"><input name="todo" type="checkbox"> Todo el día (feriado o cerrado)</label>
    <div class="field-row" id="block-hours">
      ${campo("Desde", `<input name="desde" type="time" value="13:00">`)}
      ${campo("Hasta", `<input name="hasta" type="time" value="14:00">`)}
    </div>
    ${campo("Motivo", `<input name="motivo" maxlength="200" placeholder="Ej. Almuerzo, capacitación o feriado">`)}`, "Guardar bloqueo", (t, fd) => {
    const fullDay = fd.has("todo");
    const desde = fullDay ? 0 : R.leerHora(t("desde"));
    const hasta = fullDay ? 1439 : R.leerHora(t("hasta"));
    if (desde === null || hasta === null || hasta <= desde) { showToast("La hora final debe ser después de la inicial."); return false; }
    const citas = R.citasDelDia(dia, state).filter((a) => !a.isDemo && inicioDe(a) < hasta && inicioDe(a) + a.durationMinutes > desde).length;
    if (citas && !confirm(`Ya hay ${citas} cita(s) en ese horario. El bloqueo no las cancela. ¿Guardarlo de todos modos?`)) return false;
    crear("timeBlocks", {
      dateIso: dia, startHour: Math.floor(desde / 60), startMinute: desde % 60, endHour: Math.floor(hasta / 60), endMinute: hasta % 60,
      reason: t("motivo") || "Horario bloqueado", fullDay
    }, "Bloqueo guardado.");
  });
  form.elements.todo.addEventListener("change", (e) => document.getElementById("block-hours").classList.toggle("hidden", e.target.checked));
}

function openHoursModal() {
  const s = state.settings;
  const activos = s.workingDaysCsv.split(",");
  formulario("hours-form", "Horario de atención", `
    <div class="field-row">
      ${campo("Apertura", `<input name="abre" type="time" required value="${R.hora24(s.openHour * 60 + s.openMinute)}">`)}
      ${campo("Cierre", `<input name="cierra" type="time" required value="${R.hora24(s.closeHour * 60 + s.closeMinute)}">`)}
    </div>
    <fieldset class="options"><legend>Días laborables</legend>
      ${["Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"].map((d, i) => `<label class="check"><input type="checkbox" name="dia" value="${i + 1}" ${activos.includes(String(i + 1)) ? "checked" : ""}> ${d}</label>`).join("")}
    </fieldset>`, "Guardar", (t, fd) => {
    const abre = R.leerHora(t("abre"));
    const cierra = R.leerHora(t("cierra"));
    const dias = fd.getAll("dia");
    if (abre === null || cierra === null || cierra <= abre) { showToast("El cierre debe ser después de la apertura."); return false; }
    if (!dias.length) { showToast("Elige al menos un día laborable."); return false; }
    guardarAjustes({ openHour: Math.floor(abre / 60), openMinute: abre % 60, closeHour: Math.floor(cierra / 60), closeMinute: cierra % 60, workingDaysCsv: dias.join(",") }, "Horario actualizado.");
  });
}

function openPinModal() {
  formulario("pin-form", "Cambiar PIN", `
    <p class="notes">La app lo pedirá cada vez que se abra, aquí y en Android. Si lo olvidas, cierra sesión y vuelve a entrar con Google.</p>
    ${campo("Nuevo PIN (4 a 6 dígitos)", `<input name="pin" type="text" inputmode="numeric" pattern="[0-9]{4,6}" maxlength="6" autocomplete="off" required>`)}`, "Guardar", (t) => {
    if (t("pin") === PIN_ABIERTO) { showToast("Ese es el PIN de fábrica. Elige otro."); return false; }
    state.desbloqueado = true;
    guardarAjustes({ pinCode: t("pin") }, "PIN actualizado.");
  });
}

function openNameModal() {
  formulario("name-form", "Nombre del negocio", campo("Se muestra en el inicio y en los comprobantes", `<input name="nombre" required maxlength="100" value="${escapeHtml(state.settings.businessName)}">`), "Guardar", (t) => {
    if (!t("nombre")) { showToast("El nombre no puede estar vacío."); return false; }
    guardarAjustes({ businessName: t("nombre") }, "Nombre del negocio actualizado.");
  });
}

function openReceiptModal(a) {
  openModal(`<h3>Comprobante</h3><pre class="receipt">${escapeHtml(comprobanteDe(a))}</pre>
    <div class="modal-actions">${boton("close-modal", "Cerrar")}${boton("share-receipt", "Compartir", { id: a.docId, clase: "btn-primary", extra: 'style="width:auto"' })}</div>`);
}
const comprobanteDe = (a) => R.textoComprobante(state.settings.businessName, clientaDe(a), servicioDe(a)?.name || "Servicio", a, formatRD(a.price));

// --- Respaldos ---
/** Devuelve false si la persona cancela en la hoja de compartir del iPhone. */
async function descargarRespaldo() {
  const nombre = `belfosa-nails-respaldo-${currentIsoDate()}.json`;
  const archivo = new File([JSON.stringify(R.crearRespaldo(state), null, 2)], nombre, { type: "application/json" });
  if (isIos && navigator.canShare?.({ files: [archivo] })) {
    try {
      await navigator.share({ files: [archivo] });
      return true;
    } catch (err) {
      if (err?.name === "AbortError") return false;
    }
  }
  const url = URL.createObjectURL(archivo);
  const a = document.createElement("a");
  a.href = url;
  a.download = nombre;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 60000);
  return true;
}

let respaldoLeido = null;
function elegirRespaldo() {
  const input = document.createElement("input");
  input.type = "file";
  input.accept = "application/json,.json";
  input.addEventListener("change", async () => {
    const archivo = input.files?.[0];
    if (!archivo) return;
    try {
      respaldoLeido = R.leerRespaldo(await archivo.text());
    } catch (err) {
      showToast(err instanceof SyntaxError ? "El archivo no es un respaldo válido." : err.message);
      return;
    }
    const r = respaldoLeido;
    openModal(`<h3>Restaurar respaldo</h3>
      <p class="notes">El archivo trae <strong>${r.clients.length}</strong> clienta(s), <strong>${r.services.length}</strong> servicio(s), <strong>${r.appointments.length}</strong> cita(s) y <strong>${r.timeBlocks.length}</strong> bloqueo(s).</p>
      <p class="notes">Los registros con el mismo número se reemplazan, y los bloqueos y la configuración pasan a ser los del archivo. Las demás clientas, servicios y citas se conservan. Antes se guarda una copia de lo que tienes ahora.</p>
      <div class="modal-actions">${boton("close-modal", "Cancelar")}${boton("confirm-import", "Guardar copia y restaurar", { clase: "btn-danger" })}</div>`);
  });
  input.click();
}

async function restaurarRespaldo() {
  const r = respaldoLeido;
  if (!r || !(await descargarRespaldo())) return;
  respaldoLeido = null;
  const ops = [];
  for (const col of ["clients", "services", "appointments", "timeBlocks"]) {
    const actuales = new Map(state[col].map((x) => [Number(x.localId), x.docId]));
    for (const { localId, ...datos } of r[col]) {
      const docId = actuales.get(localId);
      ops.push(docId
        ? (b) => b.update(ruta(col, docId), { ...datos, updatedAt: serverTimestamp() })
        : (b) => b.set(ruta(col, localId), { ...datos, localId, userId: state.user.uid, createdAt: serverTimestamp(), updatedAt: serverTimestamp() }));
    }
    if (col === "timeBlocks") {
      const nuevos = new Set(r[col].map((x) => x.localId));
      state[col].filter((x) => !nuevos.has(Number(x.localId))).forEach((x) => ops.push((b) => b.delete(ruta(col, x.docId))));
    }
  }
  if (r.settings) {
    state.desbloqueado = true;
    ops.push(state.ajustesExisten
      ? (b) => b.update(ruta("settings", "salon"), { ...r.settings, updatedAt: serverTimestamp() })
      : (b) => b.set(ruta("settings", "salon"), ajustesNuevos(r.settings)));
  }
  closeModal();
  // shortcut: Firestore admite 500 cambios por lote; un respaldo mayor se sube en varios y, si uno falla, basta repetir la restauración.
  guardar(() => Promise.all(Array.from({ length: Math.ceil(ops.length / 450) }, (_, i) => {
    const lote = writeBatch(db);
    ops.slice(i * 450, (i + 1) * 450).forEach((op) => op(lote));
    return lote.commit();
  })), `Respaldo restaurado (${ops.length} cambios).`);
}

// --- Delegación global de eventos ---
const buscar = (coleccion, id) => state[coleccion].find((x) => x.docId === id);

const acciones = {
  back() { state.pila.pop(); renderApp(); window.scrollTo(0, 0); },
  "toggle-theme"() { state.darkTheme = applyTheme(state.darkTheme ? "light" : "dark"); renderApp(); },
  lock() {
    if (state.settings.pinCode === PIN_ABIERTO) { showToast("Primero elige un PIN propio."); openPinModal(); return; }
    state.desbloqueado = false;
    renderApp();
    document.getElementById("lock-pin").focus();
  },

  "open-client": (id) => abrirVista("clienta", id),
  "open-appointment": (id) => abrirVista("cita", id),
  "open-settings": () => abrirVista("ajustes"),
  "open-calendar"() { state.mes = state.fecha.slice(0, 7); abrirVista("calendario"); },
  "open-day"(id) { state.pila = []; state.tab = "agenda"; state.modoAgenda = "dia"; if (id) state.fecha = id; renderApp(); window.scrollTo(0, 0); },
  "pick-day"(id) { state.fecha = id; state.mes = id.slice(0, 7); renderApp(); },
  "agenda-mode"(id) { state.modoAgenda = id; renderApp(); },
  "show-archived"(id) { state.verArchivadas = Boolean(id); renderApp(); },
  "shift-day"(id) { state.fecha = R.sumarDias(state.fecha, Number(id)); renderApp(); },
  "shift-month"(id) { state.mes = R.sumarMeses(state.mes, Number(id)); renderApp(); },

  "new-client": () => openClientModal(),
  "edit-client"(id) { const c = buscar("clients", id); if (c) openClientModal(c); },
  "restore-client": (id) => cambiar("clients", id, { archived: false }, "Clienta reactivada."),
  "delete-client"(id) {
    const c = buscar("clients", id);
    if (!c) return;
    const citas = state.appointments.filter((a) => !a.isDemo && Number(a.clientId) === Number(c.localId)).length;
    if (citas) {
      if (confirm(`¿Archivar a "${c.name}"? Se conservan sus ${citas} cita(s) y pagos.`)) cambiar("clients", id, { archived: true }, "Clienta archivada.");
    } else if (confirm(`¿Eliminar a "${c.name}"? No se puede deshacer.`)) {
      state.pila = [];
      borrar("clients", id, "Clienta eliminada.");
    }
  },

  "new-service": () => openServiceModal(),
  "edit-service"(id) { const s = buscar("services", id); if (s) openServiceModal(s); },
  "delete-service"(id) {
    const s = buscar("services", id);
    if (!s) return;
    const citas = state.appointments.filter((a) => !a.isDemo && Number(a.serviceId) === Number(s.localId)).length;
    if (citas) {
      if (confirm(`"${s.name}" tiene ${citas} cita(s), así que se desactivará en lugar de borrarse. ¿Continuar?`)) cambiar("services", id, { active: false }, "Servicio desactivado.");
    } else if (confirm(`¿Eliminar el servicio "${s.name}"? No se puede deshacer.`)) borrar("services", id, "Servicio eliminado.");
  },

  "new-appointment"(_id, el) {
    const { hora, clienta } = el.dataset;
    openAppointmentModal(null, { ...(hora ? { time: hora } : {}), ...(clienta ? { clientId: clienta } : {}), ...(state.tab === "agenda" ? {} : { dateIso: currentIsoDate() }) });
  },
  "edit-appointment"(id) { const a = buscar("appointments", id); if (a) openAppointmentModal(a); },
  "confirm-appointment": (id) => cambiar("appointments", id, { status: "CONFIRMADA" }, "Cita confirmada."),
  "complete-appointment": (id) => cambiar("appointments", id, { status: "COMPLETADA" }, "Cita completada."),
  "delete-appointment"(id) {
    const a = buscar("appointments", id);
    if (!a) return;
    if (a.isDemo) {
      if (confirm("¿Eliminar esta cita de demostración?")) { state.pila.pop(); borrar("appointments", id, "Cita de demostración eliminada."); }
    } else if (confirm(`¿Cancelar la cita de ${clientaDe(a)?.name || "esta clienta"}? El horario quedará libre.`)) {
      cambiar("appointments", id, { status: "CANCELADA" }, "Cita cancelada.");
    }
  },
  pay(id) { const a = buscar("appointments", id); if (a) openPaymentModal(a); },
  receipt(id) { const a = buscar("appointments", id); if (a) openReceiptModal(a); },
  async "share-receipt"(id) {
    const a = buscar("appointments", id);
    if (!a) return;
    const text = comprobanteDe(a);
    if (navigator.share) {
      try { await navigator.share({ text }); } catch (err) { if (err?.name !== "AbortError") throw err; }
    } else {
      await navigator.clipboard.writeText(text);
      showToast("Comprobante copiado.");
    }
  },
  "whatsapp-reminder"(id) {
    const a = buscar("appointments", id);
    if (!a) return;
    const url = buildWhatsAppReminderUrl(a, clientaDe(a), servicioDe(a), state.settings.businessName);
    if (url) window.open(url, "_blank", "noopener,noreferrer");
    else showToast("Agrega un teléfono válido a la clienta para enviarle el recordatorio.");
  },

  "new-block": () => openBlockModal(),
  "delete-block"(id) {
    const b = buscar("timeBlocks", id);
    if (b && confirm(`¿Quitar el bloqueo "${b.reason}"?`)) borrar("timeBlocks", id, "Bloqueo eliminado.");
  },

  "edit-name": () => openNameModal(),
  "edit-hours": () => openHoursModal(),
  "edit-pin": () => openPinModal(),
  async "export-json"() { if (await descargarRespaldo()) showToast("Respaldo guardado."); },
  "import-json": () => elegirRespaldo(),
  "confirm-import": () => restaurarRespaldo(),
  "open-demo-cleanup"() {
    const s = getSummary();
    openModal(`<h3>Eliminar datos de demostración</h3>
      <p class="notes">Se guardará un respaldo antes de eliminar <strong>${s.demoTotal}</strong> registro(s) de demostración.
      Tus <strong>${s.realClients.length}</strong> clienta(s), <strong>${s.realServices.length}</strong> servicio(s) y <strong>${s.realAppointments.length}</strong> cita(s) reales permanecerán intactos.</p>
      <div class="modal-actions">${boton("close-modal", "Cancelar")}${boton("confirm-demo-cleanup", "Respaldar y eliminar", { clase: "btn-danger" })}</div>`);
  },
  async "confirm-demo-cleanup"() {
    if (!(await descargarRespaldo())) return;
    const reales = state.appointments.filter((a) => !a.isDemo);
    const enUso = { clients: new Set(reales.map((a) => Number(a.clientId))), services: new Set(reales.map((a) => Number(a.serviceId))) };
    const lote = writeBatch(db);
    for (const col of ["appointments", "timeBlocks", "clients", "services"]) {
      state[col].filter((x) => x.isDemo && !enUso[col]?.has(Number(x.localId))).forEach((x) => lote.delete(ruta(col, x.docId)));
    }
    closeModal();
    guardar(() => lote.commit(), "Registros de demostración eliminados.");
  },

  async "sign-out"() {
    if (!confirm("¿Deseas cerrar sesión en este dispositivo? Tus datos están protegidos en la nube.")) return;
    showToast("Subiendo cambios pendientes…");
    const subido = await Promise.race([waitForPendingWrites(db).then(() => true), new Promise((ok) => setTimeout(ok, 4000, false))]);
    if (!subido && !confirm("Hay cambios que todavía no se han subido y se PERDERÁN si cierras sesión ahora. ¿Cerrar de todos modos?")) return;
    try {
      clearSubscriptions();
      await salir();
    } catch {
      showToast("No se pudieron borrar los datos de este dispositivo. Cierra las otras pestañas de Belfosa Nails y vuelve a intentarlo.");
    }
  }
};

document.addEventListener("click", async (e) => {
  const tabBtn = e.target.closest("[data-tab]");
  if (tabBtn) {
    state.tab = tabBtn.dataset.tab;
    state.pila = [];
    renderApp();
    window.scrollTo(0, 0);
    return;
  }
  const el = e.target.closest("[data-action]");
  if (!el || !state.user) return;
  if (el.dataset.action === "close-modal") {
    if (!el.classList.contains("modal-backdrop") || e.target === el) closeModal();
    return;
  }
  try {
    await acciones[el.dataset.action]?.(el.dataset.id, el);
  } catch (err) {
    console.error(`[${el.dataset.action}]`, err);
    showToast("No se pudo completar la acción. Inténtalo otra vez.");
  }
});

document.getElementById("lock-form")?.addEventListener("submit", (e) => {
  e.preventDefault();
  const campoPin = document.getElementById("lock-pin");
  const correcto = campoPin.value === state.settings.pinCode;
  campoPin.value = "";
  document.getElementById("lock-error").textContent = correcto ? "" : "PIN incorrecto. Inténtalo otra vez.";
  if (!correcto) return;
  state.desbloqueado = true;
  renderApp();
});

updateInstallGuidance();
updateNetworkStatus();
