// Reglas del salón, sin pantalla ni conexión. Siguen a BelfosaViewModel.kt, Formatters.kt y BackupManager.kt.

export type Cita = {
  localId: number; clientId: number; serviceId: number; dateIso: string;
  startHour: number; startMinute: number; durationMinutes: number; price: number;
  status: string; paymentStatus: string; paymentMethod: string; notes: string; isDemo?: boolean;
};
export type Bloqueo = {
  localId: number; dateIso: string; startHour: number; startMinute: number;
  endHour: number; endMinute: number; reason: string; fullDay: boolean; isDemo?: boolean;
};
export type Ajustes = Record<string, unknown> & {
  openHour: number; openMinute: number; closeHour: number; closeMinute: number; workingDaysCsv: string;
};
export type Datos = {
  appointments: Cita[]; timeBlocks: Bloqueo[]; settings: Ajustes; clients: { localId: number; name: string }[];
};

export const ESTADOS: Record<string, string> = { CONFIRMADA: "Confirmada", PENDIENTE: "Pendiente", COMPLETADA: "Completada", CANCELADA: "Cancelada" };
export const METODOS: Record<string, string> = { EFECTIVO: "Efectivo", TRANSFERENCIA: "Transferencia", TARJETA: "Tarjeta" };
export const PIN_DE_FABRICA = "2026";

const MESES = ["enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"];
const DIAS = ["Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"];

const enUtc = (iso: string) => new Date(iso + "T00:00:00Z");
const aIso = (d: Date) => d.toISOString().slice(0, 10);

export function sumarDias(iso: string, dias: number): string {
  const d = enUtc(iso);
  d.setUTCDate(d.getUTCDate() + dias);
  return aIso(d);
}
/** 1 = lunes … 7 = domingo */
export const diaDeSemana = (iso: string) => enUtc(iso).getUTCDay() || 7;
export const semanaDe = (iso: string) => Array.from({ length: 7 }, (_, i) => sumarDias(iso, i + 1 - diaDeSemana(iso)));
export function cuadriculaDelMes(mes: string): string[] {
  const inicio = sumarDias(`${mes}-01`, 1 - diaDeSemana(`${mes}-01`));
  const dias = Array.from({ length: 42 }, (_, i) => sumarDias(inicio, i));
  return dias[35]!.startsWith(mes) ? dias : dias.slice(0, 35);
}
export function sumarMeses(mes: string, n: number): string {
  const d = enUtc(`${mes}-01`);
  d.setUTCMonth(d.getUTCMonth() + n);
  return aIso(d).slice(0, 7);
}
export const nombreDelMes = (mes: string) => {
  const m = MESES[Number(mes.slice(5)) - 1]!;
  return `${m[0]!.toUpperCase()}${m.slice(1)} ${mes.slice(0, 4)}`;
};
export const fechaLarga = (iso: string) => `${DIAS[diaDeSemana(iso) - 1]}, ${Number(iso.slice(8))} de ${MESES[Number(iso.slice(5, 7)) - 1]}`;
export const fechaCorta = (iso: string) => `${DIAS[diaDeSemana(iso) - 1]!.slice(0, 3)} ${Number(iso.slice(8))} ${MESES[Number(iso.slice(5, 7)) - 1]!.slice(0, 3)} ${iso.slice(0, 4)}`;

export function hora12(minutos: number): string {
  const h = Math.floor(minutos / 60) % 24;
  return `${h % 12 || 12}:${String(minutos % 60).padStart(2, "0")} ${h < 12 ? "a. m." : "p. m."}`;
}
export const hora24 = (minutos: number) => `${String(Math.floor(minutos / 60)).padStart(2, "0")}:${String(minutos % 60).padStart(2, "0")}`;
export const rango12 = (desde: number, hasta: number) => `${hora12(desde)} – ${hora12(Math.min(hasta, 1439))}`;
/** "HH:mm" en minutos, o null si no es una hora. */
export function leerHora(texto: string): number | null {
  const m = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(texto);
  return m ? Number(m[1]) * 60 + Number(m[2]) : null;
}

const inicioDe = (x: { startHour: number; startMinute: number }) => x.startHour * 60 + x.startMinute;
const finDeCita = (c: Cita) => inicioDe(c) + c.durationMinutes;
const finDeBloqueo = (b: Bloqueo) => b.endHour * 60 + b.endMinute;

export const esLaborable = (iso: string, a: Ajustes) => a.workingDaysCsv.split(",").map(Number).includes(diaDeSemana(iso));
const bloqueoDeDia = (iso: string, d: Datos) => d.timeBlocks.find((b) => !b.isDemo && b.fullDay && b.dateIso === iso);
export const citasDelDia = (iso: string, d: Datos) =>
  d.appointments.filter((c) => c.dateIso === iso && c.status !== "CANCELADA").sort((a, b) => inicioDe(a) - inicioDe(b));

export type Validacion = { valido: boolean; autorizable: boolean; mensaje: string };

export function validarHorario(
  d: Datos, iso: string, inicio: number | null, duracion: number, excluir?: number, autorizado = false,
): Validacion {
  const no = (mensaje: string): Validacion => ({ valido: false, autorizable: false, mensaje });
  if (inicio === null || !/^\d{4}-\d{2}-\d{2}$/.test(iso) || !(duracion > 0)) return no("Elige una fecha y una hora válidas.");
  const fin = inicio + duracion;
  if (fin > 1440) return no(`La duración del servicio (${duracion} min) excede el final del día.`);

  // Otra cita o una pausa nunca se pueden autorizar.
  const cruce = citasDelDia(iso, d).find((c) => !c.isDemo && c.localId !== excluir && inicio < finDeCita(c) && fin > inicioDe(c));
  if (cruce) {
    const nombre = d.clients.find((c) => c.localId === cruce.clientId)?.name ?? "otra clienta";
    return no(`Este horario se superpone con la cita de ${nombre} (${rango12(inicioDe(cruce), finDeCita(cruce))}).`);
  }
  const pausa = d.timeBlocks.find((b) => !b.isDemo && !b.fullDay && b.dateIso === iso && inicio < finDeBloqueo(b) && fin > inicioDe(b));
  if (pausa) return no(`Este horario coincide con un bloqueo: ${pausa.reason} (${rango12(inicioDe(pausa), finDeBloqueo(pausa))}).`);

  const especial = (mensaje: string): Validacion => ({ valido: autorizado, autorizable: true, mensaje: autorizado ? `Autorizado. ${mensaje}` : mensaje });
  const cerrado = bloqueoDeDia(iso, d);
  if (cerrado) return especial(`Día bloqueado: ${cerrado.reason}.`);
  if (!esLaborable(iso, d.settings)) return especial("La fecha elegida es un día no laboral.");
  const s = d.settings;
  const abre = s.openHour * 60 + s.openMinute;
  const cierra = s.closeHour * 60 + s.closeMinute;
  if (inicio < abre) return especial(`Empieza antes de la apertura (${rango12(abre, cierra)}).`);
  if (fin > cierra) return especial(`El servicio (${duracion} min) termina después del cierre (${rango12(abre, cierra)}).`);
  return { valido: true, autorizable: false, mensaje: `Horario disponible: ${rango12(inicio, fin)} (${duracion} min).` };
}

/** Las mismas horas sugeridas que ofrece Android. */
const SUGERIDAS = [540, 600, 690, 840, 900, 990, 1050, 1110];
export const horasSugeridas = (d: Datos, iso: string, duracion: number, excluir?: number) =>
  SUGERIDAS.map((inicio) => ({ inicio, libre: validarHorario(d, iso, inicio, duracion, excluir).valido }));

export type Tramo =
  | { tipo: "cerrado"; desde: number; hasta: number; motivo: string }
  | { tipo: "libre"; desde: number; hasta: number }
  | { tipo: "cita"; desde: number; hasta: number; cita: Cita };

export function lineaDelDia(d: Datos, iso: string): Tramo[] {
  const s = d.settings;
  const abre = s.openHour * 60 + s.openMinute;
  const cierra = s.closeHour * 60 + s.closeMinute;
  const citas: Tramo[] = citasDelDia(iso, d).map((cita) => ({ tipo: "cita", desde: inicioDe(cita), hasta: finDeCita(cita), cita }));
  const cerrado = bloqueoDeDia(iso, d);
  if (cerrado || !esLaborable(iso, s)) {
    // Android oculta aquí las citas autorizadas; se muestran para que no se pierda ninguna.
    return [{ tipo: "cerrado", desde: abre, hasta: cierra, motivo: cerrado?.reason ?? "Día no laboral" }, ...citas];
  }
  const eventos: Tramo[] = [
    ...citas,
    ...d.timeBlocks.filter((b) => b.dateIso === iso && !b.fullDay)
      .map((b): Tramo => ({ tipo: "cerrado", desde: inicioDe(b), hasta: finDeBloqueo(b), motivo: b.reason })),
  ].sort((a, b) => a.desde - b.desde);

  const tramos: Tramo[] = [];
  let cursor = abre;
  const libresHasta = (tope: number) => {
    while (tope - cursor >= 45) {
      const hasta = Math.min(cursor + 60, tope);
      tramos.push({ tipo: "libre", desde: cursor, hasta });
      cursor = hasta;
    }
  };
  for (const e of eventos) {
    libresHasta(Math.min(e.desde, cierra));
    tramos.push(e);
    cursor = Math.max(cursor, e.hasta);
  }
  libresHasta(cierra);
  return tramos;
}

export function resumenDeClienta(c: { localId: number; isDemo?: boolean; baseVisitsCount?: number; baseTotalSpent?: number }, citas: Cita[]) {
  const historial = citas.filter((a) => a.clientId === c.localId)
    .sort((a, b) => b.dateIso.localeCompare(a.dateIso) || inicioDe(b) - inicioDe(a));
  const reales = historial.filter((a) => !a.isDemo);
  const cuenta = new Map<number, number>();
  for (const a of c.isDemo ? historial : reales) cuenta.set(a.serviceId, (cuenta.get(a.serviceId) ?? 0) + 1);
  return {
    historial,
    visitas: c.isDemo ? 0 : (c.baseVisitsCount ?? 0) + reales.filter((a) => a.status === "COMPLETADA").length,
    gastado: c.isDemo ? 0 : (c.baseTotalSpent ?? 0) + reales
      .filter((a) => a.status === "COMPLETADA" || a.paymentStatus === "PAGADO").reduce((t, a) => t + a.price, 0),
    servicios: [...cuenta].sort((a, b) => b[1] - a[1]).slice(0, 4).map(([id]) => id),
  };
}

/** Único entre dispositivos: Android numera 1, 2, 3… y otro teléfono podría repetir el siguiente. */
export const nuevoId = () => Date.now() * 1000 + Math.floor(Math.random() * 1000);

export function textoComprobante(negocio: string, clienta: { name?: string; phone?: string } | undefined, servicio: string, c: Cita, total: string): string {
  const marca = negocio.trim() || "Salón";
  const raya = "────────────────────────";
  return [
    marca, "Comprobante de cita", raya,
    `Clienta: ${clienta?.name || "Clienta"}`,
    ...(clienta?.phone ? [`Teléfono: ${clienta.phone}`] : []),
    `Servicio: ${servicio}`, `Fecha: ${fechaCorta(c.dateIso)}`, `Hora: ${rango12(inicioDe(c), finDeCita(c))}`,
    `Estado: ${ESTADOS[c.status] ?? "Confirmada"}`,
    `Pago: ${c.paymentStatus === "PAGADO" ? `Pagado (${METODOS[c.paymentMethod] ?? "Efectivo"})` : "Pendiente de cobro"}`,
    `Total: ${total}`, raya, `Gracias por tu preferencia en ${marca}.`,
  ].join("\n");
}

// --- Respaldos: el mismo archivo sirve en Android y aquí ---
type Registro = Record<string, unknown>;
const FORMATO = "belfosa-nails-backup";
const CAMPOS_DE_AJUSTES = ["businessName", "currencyLabel", "pinCode", "openHour", "openMinute", "closeHour", "closeMinute", "lunchStartHour", "lunchStartMinute", "lunchEndHour", "lunchEndMinute", "bufferMinutes", "workingDaysCsv", "notificationsEnabled", "lastBackupLabel"];
/** Nombre en la nube → nombre en el archivo de Android. */
const NOMBRES: Record<string, string> = { localId: "id", archived: "isArchived", active: "isActive", fullDay: "isFullDay" };
const FUERA = new Set(["docId", "userId", "createdAt", "updatedAt"]);

export function crearRespaldo(d: { clients: Registro[]; services: Registro[]; appointments: Registro[]; timeBlocks: Registro[]; settings: Registro }) {
  const lista = (xs: Registro[]) => xs.map((x) => Object.fromEntries(
    Object.entries(x).filter(([k]) => !FUERA.has(k)).map(([k, v]) => [NOMBRES[k] ?? k, v])));
  return {
    format: FORMATO, version: 1, exportedAtMillis: Date.now(),
    clients: lista(d.clients), services: lista(d.services), appointments: lista(d.appointments), timeBlocks: lista(d.timeBlocks),
    settings: Object.fromEntries(CAMPOS_DE_AJUSTES.map((k) => [k, d.settings[k]])),
  };
}

/** Lee un respaldo de Android o de la PWA. Lanza un error si algo no cuadra: nunca se restaura a medias. */
export function leerRespaldo(texto: string) {
  const raiz = JSON.parse(texto) as Registro;
  if (raiz?.format !== FORMATO) throw new Error("El archivo no es un respaldo de BELFOSA NAILS.");
  const lista = (k: string): Registro[] => {
    const v = raiz[k] ?? [];
    if (!Array.isArray(v) || v.some((x) => typeof x !== "object" || x === null)) throw new Error(`La lista "${k}" está dañada.`);
    return v;
  };
  const num = (v: unknown, defecto: number, min: number, max: number) => {
    const n = v === undefined || v === null ? defecto : Number(v);
    if (!Number.isInteger(n) || n < min || n > max) throw new Error(`Valor fuera de rango: ${String(v)}.`);
    return n;
  };
  const txt = (v: unknown, max: number, defecto = "") => String(v ?? defecto).slice(0, max);
  const obligatorio = (v: unknown, max: number, que: string) => {
    const s = txt(v, max).trim();
    if (!s) throw new Error(`Hay un registro sin ${que}.`);
    return s;
  };
  const id = (v: unknown) => num(v, 0, 1, Number.MAX_SAFE_INTEGER);
  const propio = (x: Registro) => id(x.id ?? x.localId);
  const fecha = (v: unknown) => {
    const s = String(v);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(s) || Number.isNaN(enUtc(s).getTime()) || aIso(enUtc(s)) !== s) throw new Error(`Fecha no válida: ${s}.`);
    return s;
  };
  const uno = (v: unknown, opciones: string[], defecto: string) => opciones.includes(String(v)) ? String(v) : defecto;
  const demo = (x: Registro) => (x.isDemo ?? x.is_demo) === true;
  const sinRepetir = <T extends { localId: number }>(xs: T[]) => {
    if (new Set(xs.map((x) => x.localId)).size !== xs.length) throw new Error("Hay registros repetidos.");
    return xs;
  };

  const s = raiz.settings as Registro | undefined;
  const dias = [...new Set(txt(s?.workingDaysCsv, 30).split(",").map(Number).filter((n) => n >= 1 && n <= 7))].sort().join(",");
  const pin = txt(s?.pinCode, 20);
  return {
    clients: sinRepetir(lista("clients").map((c) => ({
      localId: propio(c), name: obligatorio(c.name, 120, "nombre"), phone: txt(c.phone, 40), notes: txt(c.notes, 1000),
      memberSince: txt(c.memberSince, 40), avatarUrl: txt(c.avatarUrl, 1024),
      baseVisitsCount: num(c.baseVisitsCount, 0, 0, 100000), baseTotalSpent: num(c.baseTotalSpent, 0, 0, 100000000),
      archived: (c.isArchived ?? c.archived) === true, isDemo: demo(c),
    }))),
    services: sinRepetir(lista("services").map((x) => ({
      localId: propio(x), name: obligatorio(x.name, 120, "nombre"), durationMinutes: num(x.durationMinutes, 60, 5, 600),
      price: num(x.price, 0, 0, 10000000), active: (x.isActive ?? x.active) !== false, imageKey: txt(x.imageKey, 60), isDemo: demo(x),
    }))),
    appointments: sinRepetir(lista("appointments").map((a) => ({
      localId: propio(a), clientId: id(a.clientId), serviceId: id(a.serviceId), dateIso: fecha(a.dateIso),
      startHour: num(a.startHour, 9, 0, 23), startMinute: num(a.startMinute, 0, 0, 59), durationMinutes: num(a.durationMinutes, 60, 5, 600),
      price: num(a.price, 0, 0, 10000000), status: uno(a.status, Object.keys(ESTADOS), "CONFIRMADA"),
      paymentStatus: uno(a.paymentStatus, ["PENDIENTE", "PAGADO"], "PENDIENTE"),
      paymentMethod: uno(a.paymentMethod, Object.keys(METODOS), "EFECTIVO"), notes: txt(a.notes, 1000), isDemo: demo(a),
    }))),
    timeBlocks: sinRepetir(lista("timeBlocks").map((b) => ({
      localId: propio(b), dateIso: fecha(b.dateIso), startHour: num(b.startHour, 0, 0, 23), startMinute: num(b.startMinute, 0, 0, 59),
      endHour: num(b.endHour, 23, 0, 23), endMinute: num(b.endMinute, 59, 0, 59),
      reason: txt(b.reason, 200).trim() || "Horario bloqueado", fullDay: (b.isFullDay ?? b.fullDay) === true, isDemo: demo(b),
    }))),
    settings: s ? {
      businessName: txt(s.businessName, 100).trim() || "BELFOSA NAILS", currencyLabel: txt(s.currencyLabel, 40) || "Pesos (RD$)",
      pinCode: /^\d{4,6}$/.test(pin) ? pin : PIN_DE_FABRICA,
      openHour: num(s.openHour, 9, 0, 23), openMinute: num(s.openMinute, 0, 0, 59), closeHour: num(s.closeHour, 19, 0, 23), closeMinute: num(s.closeMinute, 0, 0, 59),
      lunchStartHour: num(s.lunchStartHour, 13, 0, 23), lunchStartMinute: num(s.lunchStartMinute, 0, 0, 59),
      lunchEndHour: num(s.lunchEndHour, 14, 0, 23), lunchEndMinute: num(s.lunchEndMinute, 0, 0, 59), bufferMinutes: num(s.bufferMinutes, 15, 0, 180),
      workingDaysCsv: dias || "1,2,3,4,5,6", notificationsEnabled: s.notificationsEnabled !== false, lastBackupLabel: txt(s.lastBackupLabel, 80, "Restaurado"),
    } : null,
  };
}
