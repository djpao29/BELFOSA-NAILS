/**
 * very NAILS PWA v1.2.0
 * - Autenticación REAL con Google mediante Firebase Authentication v11 (browserLocalPersistence)
 * - Fallback automático a signInWithRedirect en Safari iOS standalone o si el navegador bloquea popups
 * - Sincronización real en tiempo real con Firebase Firestore (aislada por usuario en /users/{uid}/...)
 * - Separación estricta de registros reales vs demostración (isDemo)
 * - Respaldo y restauración JSON portable 1:1 con Android BackupManager.kt
 */

import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  GoogleAuthProvider,
  browserLocalPersistence,
  getAuth,
  getRedirectResult,
  onAuthStateChanged,
  setPersistence,
  signInWithPopup,
  signInWithRedirect,
  signOut
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import {
  collection,
  deleteDoc,
  doc,
  getFirestore,
  onSnapshot,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

// Configuración pública de cliente Firebase (NO contiene claves privadas ni secretos de servidor).
// Proyecto y base de datos compartidos 1:1 con la app Android (com.aistudio.belfosanails.kxvqmr).
const FIREBASE_CONFIG = {
  apiKey: "AIzaSyCT1XrpXbz-_M6itYOLMMqna_u737qRsCw",
  authDomain: "gen-lang-client-0387472016.firebaseapp.com",
  projectId: "gen-lang-client-0387472016",
  storageBucket: "gen-lang-client-0387472016.firebasestorage.app"
};
const FIRESTORE_DATABASE_ID = "ai-studio-android-b806bb62-e11a-4bd3-8843-e0167ed3bdf2";
const APP_VERSION = "1.2.0";

const app = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);
const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

const THEME_STORAGE_KEY = "belfosa_theme";
function applyTheme(mode) {
  const dark = mode === "dark";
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
    businessName: "very NAILS",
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
  swActive: true,
  deferredInstallPrompt: null,
  searchClient: ""
};

// --- Detección de plataforma ---
const ua = navigator.userAgent || "";
const isIos = /iPhone|iPad|iPod/i.test(ua) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
const isSafari = /Safari/i.test(ua) && !/CriOS|FxiOS|EdgiOS|OPiOS/i.test(ua);
const isStandalone = window.navigator.standalone === true || window.matchMedia("(display-mode: standalone)").matches;

// --- Referencias DOM ---
const authView = document.getElementById("auth-view");
const appView = document.getElementById("app-view");
const statusBadge = document.getElementById("status-badge");
const authErrorBox = document.getElementById("auth-error");
const googleBtn = document.getElementById("google-signin-btn");
const googleBtnLabel = document.getElementById("google-signin-label");
const installBtn = document.getElementById("install-btn");
const iosGuide = document.getElementById("ios-guide");
const iosGuideTitle = document.getElementById("ios-guide-title");
const iosGuideSteps = document.getElementById("ios-guide-steps");
const topbarBusiness = document.getElementById("topbar-business");
const topbarUser = document.getElementById("topbar-user");
const syncPill = document.getElementById("sync-pill");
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

function mapAuthError(err) {
  const code = err?.code || "";
  const host = window.location.hostname || "este dominio";
  switch (code) {
    case "auth/unauthorized-domain":
      return `Este dominio (${host}) aún no está autorizado en Firebase Authentication. Agrégalo en Firebase Console → Authentication → Settings → Authorized domains.`;
    case "auth/popup-blocked":
      return "El navegador bloqueó la ventana de Google. Redirigiendo automáticamente para completar el inicio de sesión...";
    case "auth/popup-closed-by-user":
    case "auth/cancelled-popup-request":
      return "Se canceló la ventana de inicio de sesión con Google. Puedes intentarlo de nuevo cuando gustes.";
    case "auth/network-request-failed":
      return "Sin conexión a internet o red bloqueada. Verifica tu conexión e inténtalo nuevamente.";
    case "auth/operation-not-allowed":
      return "El proveedor Google no está habilitado en Firebase Authentication.";
    case "auth/user-disabled":
      return "Esta cuenta de Google ha sido deshabilitada.";
    case "auth/invalid-api-key":
    case "auth/api-key-not-valid":
      return "La clave pública de Firebase Web no es válida o tiene restricciones de dominio.";
    default:
      return err?.message
        ? `No se pudo iniciar sesión con Google (${code || "error"}): ${err.message}`
        : "No se pudo iniciar sesión con Google. Inténtalo nuevamente.";
  }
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

function formatTime12h(hour, minute) {
  const h = Number(hour || 0);
  const m = String(Number(minute || 0)).padStart(2, "0");
  const period = h >= 12 ? "p. m." : "a. m.";
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${h12}:${m} ${period}`;
}

function nextLocalId(list) {
  return list.reduce((max, item) => Math.max(max, Number(item.localId || 0)), 0) + 1;
}

function shouldPreferRedirect() {
  return isIos && isStandalone;
}

function updateNetworkStatus() {
  const online = navigator.onLine;
  if (statusBadge) {
    statusBadge.classList.remove("offline", "standalone", "err", "warn");
    if (!online) {
      statusBadge.classList.add("offline");
      statusBadge.textContent = "Sin conexión · Modo local";
    } else if (isStandalone) {
      statusBadge.classList.add("standalone");
      statusBadge.textContent = `App independiente · v${APP_VERSION}`;
    } else {
      statusBadge.textContent = state.swActive
        ? `En línea · Service Worker activo · v${APP_VERSION}`
        : `En línea · Requiere HTTPS para modo offline`;
    }
  }
  if (syncPill) {
    syncPill.classList.toggle("offline", !online);
    syncPill.textContent = online ? "En línea" : "Sin conexión";
  }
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
  navigator.serviceWorker.register("./sw.js")
    .then(() => {
      state.swActive = true;
      updateNetworkStatus();
    })
    .catch(() => {
      state.swActive = false;
      updateNetworkStatus();
    });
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
  showToast("very NAILS instalada correctamente.");
});
installBtn?.addEventListener("click", async () => {
  if (!state.deferredInstallPrompt) return;
  state.deferredInstallPrompt.prompt();
  await state.deferredInstallPrompt.userChoice;
  state.deferredInstallPrompt = null;
  installBtn.classList.add("hidden");
});

// --- Inicialización de Auth persistente ---
setPersistence(auth, browserLocalPersistence).catch(() => {
  // Fallback silencioso si el navegador restringe almacenamiento
});

getRedirectResult(auth).catch((err) => {
  if (err && err.code !== "auth/no-auth-event") {
    showAuthError(mapAuthError(err));
  }
});

googleBtn?.addEventListener("click", async () => {
  showAuthError("");
  googleBtn.disabled = true;
  if (googleBtnLabel) googleBtnLabel.textContent = "Conectando con Google...";

  try {
    if (shouldPreferRedirect()) {
      await signInWithRedirect(auth, googleProvider);
      return;
    }
    await signInWithPopup(auth, googleProvider);
  } catch (err) {
    if (
      err?.code === "auth/popup-blocked" ||
      err?.code === "auth/operation-not-supported-in-this-environment"
    ) {
      showAuthError(mapAuthError(err));
      try {
        await signInWithRedirect(auth, googleProvider);
        return;
      } catch (redirectErr) {
        showAuthError(mapAuthError(redirectErr));
      }
    } else {
      showAuthError(mapAuthError(err));
    }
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
    if (syncPill) {
      syncPill.classList.add("offline");
      syncPill.textContent = "Error de sync";
    }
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
      if (snap.exists()) {
        state.settings = { ...state.settings, ...snap.data() };
      }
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
    if (topbarUser) topbarUser.textContent = user.email || user.displayName || "Cuenta Google";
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
function renderApp() {
  if (!state.user || !mainContent) return;
  const rawBusinessName = String(state.settings.businessName || "").trim();
  const displayBusinessName = !rawBusinessName || rawBusinessName.toUpperCase() === "BELFOSA NAILS"
    ? "very NAILS"
    : rawBusinessName;
  if (topbarBusiness) topbarBusiness.textContent = displayBusinessName;

  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.tab === state.tab);
  });

  const summary = getSummary();
  const clientById = new Map(state.clients.map((c) => [Number(c.localId), c]));
  const serviceById = new Map(state.services.map((s) => [Number(s.localId), s]));

  if (state.tab === "inicio") {
    mainContent.innerHTML = `
      ${demoBannerHtml(summary)}
      <div class="section-header">
        <h2>Resumen de hoy</h2>
        <button type="button" class="btn-secondary" data-action="new-appointment">+ Nueva cita</button>
      </div>
      <div class="kpi-grid">
        <div class="card">
          <div class="kpi-label">Ingresos cobrados hoy</div>
          <div class="kpi-value">${escapeHtml(formatRD(summary.todayIncome))}</div>
        </div>
        <div class="card">
          <div class="kpi-label">Citas reales hoy</div>
          <div class="kpi-value">${summary.todayReal.length}</div>
        </div>
        <div class="card">
          <div class="kpi-label">Clientas reales</div>
          <div class="kpi-value">${summary.realClients.filter((c) => !c.archived).length}</div>
        </div>
        <div class="card">
          <div class="kpi-label">Total cobrado real</div>
          <div class="kpi-value">${escapeHtml(formatRD(summary.paidRealTotal))}</div>
        </div>
      </div>
      <div class="section-header">
        <h2>Citas de hoy (${escapeHtml(currentIsoDate())})</h2>
      </div>
      ${summary.todayReal.length === 0 ? `
        <div class="empty-state">
          <h3>No tienes citas programadas</h3>
          <p>Agenda tu primera cita real para comenzar a ver tu resumen diario.</p>
          <button type="button" class="btn-primary" style="width:auto" data-action="new-appointment">Agendar cita</button>
        </div>
      ` : summary.todayReal.map((a) => renderAppointmentRow(a, clientById, serviceById)).join("")}
    `;
  } else if (state.tab === "agenda") {
    const activeAppts = state.appointments.filter((a) => a.status !== "CANCELADA");
    mainContent.innerHTML = `
      ${demoBannerHtml(summary)}
      <div class="section-header">
        <h2>Agenda de citas</h2>
        <button type="button" class="btn-secondary" data-action="new-appointment">+ Nueva cita</button>
      </div>
      ${activeAppts.length === 0 ? `
        <div class="empty-state">
          <h3>No tienes citas programadas</h3>
          <p>Registra una cita para visualizar tu agenda sincronizada con Android y la nube.</p>
          <button type="button" class="btn-primary" style="width:auto" data-action="new-appointment">Agendar cita</button>
        </div>
      ` : activeAppts.map((a) => renderAppointmentRow(a, clientById, serviceById)).join("")}
    `;
  } else if (state.tab === "clientas") {
    const query = state.searchClient.trim().toLowerCase();
    const filtered = state.clients.filter((c) => {
      if (!query) return true;
      return String(c.name || "").toLowerCase().includes(query) ||
        String(c.phone || "").toLowerCase().includes(query);
    });
    mainContent.innerHTML = `
      <div class="section-header">
        <h2>Clientas (${summary.realClients.filter((c) => !c.archived).length} reales)</h2>
        <button type="button" class="btn-secondary" data-action="new-client">+ Nueva clienta</button>
      </div>
      <div class="field" style="margin-bottom:12px">
        <input id="client-search-input" type="search" placeholder="Buscar por nombre o teléfono..." value="${escapeHtml(state.searchClient)}">
      </div>
      ${filtered.length === 0 ? `
        <div class="empty-state">
          <h3>Todavía no tienes clientas registradas</h3>
          <p>Registra tus clientas para guardar sus preferencias e historial de citas.</p>
          <button type="button" class="btn-primary" style="width:auto" data-action="new-client">Registrar primera clienta</button>
        </div>
      ` : filtered.map((c) => `
        <div class="list-item">
          <div>
            <div class="item-title">
              ${escapeHtml(c.name)}
              ${c.isDemo ? `<span class="demo-pill">DEMO</span>` : ""}
              ${c.archived ? `<span class="status-pill pending">Archivada</span>` : ""}
            </div>
            <div class="item-meta">${escapeHtml(c.phone || "Sin teléfono registrado")}</div>
            ${c.notes ? `<div class="item-meta">${escapeHtml(c.notes)}</div>` : ""}
          </div>
          <div style="display:flex;gap:6px;flex-wrap:wrap">
            <button type="button" class="btn-secondary" data-action="edit-client" data-id="${escapeHtml(c.docId)}">Editar</button>
            <button type="button" class="btn-danger" data-action="delete-client" data-id="${escapeHtml(c.docId)}">Eliminar</button>
          </div>
        </div>
      `).join("")}
    `;
    const searchInput = document.getElementById("client-search-input");
    searchInput?.addEventListener("input", (e) => {
      state.searchClient = e.target.value;
      renderApp();
      const restored = document.getElementById("client-search-input");
      if (restored) {
        restored.focus();
        restored.setSelectionRange(restored.value.length, restored.value.length);
      }
    });
  } else if (state.tab === "servicios") {
    mainContent.innerHTML = `
      <div class="section-header">
        <h2>Servicios (${summary.realServices.length} reales)</h2>
        <button type="button" class="btn-secondary" data-action="new-service">+ Nuevo servicio</button>
      </div>
      ${state.services.length === 0 ? `
        <div class="empty-state">
          <h3>Todavía no has registrado servicios</h3>
          <p>Agrega tus servicios con duración y precio para agendar citas más rápido.</p>
          <button type="button" class="btn-primary" style="width:auto" data-action="new-service">Agregar primer servicio</button>
        </div>
      ` : state.services.map((s) => `
        <div class="list-item">
          <div>
            <div class="item-title">
              ${escapeHtml(s.name)}
              ${s.isDemo ? `<span class="demo-pill">DEMO</span>` : ""}
              ${!s.active ? `<span class="status-pill pending">Inactivo</span>` : ""}
            </div>
            <div class="item-meta">${escapeHtml(s.durationMinutes)} min · ${escapeHtml(formatRD(s.price))}</div>
          </div>
          <div style="display:flex;gap:6px">
            <button type="button" class="btn-danger" data-action="delete-service" data-id="${escapeHtml(s.docId)}">Eliminar</button>
          </div>
        </div>
      `).join("")}
    `;
  } else if (state.tab === "mas") {
    mainContent.innerHTML = `
      <div class="section-header">
        <h2>Estadísticas y configuración</h2>
      </div>
      ${renderStatsChartsHtml(serviceById)}
      <div class="card">
        <div class="row-between">
          <div>
            <div class="item-title">Apariencia</div>
            <div class="item-meta">${state.darkTheme ? "Modo negro activado" : "Modo claro activado"}</div>
          </div>
          <button type="button" class="btn-secondary" data-action="toggle-theme">${state.darkTheme ? "Cambiar a clara" : "Cambiar a negra"}</button>
        </div>
      </div>
      <div class="card">
        <div class="field">
          <label for="business-name-input">Nombre comercial del negocio</label>
          <input id="business-name-input" type="text" maxlength="100" value="${escapeHtml(state.settings.businessName)}">
        </div>
        <div style="margin-top:10px">
          <button type="button" class="btn-primary" data-action="save-business-name">Guardar nombre del negocio</button>
        </div>
      </div>
      <div class="card">
        <div class="row-between">
          <div>
            <div class="item-title">Datos de producción</div>
            <div class="item-meta">${summary.realClients.length} clienta(s) · ${summary.realServices.length} servicio(s) · ${summary.realAppointments.length} cita(s) reales</div>
          </div>
          <span class="status-pill">Protegidos</span>
        </div>
        <div class="divider"></div>
        ${summary.demoTotal > 0 ? `
          <div class="item-meta" style="margin-bottom:10px">Hay ${summary.demoTotal} registro(s) de demostración.</div>
          <button type="button" class="btn-danger" data-action="open-demo-cleanup">Eliminar datos de demostración</button>
        ` : `<div class="item-meta" style="color:var(--ok-fg)">✓ Base de datos limpia · Sin registros de demostración</div>`}
      </div>
      <div class="card">
        <div class="item-title" style="margin-bottom:6px">Respaldo portable JSON</div>
        <div class="item-meta" style="margin-bottom:10px">Compatible 1:1 con la app Android de very NAILS.</div>
        <button type="button" class="btn-secondary" data-action="export-json">Exportar respaldo JSON</button>
      </div>
      <div class="card card-low">
        <div class="row-between">
          <div>
            <div class="item-title">Sesión de Google activa</div>
            <div class="item-meta">${escapeHtml(state.user.email || state.user.displayName || "")}</div>
            <div class="item-meta">very NAILS PWA v${APP_VERSION}</div>
          </div>
          <button type="button" class="btn-danger" data-action="sign-out">Cerrar sesión</button>
        </div>
      </div>
    `;
  }
}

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
    const fill = p.paid > 0 ? "#76565D" : "#E6D8DA";
    return `
      <g>
        <rect x="${x}" y="${y}" width="32" height="${barH}" rx="6" fill="${fill}"></rect>
        <text x="${x + 16}" y="118" text-anchor="middle" font-size="11" fill="#675B5D">${p.label}</text>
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
  const palette = ["#76565D", "#3B7A5E", "#C5A46D", "#8F7340", "#E8BFC7"];

  return `
    <div class="card">
      <div class="item-title">Ingresos mensuales</div>
      <div class="item-meta" style="margin-bottom:8px">Últimos 6 meses cobrados · ${escapeHtml(formatRD(totalPaid))}</div>
      <svg viewBox="0 0 326 126" style="width:100%;height:auto;display:block" role="img" aria-label="Gráfico de ingresos mensuales">
        <line x1="0" y1="100" x2="326" y2="100" stroke="#E6D8DA" stroke-width="1"></line>
        <line x1="0" y1="55" x2="326" y2="55" stroke="#E6D8DA" stroke-dasharray="4 4" stroke-width="1"></line>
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
          <div style="height:8px;background:#F8EDEF;border-radius:999px;overflow:hidden">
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
  const rawBrand = String(businessName || "").trim();
  const brand = !rawBrand || rawBrand.toUpperCase() === "BELFOSA NAILS" ? "very NAILS" : rawBrand;
  const clientName = String(client?.name || "clienta").trim() || "clienta";
  const serviceName = String(service?.name || "Servicio reservado").trim() || "Servicio reservado";
  const statusMap = {
    CONFIRMADA: "Confirmada",
    PENDIENTE: "Pendiente",
    COMPLETADA: "Completada",
    CANCELADA: "Cancelada"
  };
  const statusLabel = statusMap[appt.status] || appt.status || "Confirmada";
  const startTotal = Number(appt.startHour) * 60 + Number(appt.startMinute);
  const endTotal = Math.min(startTotal + Number(appt.durationMinutes || 60), 23 * 60 + 59);
  const timeRange = `${formatTime12h(appt.startHour, appt.startMinute)} – ${formatTime12h(Math.floor(endTotal / 60), endTotal % 60)}`;
  const lines = [
    `Hola ${clientName} ✨`,
    "",
    `Te recordamos tu cita en *${brand}*:`,
    "",
    `• *Servicio:* ${serviceName}`,
    `• *Fecha:* ${appt.dateIso}`,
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

function renderAppointmentRow(a, clientById, serviceById) {
  const client = clientById.get(Number(a.clientId));
  const service = serviceById.get(Number(a.serviceId));
  const isPaid = a.paymentStatus === "PAGADO";
  return `
    <div class="list-item">
      <div>
        <div class="item-title">
          ${escapeHtml(client?.name || "Clienta")}
          ${a.isDemo ? `<span class="demo-pill">DEMO</span>` : ""}
          <span class="status-pill ${isPaid ? "" : "pending"}">${isPaid ? "Pagado" : "Pendiente"}</span>
        </div>
        <div class="item-meta">${escapeHtml(service?.name || "Servicio")} · ${escapeHtml(a.dateIso)} · ${escapeHtml(formatTime12h(a.startHour, a.startMinute))} (${escapeHtml(a.durationMinutes)} min)</div>
        <div class="item-meta">${escapeHtml(formatRD(a.price))} · ${escapeHtml(a.status)}</div>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap">
        <button type="button" class="btn-secondary" style="border-color:#3B7A5E;color:#1E4D38;background:#EBF5F0" data-action="whatsapp-reminder" data-id="${escapeHtml(a.docId)}">WhatsApp</button>
        ${!isPaid ? `<button type="button" class="btn-secondary" data-action="mark-paid" data-id="${escapeHtml(a.docId)}">Cobrar</button>` : ""}
        <button type="button" class="btn-danger" data-action="delete-appointment" data-id="${escapeHtml(a.docId)}">${a.isDemo ? "Quitar demo" : "Cancelar"}</button>
      </div>
    </div>
  `;
}

// --- Modales ---
function closeModal() {
  if (modalRoot) modalRoot.innerHTML = "";
}

function openModal(html) {
  if (!modalRoot) return;
  modalRoot.innerHTML = `<div class="modal-backdrop" data-action="close-modal"><div class="modal" role="dialog" aria-modal="true">${html}</div></div>`;
  modalRoot.querySelector(".modal")?.addEventListener("click", (e) => e.stopPropagation());
}

function openClientModal(existing = null) {
  openModal(`
    <h3>${existing ? "Editar clienta" : "Nueva clienta"}</h3>
    <form id="client-form" class="form-grid">
      <div class="field">
        <label>Nombre completo *</label>
        <input name="name" required maxlength="120" value="${escapeHtml(existing?.name || "")}">
      </div>
      <div class="field">
        <label>Teléfono</label>
        <input name="phone" type="tel" maxlength="40" value="${escapeHtml(existing?.phone || "")}">
      </div>
      <div class="field">
        <label>Observaciones</label>
        <textarea name="notes" rows="2" maxlength="1000">${escapeHtml(existing?.notes || "")}</textarea>
      </div>
      <div class="modal-actions">
        <button type="button" class="btn-secondary" data-action="close-modal">Cancelar</button>
        <button type="submit" class="btn-primary" style="width:auto">Guardar</button>
      </div>
    </form>
  `);
  document.getElementById("client-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const name = String(fd.get("name") || "").trim();
    const phone = String(fd.get("phone") || "").trim();
    const notes = String(fd.get("notes") || "").trim();
    if (!name || !state.user) return;
    const uid = state.user.uid;
    try {
      if (existing) {
        await updateDoc(doc(db, `users/${uid}/clients/${existing.docId}`), {
          name, phone, notes, updatedAt: serverTimestamp()
        });
        showToast("Clienta actualizada.");
      } else {
        const localId = nextLocalId(state.clients);
        const nowMonth = new Intl.DateTimeFormat("es-DO", { month: "short", year: "numeric" }).format(new Date());
        await setDoc(doc(db, `users/${uid}/clients/${localId}`), {
          userId: uid,
          localId,
          name,
          phone,
          notes,
          memberSince: nowMonth,
          avatarUrl: "",
          baseVisitsCount: 0,
          baseTotalSpent: 0,
          archived: false,
          isDemo: false,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        });
        showToast("Clienta guardada en la nube.");
      }
      closeModal();
    } catch (err) {
      showToast(`Error al guardar: ${err.message}`);
    }
  });
}

function openServiceModal() {
  openModal(`
    <h3>Nuevo servicio</h3>
    <form id="service-form" class="form-grid">
      <div class="field">
        <label>Nombre del servicio *</label>
        <input name="name" required maxlength="120" placeholder="Ej. Manicura Semipermanente">
      </div>
      <div class="field-row">
        <div class="field">
          <label>Duración (min)</label>
          <input name="durationMinutes" type="number" min="5" max="600" value="60" required>
        </div>
        <div class="field">
          <label>Precio (RD$)</label>
          <input name="price" type="number" min="0" max="10000000" value="1200" required>
        </div>
      </div>
      <div class="modal-actions">
        <button type="button" class="btn-secondary" data-action="close-modal">Cancelar</button>
        <button type="submit" class="btn-primary" style="width:auto">Guardar</button>
      </div>
    </form>
  `);
  document.getElementById("service-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const name = String(fd.get("name") || "").trim();
    const durationMinutes = Math.max(5, Math.min(600, parseInt(fd.get("durationMinutes"), 10) || 60));
    const price = Math.max(0, parseInt(fd.get("price"), 10) || 0);
    if (!name || !state.user) return;
    const uid = state.user.uid;
    try {
      const localId = nextLocalId(state.services);
      await setDoc(doc(db, `users/${uid}/services/${localId}`), {
        userId: uid,
        localId,
        name,
        durationMinutes,
        price,
        active: true,
        imageKey: "",
        isDemo: false,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      showToast("Servicio agregado.");
      closeModal();
    } catch (err) {
      showToast(`Error: ${err.message}`);
    }
  });
}

function openAppointmentModal() {
  const activeClients = state.clients.filter((c) => !c.archived);
  const activeServices = state.services.filter((s) => s.active);
  if (activeClients.length === 0 || activeServices.length === 0) {
    openModal(`
      <h3>Faltan datos para agendar</h3>
      <p style="font-size:14px;color:var(--muted);line-height:1.5">Necesitas al menos una clienta activa y un servicio registrado antes de agendar una cita.</p>
      <div class="modal-actions">
        <button type="button" class="btn-primary" style="width:auto" data-action="close-modal">Entendido</button>
      </div>
    `);
    return;
  }
  openModal(`
    <h3>Nueva cita</h3>
    <form id="appt-form" class="form-grid">
      <div class="field">
        <label>Clienta</label>
        <select name="clientId" required>
          ${activeClients.map((c) => `<option value="${c.localId}">${escapeHtml(c.name)}${c.isDemo ? " (DEMO)" : ""}</option>`).join("")}
        </select>
      </div>
      <div class="field">
        <label>Servicio</label>
        <select name="serviceId" required>
          ${activeServices.map((s) => `<option value="${s.localId}">${escapeHtml(s.name)} · ${s.durationMinutes} min · ${escapeHtml(formatRD(s.price))}${s.isDemo ? " (DEMO)" : ""}</option>`).join("")}
        </select>
      </div>
      <div class="field-row">
        <div class="field">
          <label>Fecha</label>
          <input name="dateIso" type="date" value="${escapeHtml(currentIsoDate())}" required>
        </div>
        <div class="field">
          <label>Hora</label>
          <input name="time" type="time" value="10:00" required>
        </div>
      </div>
      <div class="field">
        <label>Estado de la cita</label>
        <select name="status" required>
          <option value="CONFIRMADA" selected>Confirmada</option>
          <option value="PENDIENTE">Pendiente</option>
          <option value="COMPLETADA">Completada</option>
          <option value="CANCELADA">Cancelada</option>
        </select>
      </div>
      <div class="field">
        <label>Notas</label>
        <input name="notes" type="text" maxlength="1000" placeholder="Opcional">
      </div>
      <div class="modal-actions">
        <button type="button" class="btn-secondary" data-action="close-modal">Cancelar</button>
        <button type="submit" class="btn-primary" style="width:auto">Guardar cita</button>
      </div>
    </form>
  `);
  document.getElementById("appt-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const clientId = parseInt(fd.get("clientId"), 10);
    const serviceId = parseInt(fd.get("serviceId"), 10);
    const dateIso = String(fd.get("dateIso") || currentIsoDate());
    const [hStr, mStr] = String(fd.get("time") || "10:00").split(":");
    const startHour = Math.max(0, Math.min(23, parseInt(hStr, 10) || 10));
    const startMinute = Math.max(0, Math.min(59, parseInt(mStr, 10) || 0));
    const allowedStatuses = ["CONFIRMADA", "PENDIENTE", "COMPLETADA", "CANCELADA"];
    const rawStatus = String(fd.get("status") || "CONFIRMADA").toUpperCase();
    const status = allowedStatuses.includes(rawStatus) ? rawStatus : "CONFIRMADA";
    const notes = String(fd.get("notes") || "").trim();
    const service = state.services.find((s) => Number(s.localId) === serviceId);
    const durationMinutes = Number(service?.durationMinutes || 60);
    const price = Number(service?.price || 0);
    if (!state.user) return;

    // Validar superposición contra citas REALES (las citas canceladas no bloquean el horario)
    if (status !== "CANCELADA") {
      const startTotal = startHour * 60 + startMinute;
      const endTotal = startTotal + durationMinutes;
      const overlap = state.appointments.find((a) => {
        if (a.isDemo || a.status === "CANCELADA" || a.dateIso !== dateIso) return false;
        const aStart = Number(a.startHour) * 60 + Number(a.startMinute);
        const aEnd = aStart + Number(a.durationMinutes);
        return startTotal < aEnd && aStart < endTotal;
      });
      if (overlap) {
        showToast(`Ese horario se superpone con otra cita (${formatTime12h(overlap.startHour, overlap.startMinute)}).`);
        return;
      }
    }

    const uid = state.user.uid;
    try {
      const localId = nextLocalId(state.appointments);
      await setDoc(doc(db, `users/${uid}/appointments/${localId}`), {
        userId: uid,
        localId,
        clientId,
        serviceId,
        dateIso,
        startHour,
        startMinute,
        durationMinutes,
        price,
        status,
        paymentStatus: "PENDIENTE",
        paymentMethod: "EFECTIVO",
        notes,
        isDemo: false,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      const statusLabels = {
        CONFIRMADA: "confirmada",
        PENDIENTE: "pendiente",
        COMPLETADA: "completada",
        CANCELADA: "cancelada"
      };
      showToast(`Cita guardada (${statusLabels[status]}) y sincronizada.`);
      closeModal();
    } catch (err) {
      showToast(`Error al guardar cita: ${err.message}`);
    }
  });
}

function downloadBackupJson() {
  const payload = {
    format: "belfosa-nails-backup",
    version: 2,
    exportedAtMillis: Date.now(),
    clients: state.clients,
    services: state.services,
    appointments: state.appointments,
    timeBlocks: state.timeBlocks,
    settings: state.settings
  };
  const blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `belfosa-nails-respaldo-${currentIsoDate()}.json`;
  a.click();
  URL.revokeObjectURL(url);
}

// --- Delegación global de eventos ---
document.addEventListener("click", async (e) => {
  const tabBtn = e.target.closest("[data-tab]");
  if (tabBtn) {
    state.tab = tabBtn.dataset.tab;
    renderApp();
    return;
  }

  const actionEl = e.target.closest("[data-action]");
  if (!actionEl || !state.user) return;
  const action = actionEl.dataset.action;
  const id = actionEl.dataset.id;
  const uid = state.user.uid;

  if (action === "close-modal") {
    closeModal();
  } else if (action === "toggle-theme") {
    state.darkTheme = applyTheme(state.darkTheme ? "light" : "dark");
    renderApp();
  } else if (action === "new-client") {
    openClientModal();
  } else if (action === "edit-client") {
    const existing = state.clients.find((c) => c.docId === id);
    if (existing) openClientModal(existing);
  } else if (action === "delete-client") {
    const target = state.clients.find((c) => c.docId === id);
    if (!target) return;
    const realAppts = state.appointments.filter((a) => !a.isDemo && Number(a.clientId) === Number(target.localId));
    if (realAppts.length > 0) {
      await updateDoc(doc(db, `users/${uid}/clients/${target.docId}`), {
        archived: true, updatedAt: serverTimestamp()
      });
      showToast(`Clienta archivada. Se protegieron ${realAppts.length} cita(s) reales.`);
    } else if (confirm(`¿Eliminar "${target.name}"? Esta acción no afecta tus datos reales.`)) {
      await deleteDoc(doc(db, `users/${uid}/clients/${target.docId}`));
      showToast("Clienta eliminada.");
    }
  } else if (action === "new-service") {
    openServiceModal();
  } else if (action === "delete-service") {
    const target = state.services.find((s) => s.docId === id);
    if (!target) return;
    const realAppts = state.appointments.filter((a) => !a.isDemo && Number(a.serviceId) === Number(target.localId));
    if (realAppts.length > 0) {
      await updateDoc(doc(db, `users/${uid}/services/${target.docId}`), {
        active: false, updatedAt: serverTimestamp()
      });
      showToast("Servicio desactivado para proteger citas reales.");
    } else if (confirm(`¿Eliminar el servicio "${target.name}"?`)) {
      await deleteDoc(doc(db, `users/${uid}/services/${target.docId}`));
      showToast("Servicio eliminado.");
    }
  } else if (action === "new-appointment") {
    openAppointmentModal();
  } else if (action === "whatsapp-reminder") {
    const appt = state.appointments.find((a) => a.docId === id);
    if (!appt) return;
    const client = state.clients.find((c) => Number(c.localId) === Number(appt.clientId));
    const service = state.services.find((s) => Number(s.localId) === Number(appt.serviceId));
    const url = buildWhatsAppReminderUrl(appt, client, service, state.settings.businessName);
    if (!url) {
      showToast("Agrega un número de teléfono válido a la clienta para enviar el recordatorio por WhatsApp.");
      return;
    }
    window.open(url, "_blank", "noopener,noreferrer");
  } else if (action === "mark-paid") {
    await updateDoc(doc(db, `users/${uid}/appointments/${id}`), {
      paymentStatus: "PAGADO",
      status: "COMPLETADA",
      updatedAt: serverTimestamp()
    });
    showToast("Pago registrado.");
  } else if (action === "delete-appointment") {
    const target = state.appointments.find((a) => a.docId === id);
    if (!target) return;
    if (target.isDemo) {
      if (confirm("¿Eliminar esta cita de demostración?")) {
        await deleteDoc(doc(db, `users/${uid}/appointments/${target.docId}`));
        showToast("Cita de demostración eliminada.");
      }
    } else if (confirm("¿Cancelar esta cita?")) {
      await updateDoc(doc(db, `users/${uid}/appointments/${target.docId}`), {
        status: "CANCELADA", updatedAt: serverTimestamp()
      });
      showToast("Cita cancelada.");
    }
  } else if (action === "save-business-name") {
    const input = document.getElementById("business-name-input");
    const clean = String(input?.value || "").trim().slice(0, 100);
    if (!clean) {
      showToast("El nombre del negocio no puede estar vacío.");
      return;
    }
    const settingsRef = doc(db, `users/${uid}/settings/salon`);
    const hasDoc = Boolean(state.settings.createdAt);
    if (hasDoc) {
      await updateDoc(settingsRef, { businessName: clean, updatedAt: serverTimestamp() });
    } else {
      await setDoc(settingsRef, {
        userId: uid,
        businessName: clean,
        currencyLabel: state.settings.currencyLabel,
        pinCode: state.settings.pinCode,
        openHour: state.settings.openHour,
        openMinute: state.settings.openMinute,
        closeHour: state.settings.closeHour,
        closeMinute: state.settings.closeMinute,
        lunchStartHour: state.settings.lunchStartHour,
        lunchStartMinute: state.settings.lunchStartMinute,
        lunchEndHour: state.settings.lunchEndHour,
        lunchEndMinute: state.settings.lunchEndMinute,
        bufferMinutes: state.settings.bufferMinutes,
        workingDaysCsv: state.settings.workingDaysCsv,
        notificationsEnabled: state.settings.notificationsEnabled,
        lastBackupLabel: state.settings.lastBackupLabel,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    }
    showToast("Nombre del negocio actualizado.");
  } else if (action === "open-demo-cleanup") {
    const s = getSummary();
    openModal(`
      <h3>Eliminar datos de demostración</h3>
      <p style="font-size:13.5px;color:var(--muted);line-height:1.5;margin-bottom:10px">
        Se descargará un respaldo JSON automático antes de eliminar <strong>${s.demoTotal}</strong> registro(s) de demostración.
        Tus <strong>${s.realClients.length}</strong> clienta(s), <strong>${s.realServices.length}</strong> servicio(s) y <strong>${s.realAppointments.length}</strong> cita(s) reales permanecerán intactos.
      </p>
      <div class="modal-actions">
        <button type="button" class="btn-secondary" data-action="close-modal">Cancelar</button>
        <button type="button" class="btn-danger" data-action="confirm-demo-cleanup">Respaldar y eliminar</button>
      </div>
    `);
  } else if (action === "confirm-demo-cleanup") {
    downloadBackupJson();
    const realClientIds = new Set(state.appointments.filter((a) => !a.isDemo).map((a) => Number(a.clientId)));
    const realServiceIds = new Set(state.appointments.filter((a) => !a.isDemo).map((a) => Number(a.serviceId)));
    const batch = writeBatch(db);
    state.appointments.filter((a) => a.isDemo).forEach((a) => batch.delete(doc(db, `users/${uid}/appointments/${a.docId}`)));
    state.timeBlocks.filter((b) => b.isDemo).forEach((b) => batch.delete(doc(db, `users/${uid}/timeBlocks/${b.docId}`)));
    state.clients.filter((c) => c.isDemo && !realClientIds.has(Number(c.localId))).forEach((c) => batch.delete(doc(db, `users/${uid}/clients/${c.docId}`)));
    state.services.filter((s) => s.isDemo && !realServiceIds.has(Number(s.localId))).forEach((s) => batch.delete(doc(db, `users/${uid}/services/${s.docId}`)));
    await batch.commit();
    closeModal();
    showToast("Registros de demostración eliminados.");
  } else if (action === "export-json") {
    downloadBackupJson();
    showToast("Respaldo JSON descargado.");
  } else if (action === "sign-out") {
    if (confirm("¿Deseas cerrar sesión en este dispositivo? Tus datos están protegidos en la nube.")) {
      await signOut(auth);
      showToast("Sesión cerrada.");
    }
  }
});

updateInstallGuidance();
updateNetworkStatus();
