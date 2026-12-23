# PWA funcional de BELFOSA NAILS: resumen de requisitos

* **Autor:** PAULINO PEREZ (redactado con Claude Code)
* **Fecha:** 2026-12-22

## Resumen

La PWA publicada solo muestra una pantalla de instalación. Se quiere que permita trabajar: entrar con Google, ver la agenda, crear y modificar citas, registrar pagos y gestionar clientas, con los mismos datos de Firebase que usa la app Android.

## Análisis

El riesgo principal no está en las pantallas, sino en compartir los datos con Android:

1. Android numera los registros por su cuenta en cada teléfono. Si la PWA siguiera la misma numeración, una cita podría escribirse encima de otra.
2. En ciertos momentos Android vuelve a subir **todos** sus registros y puede deshacer cambios hechos en la PWA.
3. Android no aplica los borrados de clientas y citas hechos en la nube.
4. Si la nube está vacía y la PWA escribe primero, Android deja de subir automáticamente lo que tiene guardado.

## Objetivos y exclusiones

* **Dentro:** inicio de sesión, agenda, citas (con pago), clientas, consulta sin conexión, mismo código en las tres plataformas.
* **Fuera de esta entrega:** editar servicios, bloqueos y configuración; ingresos; importar copias; notificaciones; borrar registros.

## Alternativas valoradas

Están en [pwa-funcional.md](pwa-funcional.md#alternativas-consideradas). Son propuestas de quien redacta; el autor todavía no ha elegido.

## Decisiones pendientes del autor

Están en [pwa-funcional.md](pwa-funcional.md#decisiones-que-debe-aprobar-el-autor).
