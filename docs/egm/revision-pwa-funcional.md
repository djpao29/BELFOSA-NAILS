# Revisión independiente de `pwa-funcional.md`

* **Fecha:** 2026-12-22
* **Revisores:** cinco agentes EGM con contexto nuevo y solo lectura. Todos leyeron su persona; los cuatro que usan un estándar también lo leyeron.
* **No se ejecutó:** revisión de estructura, de estilo, de contradicciones (inventive catalyst) ni la segunda pasada de simplicidad. Las correcciones de la segunda ronda no se han vuelto a revisar.

| Revisor | Bloqueantes | Importantes | Menores |
| --- | --- | --- | --- |
| Simplicidad y alcance | 0 | 6 | 6 |
| Comprensión | 0 | 11 | 8 |
| Arquitectura | 1 | 9 | 7 |
| Listo para implementar | 2 | 9 | 8 |
| Exactitud frente al código | 0 | 7 | 9 |

Varios hallazgos se repiten entre revisores.

## Hallazgos principales y resolución

| Hallazgo | Resolución |
| --- | --- |
| Android también pierde ediciones propias cuando la PWA escribe, y subir «solo lo modificado» no basta | Riesgo reescrito y cinco requisitos para la corrección (D1) |
| Reintentar podía perder un cambio o chocar con la propia cita | Comparación con el envío anterior y exclusión de la propia cita |
| Cambios simultáneos de campos distintos daban citas inválidas | Todos los campos de la cita salvo las notas se comparan juntos |
| Reactivar una cita cancelada no comprobaba la hora | Se valida; tabla de estados |
| Dos PWA podían reservar la misma hora | La reserva renueva `settings/salon` dentro de la transacción |
| Editar una nota podía cambiar el precio de una cita pagada | Precio y duración solo cambian al cambiar de servicio |
| Android oculta las citas en días bloqueados o no laborales | La PWA las muestra |
| GitHub Pages comparte almacenamiento con otros proyectos | Decisión D4 |
| Cualquier cuenta de Google puede gastar la cuota | Decisión D5 |
| La etapa 0 no tenía dirección donde entrar | Dirección de prueba, archivos y requisitos previos |
| Faltaban contratos de lectura, errores y montaje de pruebas | Añadidos en «Contratos» y «Archivos» |

## No adoptado

| Hallazgo | Motivo |
| --- | --- |
| Descargar todas las citas para simplificar | Falta saber cuántas hay. Queda en «Lo que falta confirmar» |
| Mover la fórmula del identificador y la caché fuera de la arquitectura | Solo la fórmula se movió a «Contratos» |
