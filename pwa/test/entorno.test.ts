import assert from "node:assert/strict";
import { test } from "node:test";
import { entradaPermitida, mensajeDeEntrada } from "../src/entorno.ts";

test("solo se puede entrar desde los dominios aprobados", () => {
  for (const host of [
    "belfosa-nails-pwa.netlify.app",
    "belfosa-nails-pwa.pages.dev",
    "pruebas--belfosa-nails-pwa.netlify.app",
    "localhost",
  ]) assert.equal(entradaPermitida(host), true, host);

  for (const host of [
    "djpao29.github.io",
    "belfosa-nails-pwa.netlify.app.otro.com",
    "deploy-preview-3--belfosa-nails-pwa.netlify.app",
    "",
  ]) assert.equal(entradaPermitida(host), false, host);
});

test("cerrar la ventana de Google no es un error; bloquearla sí se explica", () => {
  assert.equal(mensajeDeEntrada("auth/popup-closed-by-user"), "");
  assert.equal(mensajeDeEntrada("auth/cancelled-popup-request"), "");
  assert.match(mensajeDeEntrada("auth/popup-blocked"), /ventana/);
  assert.match(mensajeDeEntrada("auth/network-request-failed"), /conexión/);
  assert.match(mensajeDeEntrada("auth/unauthorized-domain"), /dirección/);
  assert.match(mensajeDeEntrada("auth/raro"), /auth\/raro/);
});
