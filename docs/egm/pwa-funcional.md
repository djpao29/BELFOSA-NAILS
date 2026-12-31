# PWA funcional: sesión, agenda y clientas

* **Autor:** PAULINO PEREZ (redactado con Claude Code)
* **Fecha:** 2026-12-22
* **Estado:** aprobado por el autor el 2026-12-22, con las opciones propuestas de D1 a D5. En curso: etapa 0.

## El problema

La PWA está publicada en Netlify, GitHub Pages y Cloudflare Pages, pero solo muestra una pantalla de instalación. Quien la abre no puede consultar ni registrar nada. La app Android sí funciona y guarda una copia de sus datos en Firebase. En un iPhone o en una computadora no hay forma de trabajar con esos datos.

## Resumen

La PWA permitirá entrar con la misma cuenta de Google que se usa en Android y trabajar con los mismos datos: ver la agenda por día, crear y modificar citas, registrar su pago y gestionar clientas. Sin conexión se podrá **consultar** lo ya descargado, pero no guardar cambios.

El punto delicado es que dos programas distintos escribirán en los mismos datos. Buena parte del diseño sirve para que ninguno dañe lo que guardó el otro.

## Objetivos

1. Entrar y salir con Google; la sesión se mantiene al cerrar la app.
2. Ver la agenda de cualquier día con citas, bloqueos y huecos libres.
3. Crear y editar citas con las mismas reglas de disponibilidad que Android.
4. Confirmar, completar o cancelar una cita, registrar su pago y compartir su comprobante.
5. Buscar, crear, editar, archivar y reactivar clientas, y ver su historial.
6. Consultar sin conexión lo ya descargado.
7. Mantener un solo código para las tres plataformas.

## Fuera de alcance

* Editar servicios, bloqueos, horario o nombre del negocio. La PWA los lee; se siguen cambiando en Android.
* Pantallas de Inicio e Ingresos, copias JSON y notificaciones.
* Borrar clientas o citas. La PWA archiva clientas y cancela citas.
* Empezar un negocio nuevo desde la PWA. La primera sincronización se hace desde Android.
* PIN. El de Android aparece ya escrito en la pantalla de entrada, así que hoy no protege nada. En la PWA protege la cuenta de Google.
* Correo y contraseña.

## Decisiones que debe aprobar el autor

El documento está redactado con la opción marcada como «propuesta».

**D1. Qué hacer con la app Android.** Hoy Android y la PWA pueden deshacerse cambios mutuamente (ver [Riesgo de Android](#riesgo-de-android)).
* *Propuesta:* corregir Android antes de usar la PWA con datos reales. Requiere un APK nuevo y un diseño aparte. Mientras tanto, la PWA se prueba con una cuenta de prueba.
* *Alternativa:* usar la PWA con datos reales sin tocar Android. Pueden perderse cambios sin aviso, sobre todo si el teléfono pierde la conexión, falla al descargar datos al abrir o importa una copia. Solo es razonable si se deja de editar en Android.

**D2. Qué hacer sin conexión.**
* *Propuesta:* consultar sí, guardar no.
* *Alternativa:* guardar y enviar después. Permite trabajar sin internet, pero dos dispositivos pueden reservar la misma hora y el problema se descubre tarde.

**D3. Con qué se construye.**
* *Propuesta:* TypeScript, Preact y esbuild, con dependencias de npm fijadas.
* *Alternativa:* JavaScript sin herramientas, cargando Firebase desde los servidores de Google. Evita instalar dependencias, pero exige escribir a mano la actualización de pantallas y formularios, y guardar archivos externos para abrir sin conexión.

**D4. Dónde se trabaja con datos reales.** Todas las páginas publicadas bajo `djpao29.github.io` comparten almacenamiento en el navegador: otro proyecto de ese dominio podría leer la sesión y los datos de las clientas.
* *Propuesta:* Netlify como dirección principal y Cloudflare como reserva. GitHub Pages publica el mismo código, pero su dominio no se autoriza en Firebase: muestra un enlace a la dirección principal en lugar del botón de entrar.
* *Alternativa:* permitir la entrada en las tres y no publicar nunca otra página en ese dominio.

**D5. Quién puede usar la base de datos.** Las reglas de seguridad separan a cada persona, pero dejan que cualquier cuenta de Google cree datos en su propia carpeta y gaste la cuota del proyecto. Ya ocurre hoy con Android; una dirección pública lo hace más fácil.
* *Propuesta:* limitar `firestore.rules` a las cuentas del salón, por su identificador de Firebase (no por correo, para no publicar correos en el repositorio). Hay que publicar las reglas y repetirlo por cada cuenta nueva.
* *Alternativa:* dejarlo abierto y crear una alerta de presupuesto. Es lo adecuado si se quiere ofrecer la app a otros salones.

## Recorridos principales

### 1. Entrar por primera vez
* **Dado** que Android ya sincronizó con la cuenta A,
* **cuando** la persona abre la PWA y entra con la cuenta A,
* **entonces** ve la agenda de hoy con sus citas reales.
* Si la nube está vacía, ve qué cuenta usó, cómo cambiarla y la indicación de abrir Android con esa misma cuenta. No puede guardar nada.
* Si hay datos pero faltan los ajustes, la primera subida quedó a medias: se le pide pulsar «Sincronizar» en Android.

### 2. Crear una cita
* **Dado** que hay conexión y al menos una clienta y un servicio activos,
* **cuando** elige clienta, servicio, fecha y hora, y guarda,
* **entonces** la cita queda en Firebase y aparece en Android cuando esté abierto y conectado.
* Si la hora se ocupó mientras tanto, no se guarda y se muestra con quién coincide.

### 3. Modificar algo que cambió en otro dispositivo
* **Dado** que se abrió una cita para editarla,
* **cuando** otro dispositivo modifica datos relacionados con los que esta edición cambia,
* **entonces** no se sobrescribe: se avisa, se muestran los datos actuales y se puede repetir el cambio.

### 4. Abrir sin conexión
* **Dado** que la app ya se usó con conexión,
* **cuando** se abre sin internet,
* **entonces** muestra lo descargado con el aviso «Sin conexión: solo consulta» y los botones de guardar desactivados.
* Una fecha que nunca se descargó dice «No hay datos descargados de este día», nunca «No tienes citas».

### 5. Cerrar sesión
* **Cuando** la persona cierra sesión,
* **entonces** se borran los datos de clientas y citas guardados en ese dispositivo.

## Plan técnico

```text
 Teléfono Android ──(Room + copia)──┐
                                    ▼
                           Firebase: Auth + Firestore
                           /users/{uid}/clients, services,
                           appointments, timeBlocks, settings/salon
                                    ▲
 PWA (3 direcciones, 1 código) ─────┘
   pantallas → reglas (cálculo puro) → datos (única parte que habla con Firebase)
```

### Inicio de sesión

Se empieza con la ventana emergente de Google (`signInWithPopup`). La redirección necesita que la página de ayuda de Firebase esté en el mismo dominio que la app; [Firebase lo exige](https://firebase.google.com/docs/auth/web/redirect-best-practices) para Safari 16.1+, Firefox 109+ y Chrome 115+. Netlify puede servirla con una regla de reenvío. GitHub Pages no puede.

No se sabe si la ventana funciona en un iPhone con la app instalada. En la [etapa 0](#etapas) se prueba en un teléfono real, por este orden, y se elige la primera vía que funcione:

1. Ventana emergente.
2. Redirección, con la página de ayuda servida desde Netlify.
3. Google Identity Services con `signInWithCredential`. Necesita un identificador de cliente OAuth y direcciones autorizadas en Google Cloud.

Si ninguna funciona, se detiene el trabajo y decide el autor; una salida sería usar la PWA en Safari sin instalarla.

### Lectura de datos

Firestore guarda en el dispositivo lo que descarga (`persistentLocalCache`, con varias pestañas y sin límite de tamaño para que no descarte datos antiguos). No hace falta una base IndexedDB propia. Se escucha en tiempo real:

| Datos | Qué se descarga |
| --- | --- |
| Ajustes, servicios, bloqueos, clientas | Todo |
| Citas para la agenda | Desde 7 días antes de hoy, sin límite futuro. Al ir a una semana anterior, la fecha inicial retrocede a ese lunes |
| Historial de una clienta | Solo sus citas, al abrir su ficha |

**Por qué no todas las citas.** La cuota gratuita es de [50,000 lecturas diarias](https://firebase.google.com/docs/firestore/quotas) y cada documento descargado cuenta. Con cifras supuestas de 300 clientas, 60 citas próximas y 3,000 históricas, cada apertura cuesta unas 400 lecturas con este diseño y unas 3,400 descargándolo todo. Además, Android lee todo dos veces al abrirse y cada subida completa hace que la PWA vuelva a leer lo que tenga abierto. Por eso los totales aparecen en la ficha y no en la lista. Si el número real de citas es pequeño, se puede simplificar y descargar todo.

**Cómo se sabe qué está descargado.** Cuando el servidor confirma la consulta de la agenda, se guarda en el dispositivo la fecha inicial más antigua confirmada. Sin conexión, las fechas anteriores a ella muestran «No hay datos descargados de este día». El historial y los totales de una clienta solo se muestran con respuesta del servidor; sin conexión dicen «Historial disponible con conexión».

Los registros de demostración (`isDemo`) no se muestran ni cuentan, tampoco los bloqueos. Android sí muestra las citas de demostración y respeta los bloqueos de día completo de demostración; es una diferencia aceptada. Si una cita real usa un servicio o clienta de demostración, su nombre sí se muestra.

### Escritura de datos

Toda escritura es una transacción de Firestore. Las transacciones necesitan conexión, de modo que no quedan cambios en espera.

**Identificadores.** Android exige que cada documento se llame igual que su número `localId`. La PWA genera un entero basado en la hora actual, exacto en JavaScript y válido como `Long` en Android. Es miles de millones de veces mayor que los números correlativos actuales. Cuando Android recibe uno, sigue contando desde él; la PWA avanza mil números por cada milisegundo, así que siempre va por delante. Dos teléfonos Android sin conexión pueden repetir números entre sí; ya ocurre hoy.

**Crear.** El formulario conserva su identificador al reintentar. Si el documento ya existe con el mismo contenido, se da por guardado. Si coincide con el envío anterior de este mismo formulario, se modifica con lo nuevo. En cualquier otro caso se avisa de un conflicto y no se escribe.

**Modificar.** La transacción lee el documento y compara con lo que se vio al abrir el formulario:
* En una cita, todos los campos salvo las notas forman un grupo. Si otro dispositivo cambió cualquiera de ellos, no se guarda y se avisa. Así no se mezclan, por ejemplo, un cambio de hora y un cambio de servicio que juntos se solapan.
* En las notas y en las clientas se compara solo cada campo que se cambia.
* Si el servidor ya tiene los valores deseados, se da por guardado. Esto cubre los reintentos.

Solo se escriben los campos cambiados y `updatedAt`. No se usa `updatedAt` para detectar conflictos porque Android lo renueva en todos los registros al sincronizar.

**Reserva de hora.** Se comprueba al crear, al cambiar fecha, hora o servicio, y al volver a confirmar una cita cancelada. Una cancelada no se puede editar hasta volver a confirmarla. La transacción sigue este orden, y lo repite entero si Firestore la reintenta:
1. Leer con `transaction.get` los ajustes, la clienta, el servicio y la cita. Clienta y servicio deben existir; en una cita nueva, además, estar activos.
2. Pedir las citas y bloqueos de ese día con `getDocsFromServer`. Las transacciones web no admiten consultas, y `getDocs` podría responder con datos guardados en el dispositivo.
3. Validar, excluyendo la propia cita. Al crear o cambiar de servicio se usan el precio y la duración recién leídos; si no son los que se mostraban, se avisa sin guardar.
4. Guardar la cita y renovar `settings/salon.updatedAt`. Si dos PWA reservan a la vez, ambas dependen de ese documento: Firestore repite una y esta ve la hora ocupada. Por eso los ajustes se leen antes que el día.

Android no participa en esta comprobación. Un teléfono sin conexión puede reservar una hora ya ocupada y el choque aparecerá cuando se conecte. La agenda señala en rojo las citas que se solapan para que se corrijan.

**Primera sincronización.** Si no existe `settings/salon`, la PWA no permite escribir. Android hace su primera subida automática solo si encuentra la nube vacía; una clienta creada antes desde la PWA la impediría.

**Sin respuesta.** Si el guardado tarda más de 15 segundos, se avisa de que no se pudo confirmar y se ofrece reintentar.

### Reglas del negocio

Se trasladan de `SalonUiState` en `app/src/main/java/com/example/viewmodel/BelfosaViewModel.kt` a funciones puras, con los mismos textos. Las comprobaciones de una hora se hacen en este orden:

| Comprobación | ¿Se puede autorizar? |
| --- | --- |
| Hora o duración inválida, o termina después de medianoche | No |
| Coincide con otra cita no cancelada | No |
| Coincide con un bloqueo de parte del día | No |
| Día bloqueado completo | Sí |
| Día no laboral | Sí |
| Empieza antes de abrir o termina después de cerrar | Sí |

El formulario ofrece horas sugeridas (9:00, 10:00, 11:30, 14:00, 15:00, 16:30, 17:30 y 18:30) o escribir la hora a mano. El interruptor «Autorización de administradora» aparece solo en el modo manual y cuando el motivo se puede autorizar; al guardar se pide confirmación.

**Estados de una cita:**

| Estado | Ocupa hora | Acciones |
| --- | --- | --- |
| Pendiente | Sí | Confirmar, completar, cancelar, cobrar (pasa a Completada) |
| Confirmada | Sí | Completar, cancelar, cobrar (sigue Confirmada) |
| Completada | Sí | Volver a confirmar, cancelar, cobrar |
| Cancelada | No | Volver a confirmar, si la hora sigue libre |

Una cita nueva empieza Confirmada y sin pagar. Un pago registrado no se puede deshacer, como en Android. Android sí permite cobrar o completar una cancelada; la PWA no.

* **Huecos de la agenda:** los tramos libres entre la apertura y el cierre se dividen en huecos de hasta 60 minutos y se descartan los menores de 45. Con apertura a las 9:00 y una cita de 11:00 a 12:00, salen 9:00–10:00, 10:00–11:00, 12:00–13:00 y así hasta el cierre.
* **Días bloqueados o no laborales:** no se ofrecen huecos y se muestra el motivo, junto con las citas que haya. Android oculta esas citas; la PWA no, porque se pueden autorizar citas en esos días.
* **Precio y duración:** se copian del servicio al crear la cita o al cambiar de servicio. En otra edición se conservan. Android los vuelve a copiar en cada edición, lo que puede cambiar el importe de una cita ya pagada; la PWA no repite ese comportamiento.
* **Ficha de clienta:** visitas = `baseVisitsCount` + citas completadas. Total = `baseTotalSpent` + precio de las completadas o pagadas. Los dos campos son saldos anteriores guardados en la clienta.
* **Archivar:** siempre archiva, aunque no haya historial. Android borra en ese caso.
* **Comprobante:** el mismo texto que `formatReceiptText` en `Formatters.kt`.
* **Clientas:** el nombre es obligatorio. Si una cita apunta a una clienta o servicio que ya no existe, se muestra «Clienta» o «Servicio».
* **Fechas:** se usa la fecha local del dispositivo, nunca UTC.

Android guarda la hora de almuerzo y el tiempo entre citas, pero no los usa al validar. La PWA hará lo mismo. Cambiarlo sería una decisión aparte, para las dos apps.

### Pantallas

Navegación: **Agenda**, **Clientas** y **Cuenta**, abajo en teléfonos y al lado desde 600 px. No se muestran secciones sin función.

| Ruta | Contenido |
| --- | --- |
| `agenda` (inicial) | Semana, día elegido, citas, bloqueos y huecos |
| `nueva-cita`, `citas/{id}/editar` | Formulario, incluida clienta nueva rápida |
| `citas/{id}` | Detalle, estado, pago, comprobante para compartir |
| `clientas` | Buscador, activas y archivadas |
| `clientas/{id}` | Datos, totales, historial, editar, archivar, reservar |
| `cuenta` | Correo, estado de conexión, instalar, cerrar sesión |

Una ruta desconocida lleva a la agenda. Se siguen los colores y maquetas de `design/`; si contradicen la app Android, manda Android. Las tipografías se copian de la app para que funcionen sin conexión, y los iconos son SVG incluidos en el código. Controles de 48 px como mínimo, uso con teclado, etiquetas en los campos y avisos anunciados a lectores de pantalla. La guía de instalación actual pasa a la pantalla de acceso y a Cuenta.

### Compilación y publicación

`build.mjs` seguirá generando `dist/` y añadirá un paso de esbuild que produce un archivo JavaScript y uno CSS con un código en el nombre. Ese código evita que una página nueva cargue un programa antiguo. Antes de compilar comprueba los tipos y ejecuta las pruebas de las reglas del negocio, así que un fallo impide publicar en cualquiera de las plataformas. Ambos se añaden a la lista que el Service Worker guarda para abrir sin conexión. `BASE_PATH` sigue siendo la única diferencia al compilar. Las rutas internas siguen abriendo la app como hoy: redirección en Netlify, automático en Cloudflare y `404.html` en GitHub Pages.

Netlify y Cloudflare instalan las dependencias al encontrar `package-lock.json` en `pwa/`. En GitHub se añade `npm ci`.

## Riesgo de Android

Comprobado en `BelfosaViewModel.kt` y `data/FirestoreSyncRepository.kt`. Hoy casi no se nota porque un solo teléfono escribe; una segunda app lo vuelve frecuente.

**Android puede deshacer cambios de la PWA:**
* `pushLocalSnapshotToCloud` sube todos los registros locales y sustituye sus campos en la nube. Se ejecuta al recuperar conexión con cambios pendientes, al sincronizar a mano, al importar una copia, al cerrar sesión y cuando la nube está vacía.
* Si falla la descarga al abrir, Android anota un cambio pendiente aunque nadie haya editado nada. La siguiente reconexión sube la copia completa, quizá antigua.
* Una edición normal con conexión envía todos los campos de esa cita, no solo los cambiados.

**La PWA puede hacer que Android pierda ediciones propias:**
* Cada aviso de la nube reemplaza en el teléfono toda la lista recibida, sin respetar lo editado sin conexión. Ejemplo: el teléfono cambia la cita A sin internet y la PWA cambia la B. Al reconectar, el aviso puede restaurar la A antigua antes de que se suba la nueva.

**Otros límites:**
* Los avisos no eliminan clientas, servicios ni citas que ya no están en la nube. Por eso la PWA no borra.
* La cuenta de pendientes está solo en memoria. Si Android se cierra sin conexión, al abrir puede perder ediciones.

La PWA no puede evitar esto por sí sola. La corrección de D1 debe lograr en Android:
1. guardar en el teléfono qué registros están pendientes;
2. que los avisos y la descarga inicial no toquen los pendientes;
3. subir solo los campos modificados y detectar conflictos;
4. no anotar pendientes cuando solo falló una descarga;
5. que importar una copia pida confirmación antes de sustituir datos de la nube.

El APK nuevo debe firmarse con la **misma clave** que el instalado. Con otra habría que desinstalar la app, y eso borra los datos que no se hayan subido.

## Alternativas consideradas

Ninguna ha sido rechazada todavía por el autor; estos son los motivos de la propuesta.

* **Numeración correlativa como Android.** Más sencilla, pero dos dispositivos obtendrían el mismo número y una cita pisaría a otra.
* **Identificadores de texto propios de Firestore.** No coinciden nunca, pero Android y las reglas exigen números.
* **Guardar cambios sin conexión.** Ver D2.
* **Base IndexedDB propia con cola de envío**, como plantean `indexedDb.ts` y `syncAdapter.ts`. Permite más control, pero repite lo que ya hace Firestore y obliga a resolver conflictos a mano.
* **Redirección como primera opción.** Evita ventanas bloqueadas, pero no funciona en GitHub Pages y añade configuración. Queda como segunda vía.
* **React.** Es más conocido, pero ocupa más y no aporta nada que estas pantallas necesiten.
* **Una sola plataforma.** Es lo más sencillo, pero el autor pidió las tres. D4 reduce el coste.

## Seguridad y privacidad

* La configuración web de Firebase identifica el proyecto, no da acceso. [Firebase indica](https://firebase.google.com/docs/projects/api-keys) que puede estar en el código. El acceso lo deciden el inicio de sesión y `firestore.rules`. No se añade ninguna clave privada.
* `firestore.rules` ya limita cada carpeta a su dueño y acepta las escrituras de este diseño. D5 decide si se restringe más. No sabemos si la versión publicada en Firebase es la del repositorio.
* La copia local contiene nombres, teléfonos y notas. Al cerrar sesión se borra; Firebase advierte que ese borrado no es irrecuperable para alguien con acceso avanzado al dispositivo. La pantalla de acceso avisará de no usar equipos compartidos.
* Los ajustes incluyen el PIN de Android en texto legible y quedan en la copia local. La PWA no lo muestra.
* Cada dirección es una instalación separada: hay que entrar en cada una, aunque los datos de Firebase son los mismos.

## Publicación y vuelta atrás

Se trabaja en una rama. Lo que llega a `main` se publica en las tres plataformas. Para volver atrás se revierte el cambio; los datos conservan el mismo formato y siguen siendo válidos para Android. El Service Worker reemplaza la versión anterior. Si se volviera a la pantalla de instalación, esa versión debe borrar la sesión y la copia local, porque ya no habría botón para cerrar sesión.

## Lo que falta confirmar

Todo depende del autor, en sus cuentas y teléfonos. Los puntos 1 y 2 son necesarios para empezar la etapa 0; los demás se resuelven durante ella.

1. Registrar una app web en Firebase y copiar su configuración.
2. Autorizar en Firebase Authentication los dominios de D4 y la dirección de prueba.
3. Confirmar que las reglas publicadas coinciden con el repositorio. Si son anteriores a `archived` e `isDemo`, rechazarán los guardados.
4. Decir cuántas citas y clientas hay.
5. Comprobar si la base de datos, que no es la predeterminada del proyecto, tiene cuota gratuita. Firebase permite [una base gratuita por proyecto](https://firebase.google.com/docs/firestore/quotas). Si no la tiene, cada lectura se cobra y conviene crear una alerta de presupuesto antes de publicar.
6. Probar la entrada con Google en un iPhone real con la app instalada.

## Plan de implementación detallado

### Etapas

No se empieza hasta que D1–D5 estén aprobadas.

| Etapa | Archivos | Termina cuando |
| --- | --- | --- |
| **0. Entrada** | `package.json`, `package-lock.json`, `.node-version`, `tsconfig.json`, `build.mjs`, `index.html`, `sw.js`, `main.tsx`, `firebase.ts`, `sesion.ts`, `Acceso.tsx` mínima | Se entra, se lee `settings/salon` y se sale en un iPhone y un Android reales. Solo se detiene si fallan las tres vías |
| **1. Reglas y datos** | `tipos.ts`, `reglas.ts`, `datos.ts`, pruebas | Pasan las pruebas de reglas y del emulador |
| **2. Agenda y citas** | `componentes.tsx`, `estilos.css`, `Agenda.tsx`, `FormularioCita.tsx`, `DetalleCita.tsx` | Recorridos 1 a 4 |
| **3. Clientas y Cuenta** | `Clientas.tsx`, `DetalleClienta.tsx`, `Cuenta.tsx`, `Acceso.tsx` final | Recorrido 5 y gestión de clientas |
| **4. Publicación** | README, workflow, reglas si se aprueba D5 | Verificación completa. Con la propuesta de D1, no se fusiona con `main` hasta que el APK corregido esté instalado |

Las etapas 0 a 3 se publican solo en `pruebas--belfosa-nails-pwa.netlify.app`, desde la rama `pruebas`, con una cuenta de Google de prueba. Hay que activar la publicación de esa rama en Netlify. La dirección se retira de los dominios autorizados al acabar la etapa 4.

**Cambios según la vía de entrada elegida:**

| Vía | Cambios |
| --- | --- |
| Ventana emergente | Ninguno más |
| Redirección | En `netlify.toml`, antes de la regla `/*`: `/__/auth/*` → `https://<authDomain>/__/auth/:splat` con estado 200. `authDomain` pasa a ser el dominio de Netlify y se registra su dirección de retorno en Google Cloud. `sw.js` ignora `/__/`. Cloudflare queda sin entrada, porque no lee `netlify.toml` |
| Google Identity Services | `sesion.ts` carga el script de Google y usa su credencial. Identificador de cliente y orígenes en Google Cloud |

### Archivos

| Archivo | Acción | Qué cambia y por qué |
| --- | --- | --- |
| `pwa/package.json`, `pwa/package-lock.json` | Crear | `"type": "module"`. `firebase` 13.5.1, `preact` 11.3.0; desarrollo: `esbuild` 0.28.2, `typescript` 7.1.2, `@firebase/rules-unit-testing` 6.0.0, `@types/node` 24. Scripts `build`, `test` y `test:emulator`; este último usa `npx firebase-tools` en su versión 16.0.1 para no instalarlo en cada publicación |
| `pwa/.node-version` | Crear | Node 24, igual en todas las plataformas. Permite ejecutar pruebas en TypeScript con `node --test`, sin otra herramienta |
| `pwa/tsconfig.json` | Crear | `strict`, `noEmit`, `allowImportingTsExtensions`, `erasableSyntaxOnly`, `verbatimModuleSyntax`, `jsx: react-jsx`, `jsxImportSource: preact`; incluye `src` y `test` |
| `pwa/build.mjs` | Modificar | Ejecuta `tsc --noEmit`, las pruebas de `reglas.test.ts` y esbuild; inserta los nombres en `index.html` y en la lista de `sw.js` |
| `pwa/index.html` | Modificar | Queda como contenedor: metadatos e iconos actuales, `#app` y mensaje sin JavaScript |
| `pwa/sw.js` | Modificar | Lista de archivos generada; retira `sync`, `push` y `notificationclick`, que no se usan |
| `pwa/src/main.tsx` | Crear | Arranque, rutas según `<base>`, registro del Service Worker, sesión |
| `pwa/src/firebase.ts` | Crear | Configuración web, base de datos con nombre, caché local. Pasa la base y el usuario a `crearDatos`. Incluye los datos de `firestoreSyncAdapter.ts`. Las direcciones admitidas están en `entorno.ts`: `belfosa-nails-pwa.netlify.app`, `belfosa-nails-pwa.pages.dev`, `pruebas--belfosa-nails-pwa.netlify.app` y `localhost` (más `djpao29.github.io` si se elige la alternativa de D4) |
| `pwa/src/sesion.ts` | Crear | `entrar()`, `salir()`, `observarSesion(cb)`. Sustituye a `authAdapter.ts` |
| `pwa/src/entorno.ts`, `pwa/test/entorno.test.ts` | Crear | Direcciones desde las que se puede entrar y mensajes de error de la entrada, con su prueba |
| `pwa/src/instalacion.ts` | Crear | Botón y guía de instalación |
| `firebase.json` | Modificar | Añade el emulador de Authentication |
| `pwa/src/tipos.ts` | Crear | Tipos con los nombres exactos de Firestore (`archived`, `active`, `fullDay`) |
| `pwa/src/datos.ts` | Crear | Lecturas en tiempo real y transacciones descritas arriba. No importa `firebase.ts`, para poder probarse en Node |
| `pwa/src/reglas.ts` | Crear | Validación, huecos, horas sugeridas, estadísticas, formatos y comprobante |
| `pwa/src/pantallas/Acceso.tsx`, `Agenda.tsx`, `FormularioCita.tsx`, `DetalleCita.tsx`, `Clientas.tsx`, `DetalleClienta.tsx`, `Cuenta.tsx` | Crear | Una por ruta |
| `pwa/src/componentes.tsx`, `pwa/src/estilos.css` | Crear | Navegación, avisos, diálogos y formulario de clienta compartidos; estilos de marca |
| `pwa/src/db/indexedDb.ts`, `pwa/src/services/*.ts` | Eliminar | Contratos que nunca se cargan y que este diseño sustituye |
| `pwa/test/reglas.test.ts` | Crear | Casos de `BelfosaManualTimeBookingTest.kt` 1 a 6; totales, archivado y comprobante de `BelfosaClientAndBusinessTest.kt`; exclusión de demostración de `BelfosaProductionCleanupTest.kt` |
| `pwa/test/datos.test.ts` | Crear | `crearDatos` contra el emulador con `firestore.rules` real, usando `connectFirestoreEmulator` y un usuario simulado |
| `firestore.test.js` → `pwa/test/firestore-rules.test.cjs` | Mover | En la raíz no hay `package.json` y no encontraría sus dependencias. Se ajusta la ruta de las reglas; el resto no cambia |
| `pwa/fonts/alata.ttf`, `pwa/fonts/instrument_sans.ttf` | Crear | Copias de `app/src/main/res/font/`. Se añaden a la copia de `build.mjs` y a la lista de `sw.js` |
| `.github/workflows/deploy-pwa.yml` | Modificar | `actions/setup-node` con `node-version-file: pwa/.node-version` y `npm ci` antes de compilar; se quita el comentario que dice que no hay dependencias |
| `firestore.rules` | Modificar | Solo si se aprueba la propuesta de D5: `isOwner` exige además `request.auth.uid in [...]`. Se añaden a la lista los identificadores de las pruebas solo en una copia usada por el emulador, y un caso de cuenta no permitida. El autor publica las reglas |
| `pwa/README.md`, `.gitignore` | Modificar | Uso, dominios autorizados, corrección sobre la redirección; ignorar `node_modules` |

`netlify.toml` solo cambia si se elige la redirección. El manifiesto no cambia: los accesos directos existentes (`nueva-cita`, `agenda`, `clientas`) coinciden con las rutas.

**Referencia de cada pantalla.** Se copian textos y campos de la pantalla Android indicada (`app/src/main/java/com/example/ui/screens/`), con estas diferencias:

| Pantalla | Android | Diferencias y destino |
| --- | --- | --- |
| `Acceso` | `AuthScreen` | Solo Google. Guía de instalación y aviso de equipos compartidos |
| `Agenda` | `AgendaScreen` | Sin botón de bloquear horarios. Señala solapes |
| `FormularioCita` | `NuevaCitaScreen` | Sin registros de demostración. Al guardar, va al detalle de la cita |
| `DetalleCita` | `DetalleCitaScreen` | Acciones según la tabla de estados. Compartir con el menú del dispositivo o copiar el texto |
| `Clientas` | `ClientasScreen` | Sin totales ni última visita en la lista. Archivar en lugar de eliminar |
| `DetalleClienta` | `DetalleClientaScreen` | Totales solo con conexión |
| `Cuenta` | (nueva) | Correo, conexión, instalar, cerrar sesión |

Todas tienen cuatro estados: cargando, vacío, sin conexión y error con botón de reintentar. Los detalles añaden «no encontrada», con enlace a la lista.

### Contratos

```text
nuevoId(): number                        // Date.now() * 1000 + aleatorio(0..999)

crearDatos(db, uid) → {
  // Lecturas. Cada una devuelve una función para dejar de escuchar.
  observarAjustes(cb), observarServicios(cb), observarBloqueos(cb), observarClientas(cb)
  observarCitasDesde(fecha, cb)          // where dateIso >= fecha
  observarHistorial(clientId, cb)        // where clientId ==, se ordena en el dispositivo
  //   cb({ datos, confirmado, error })  confirmado = respuesta del servidor

  // Escrituras
  crear(coleccion, id, campos, envioAnterior?)          → Resultado
  modificar(coleccion, id, vistos, cambios)             → Resultado
  guardarCita(id, { vistos?, envioAnterior?, campos, autorizado }) → Resultado
      // única vía al crear una cita, cambiar fecha, hora o servicio, o reactivar una cancelada
}

Resultado =
  | { tipo: 'guardado' }
  | { tipo: 'conflicto', actual }        // cambió la cita, la clienta o el servicio
  | { tipo: 'hora-no-disponible', validacion }
  | { tipo: 'sin-conexion' }             // navigator.onLine es falso, o error unavailable
  | { tipo: 'sin-confirmar' }            // 15 s sin respuesta, o errores aborted / failed-precondition
  | { tipo: 'sin-ajustes' }              // falta settings/salon
  | { tipo: 'no-existe' }                // cita, clienta o servicio borrados o inactivos
  | { tipo: 'rechazado', codigo }        // cualquier otro error, p. ej. permission-denied

validarHorario({ citas, bloqueos, ajustes, clientas }, { fecha, hora, minuto, duracion, excluirId, autorizado })
  → { valido, motivo, mensaje, autorizable }
motivo = NONE | INVALID_TIME | OVERLAP_APPOINTMENT | BREAK_OR_BLOCK |
         FULL_DAY_BLOCK | NON_WORKING_DAY | OUTSIDE_HOURS   // nombres de Android

lineaDelDia({ citas, bloqueos, ajustes }, fecha) → tramos: cita | cerrado(motivo) | libre
solapadas(citas) → identificadores que coinciden en hora
```

Un resultado que llega después de los 15 segundos se ignora: la lectura en vivo mostrará el cambio. Dos contenidos son iguales si coinciden todos los campos de la tabla siguiente. La fecha inicial confirmada se guarda en `localStorage` con la clave `belfosa:desde:{uid}`. Ninguna consulta usa `orderBy`, para no necesitar índices compuestos.

Campos al crear. Todos llevan además `userId`, `localId`, `isDemo: false`, y `createdAt` y `updatedAt` con la hora del servidor:

| Colección | Campos |
| --- | --- |
| `clients` | `name`, `phone`, `notes`, `memberSince` (como «dic 2026»), `avatarUrl: ""`, `baseVisitsCount: 0`, `baseTotalSpent: 0`, `archived: false` |
| `appointments` | `clientId`, `serviceId`, `dateIso`, `startHour`, `startMinute`, `durationMinutes`, `price`, `status`, `paymentStatus`, `paymentMethod: "EFECTIVO"`, `notes` |

Los textos se recortan a los límites de `FirestoreModels.kt`, y los campos del formulario no dejan escribir más.

`salir()` cierra Firestore, borra su copia local y la fecha de descarga, y termina la sesión. Si otra pestaña impide borrar, pide cerrarla y lo repite antes de terminar. Al acabar recarga la página, porque una instancia cerrada de Firestore no se puede reutilizar.

### Verificación

* **Reglas del negocio:** cada caso de validación de Android, cambio de día en zona UTC−4, citas autorizadas en domingo y en día bloqueado, visitas y totales, registros de demostración.
* **Emulador:** un identificador grande se acepta como entero; reintentar no duplica ni pierde cambios; una modificación con conflicto no guarda; dos reservas simultáneas de la misma hora dejan solo una; reactivar una cancelada con la hora ocupada falla; un documento antiguo sin `archived` se puede modificar; otra cuenta no puede leer.
* **Navegador:** recorridos 1 a 5 en las rutas `/` y `/BELFOSA-NAILS/`, sin conexión y tras una actualización, en 360 px y en escritorio.
* **Android:** abrir en Android una cita creada por la PWA, editarla y crear otra después. Se hace con una cuenta de Google de prueba, nunca con los datos reales.
* **Manual:** iPhone y Android físicos.

Las pruebas del emulador (`npm run test:emulator` en `pwa/`, que llama a `firebase-tools emulators:exec` con `--config ../firebase.json`) necesitan Java y se ejecutan a mano antes de cada fusión con `main`; no forman parte de la publicación automática.

### Mejoras futuras

Servicios, bloqueos y configuración; Inicio e Ingresos; trabajo sin conexión; copias JSON; notificaciones.

*Redactado con EGM*

## Registro de la etapa 0

- 2026-12-22: probada en Chrome con los emuladores de Firebase (entrar, leer ajustes, abrir sin conexión y salir). App web y dominios registrados en Firebase; la rama `pruebas` se publica en Netlify.
- Pendiente: entrar desde un iPhone y un Android reales con una cuenta de prueba.

## Cambio de base (2026-12-31)

El autor aprobó partir de la PWA 1.2.0 de Google AI Studio (`pwa/app.js`) en lugar de rehacerla con Preact. Sustituye la parte de D3 sobre Preact. Se conservan esbuild, la entrada solo por ventana, el borrado local al salir y la lectura sin conexión.

- Hecho: página, publicación y entrada unidas; botones de las ventanas corregidos. Probado en Chromium con tamaño de iPhone y emuladores de Firebase.
- El autor entró con Google y guardó una clienta desde su iPhone.
- Hecho: horarios disponibles y autorización, editar y detallar citas, cobro por método, comprobante, bloqueos, calendario, historial y reactivación de clientas, edición de servicios, horario, PIN, respaldo y restauración. Diseño copiado de Compose.
- Diferencias con Android a propósito: el horario de apertura y cierre se puede cambiar; una cita autorizada en un día cerrado se ve en la agenda; «Cobrado hoy» suma solo lo pagado; el PIN de fábrica no se pide; el almuerzo, el descanso entre citas y las notificaciones no aparecen porque en Android no tienen efecto en la agenda.
- Los registros nuevos usan un número basado en la hora para no chocar con los de Android.
- Android ya no sube toda su copia: guarda en `pending_changes` lo editado en el teléfono, baja primero la nube y sube solo eso. Si el mismo registro se edita en los dos sitios sin conexión, queda el último que se sincroniza. Lo comprueban `BelfosaSyncTest` y el flujo `android-tests.yml`.
- Pendiente antes de usar datos reales: instalar esa versión de Android en todos los teléfonos y probarla junto a la PWA, y comprobar las reglas de Firestore publicadas.
