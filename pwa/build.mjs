// Genera dist/ para una plataforma, tras comprobar tipos y pruebas: npm ci && node build.mjs
// BASE_PATH = subruta de publicación ("/" en Netlify y Cloudflare, "/BELFOSA-NAILS/" en GitHub Pages).
// EMULADOR=1 conecta con los emuladores locales de Firebase en lugar del proyecto real.
import { execFileSync } from "node:child_process";
import { createHash } from "node:crypto";
import { cpSync, mkdirSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from "node:fs";
import { basename, join } from "node:path";
import { build } from "esbuild";

const root = import.meta.dirname;
const dist = join(root, "dist");
const base = process.env.BASE_PATH || "/";
if (!/^\/([\w.-]+\/)*$/.test(base)) {
  throw new Error(`BASE_PATH debe empezar y terminar en "/": ${base}`);
}

for (const args of [["node_modules/typescript/bin/tsc"], ["--test", "test/*.test.ts"]]) {
  execFileSync(process.execPath, args, { cwd: root, stdio: "inherit" });
}

function replaceOnce(file, search, replacement) {
  const text = readFileSync(join(dist, file), "utf8");
  if (text.split(search).length !== 2) throw new Error(`${file}: se esperaba exactamente un "${search}"`);
  writeFileSync(join(dist, file), text.replace(search, replacement));
}

rmSync(dist, { recursive: true, force: true });
mkdirSync(dist);
for (const item of ["index.html", "manifest.webmanifest", "manifest.json", "sw.js", "icons", "splash", "img"]) {
  cpSync(join(root, item), join(dist, item), { recursive: true });
}

// El código en el nombre evita que una página nueva cargue un programa antiguo.
const { metafile } = await build({
  absWorkingDir: root,
  entryPoints: { app: "app.js", estilos: "styles.css" },
  outdir: "dist",
  entryNames: "[name]-[hash]",
  bundle: true,
  minify: true,
  loader: { ".ttf": "file" },
  assetNames: "[name]-[hash]",
  format: "esm",
  target: ["es2022", "safari16"],
  define: { __EMULADOR__: String(process.env.EMULADOR === "1") },
  metafile: true,
});
const generados = Object.keys(metafile.outputs).map((file) => basename(file));
const js = generados.find((file) => file.endsWith(".js"));
const css = generados.find((file) => file.endsWith(".css"));
replaceOnce("index.html", "./app.js", `./${js}`);
replaceOnce("index.html", "./styles.css", `./${css}`);
replaceOnce("sw.js", '  "./manifest.webmanifest",', `  ${[...generados, ...readdirSync(join(root, "img")).map((f) => `img/${f}`)].map((f) => `"./${f}",`).join("\n  ")}\n  "./manifest.webmanifest",`);

// Con <base>, los recursos "./" cargan bien también desde rutas internas como /clientas/5.
replaceOnce("index.html", '<meta charset="UTF-8">', `<meta charset="UTF-8">\n  <base href="${base}">`);

// La versión de caché cambia sola cuando cambia cualquier archivo publicado.
const hash = createHash("sha256");
for (const file of readdirSync(dist, { recursive: true }).sort()) {
  if (statSync(join(dist, file)).isFile()) hash.update(readFileSync(join(dist, file)));
}
const version = hash.digest("hex").slice(0, 12);
replaceOnce("sw.js", '"dev"', `"${version}"`);

console.log(`dist/ listo · base ${base} · versión ${version}`);
