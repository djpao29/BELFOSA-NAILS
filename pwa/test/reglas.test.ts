import test from "node:test";
import assert from "node:assert/strict";
import * as r from "../src/reglas.ts";

const cita = (x: Partial<r.Cita> = {}): r.Cita => ({ localId: 1, clientId: 1, serviceId: 1, dateIso: "2027-01-04", startHour: 10, startMinute: 0, durationMinutes: 60, price: 1000, status: "CONFIRMADA", paymentStatus: "PENDIENTE", paymentMethod: "EFECTIVO", notes: "", isDemo: false, ...x });
const bloqueo = (x: Partial<r.Bloqueo> = {}): r.Bloqueo => ({ localId: 1, dateIso: "2027-01-04", startHour: 13, startMinute: 0, endHour: 14, endMinute: 0, reason: "Almuerzo", fullDay: false, isDemo: false, ...x });
const ajustes = { openHour: 9, openMinute: 0, closeHour: 19, closeMinute: 0, workingDaysCsv: "1,2,3,4,5,6" };
const datos = (appointments: r.Cita[] = [], timeBlocks: r.Bloqueo[] = []): r.Datos => ({ appointments, timeBlocks, settings: ajustes, clients: [{ localId: 1, name: "Ana" }] });
const LUNES = "2027-01-04", DOMINGO = "2027-01-03";

test("fechas", () => {
  assert.equal(r.diaDeSemana(LUNES), 1);
  assert.equal(r.diaDeSemana(DOMINGO), 7);
  assert.equal(r.sumarDias("2026-12-31", 1), "2027-01-01");
  assert.deepEqual([r.semanaDe(DOMINGO)[0], r.semanaDe(DOMINGO)[6]], ["2026-12-28", DOMINGO]);
  assert.equal(r.cuadriculaDelMes("2027-02").length, 35);
  assert.equal(r.cuadriculaDelMes("2027-05").length, 42);
  assert.equal(r.sumarMeses("2026-12", 1), "2027-01");
  assert.equal(r.fechaLarga(LUNES), "Lunes, 4 de enero");
  assert.equal(r.hora12(0), "12:00 a. m.");
  assert.equal(r.leerHora("24:00"), null);
});

test("una cita nunca se cruza con otra, ni con autorización", () => {
  const d = datos([cita()]);
  assert.equal(r.validarHorario(d, LUNES, 630, 60).valido, false);
  assert.equal(r.validarHorario(d, LUNES, 630, 60, undefined, true).valido, false);
  assert.equal(r.validarHorario(d, LUNES, 660, 60).valido, true, "justo al terminar");
  assert.equal(r.validarHorario(d, LUNES, 540, 60).valido, true, "justo antes");
  assert.equal(r.validarHorario(d, LUNES, 630, 60, 1).valido, true, "editar la propia cita");
  assert.equal(r.validarHorario(datos([cita({ status: "CANCELADA" })]), LUNES, 600, 60).valido, true);
  assert.equal(r.validarHorario(datos([cita({ isDemo: true })]), LUNES, 600, 60).valido, true);
});

test("pausas, días cerrados y horario", () => {
  const pausa = datos([], [bloqueo()]);
  assert.deepEqual([r.validarHorario(pausa, LUNES, 750, 60, undefined, true).valido, r.validarHorario(pausa, LUNES, 750, 60).autorizable], [false, false]);
  for (const [d, dia, inicio] of [[datos([], [bloqueo({ fullDay: true })]), LUNES, 600], [datos(), DOMINGO, 600], [datos(), LUNES, 480], [datos(), LUNES, 1110]] as const) {
    const v = r.validarHorario(d, dia, inicio, 60);
    assert.deepEqual([v.valido, v.autorizable], [false, true], v.mensaje);
    assert.equal(r.validarHorario(d, dia, inicio, 60, undefined, true).valido, true);
  }
  assert.equal(r.validarHorario(datos(), LUNES, 1400, 60, undefined, true).valido, false, "pasa de medianoche");
  assert.equal(r.validarHorario(datos(), LUNES, null, 60, undefined, true).valido, false);
});

test("línea del día", () => {
  const t = r.lineaDelDia(datos([cita()], [bloqueo()]), LUNES).map((x) => `${x.tipo[0]}${x.tipo[1]}${x.desde}-${x.hasta}`);
  assert.deepEqual(t.slice(0, 5), ["li540-600", "ci600-660", "li660-720", "li720-780", "ce780-840"]);
  assert.equal(t.at(-1), "li1080-1140");
  assert.equal(r.lineaDelDia(datos([cita({ dateIso: DOMINGO })]), DOMINGO).filter((x) => x.tipo === "cita").length, 1);
});

test("resumen de clienta", () => {
  const s = r.resumenDeClienta({ localId: 1, baseVisitsCount: 2, baseTotalSpent: 500 }, [cita({ status: "COMPLETADA" }), cita({ localId: 2, paymentStatus: "PAGADO" }), cita({ localId: 3 }), cita({ localId: 4, status: "COMPLETADA", isDemo: true })]);
  assert.deepEqual([s.visitas, s.gastado, s.historial.length], [3, 2500, 4]);
});

test("el respaldo va y vuelve, con los nombres de Android", () => {
  const nube = { clients: [{ docId: "7", userId: "u", localId: 7, name: "Ana", phone: "1", archived: true }], services: [{ localId: 3, name: "Uñas", durationMinutes: 30, price: 5, active: false }], appointments: [cita({ clientId: 7, serviceId: 3 })], timeBlocks: [bloqueo({ fullDay: true })], settings: { ...ajustes, businessName: "Salón", pinCode: "4321" } };
  const archivo = crear();
  function crear() { return JSON.parse(JSON.stringify(r.crearRespaldo(nube))); }
  assert.deepEqual([archivo.version, archivo.clients[0].id, archivo.clients[0].isArchived, archivo.services[0].isActive, archivo.timeBlocks[0].isFullDay], [1, 7, true, false, true]);
  assert.ok(!("userId" in archivo.clients[0]));
  const leido = r.leerRespaldo(JSON.stringify(archivo));
  assert.deepEqual([leido.clients[0]!.localId, leido.clients[0]!.archived, leido.services[0]!.active, leido.appointments[0]!.clientId, leido.timeBlocks[0]!.fullDay, leido.settings!.pinCode], [7, true, false, 7, true, "4321"]);
});

test("un respaldo dañado se rechaza entero", () => {
  const con = (x: object) => JSON.stringify({ format: "belfosa-nails-backup", ...x });
  for (const malo of ["no es json", "null", "{}", con({ clients: [{ id: 1 }] }), con({ clients: [{ id: 1, name: "A" }, { id: 1, name: "B" }] }), con({ appointments: [cita({ dateIso: "2027-02-31" })] }), con({ services: [{ id: 1, name: "A", price: -1 }] })]) assert.throws(() => r.leerRespaldo(malo), malo);
});
