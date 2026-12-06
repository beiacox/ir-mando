# Progreso — Mando IR

## 2026-11-28 — versión 1.0.0
- Investigación: API `ConsumerIrManager` (µs, < 2 s, permiso normal `TRANSMIT_IR`); bases Flipper-IRDB
  (CC0) y probonopd/irdb; protocolos tomados de las especificaciones de Flipper Zero e IRP.
- AIWA: solo hay códigos públicos de equipos AIWA antiguos (protocolo Aiwa = NEC42 y un NECext 0x8E71).
  Los AIWA Google TV actuales de RD (serie G) son de un OEM sin identificar → asistente AIWA + OEM y búsqueda automática.
- Hecho: base de 509 mandos / 148 marcas, 17 protocolos, mando completo, asistente por marca, búsqueda
  automática, editor de botones (protocolo/Pronto/tiempos/copiar), importar/exportar `.ir`, teclas de
  volumen, mosaico de ajustes rápidos, varios televisores. Pruebas unitarias de codificadores y de toda la base.

## 2026-12-06 — prueba con la TV AIWA
- El usuario configuró la TV con el asistente AIWA y funcionan todos los botones **menos OK**.
- Causa: no era el código. En el POCO, `transmit()` + el bucle de «mantener pulsado» mandaban cientos de
  repeticiones por toque y el controlador rechazaba la mitad («ir-spi transmit too fast»): la TV recibía
  ráfagas rotas o una pulsación larga. Arreglado con pausa de 320 ms medida en el teléfono (0 rechazos) y
  reenvío de tramas completas al mantener; además la repetición de NEC42 sigue ahora el IRP de Aiwa.
- Pendiente: que el usuario confirme OK en la TV y qué mando de la base eligió.

## Pendiente
- Probar en el POCO F8 Pro con la TV AIWA y anotar aquí qué código funcionó (y ponerlo primero en la base).
- Ideas: widget de pantalla de inicio, macros (encender + entrada HDMI), control por wifi para Google TV
  (protocolo Android TV Remote v2) como alternativa al IR.
