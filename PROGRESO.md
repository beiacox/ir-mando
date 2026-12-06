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
- Seguía sin ir: la TV quedó con el mando **Kogan KALED50XU9210STB** (OEM probado por el asistente AIWA) y su
  archivo de Flipper-IRDB trae OK = NEC 0x40/0x89. El Grandin (Google TV) y el Supra, misma placa, usan 0x0A.
  **Comprobado por el usuario: OK = NEC 0x40/0x0A funciona.** Corregido en `CORRECCIONES` de
  `construir_base.py` y el Kogan va primero para AIWA (`BaseCodigos.VERIFICADOS`).
- Nuevo en el editor de botones: «Códigos sugeridos» (misma dirección que la TV, por nº de mandos).

## Pendiente
- Ideas: widget de pantalla de inicio, macros (encender + entrada HDMI), control por wifi para Google TV
  (protocolo Android TV Remote v2) como alternativa al IR.
