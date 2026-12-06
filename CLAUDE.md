# Mando IR (apps/ir-mando)

Mando universal de TV por el emisor infrarrojo del teléfono. Android nativo, Kotlin + Compose, sin
dependencias fuera de AndroidX (nada de DataStore/serialization: la caché de Gradle offline no los tiene).

## Comandos
- `cd android && ./gw.sh --offline testDebugUnitTest assembleRelease` → `android/dist/mando-ir-<ver>.apk`
  (JDK 21 + caché Gradle de `apps/ffmpeg-android/.tools`; en el disco mecánico tarda >10 min la 1.ª vez: lanzar en segundo plano).
- `./gw.sh instalar` → compila e instala por ADB. Teléfono de pruebas: el POCO F8 Pro del usuario (ver
  `apps/ffmpeg-android/CLAUDE.md` para la conexión ADB por wifi).
- Base de códigos: `herramientas/descargar_fuentes.sh` (o solo `python3 -I herramientas/construir_base.py`
  si `.descargas/` ya existe). `codigos.txt` se versiona; `.descargas/` no.

## Decisiones
- La TV del usuario es **AIWA** (en RD se venden Google TV/Android TV de OEM, serie G: AW32B4SMG, AW43B4SFG…).
  No hay códigos públicos verificados de esos modelos: por eso el asistente AIWA sigue con los OEM
  (`BaseCodigos.FABRICANTES_OEM`) y existe la búsqueda automática. **Su TV funciona con el mando Kogan
  KALED50XU9210STB** (OK corregido a NEC 0x40/0x0A), que va primero vía `BaseCodigos.VERIFICADOS`.
- Teclas mal registradas en las fuentes y comprobadas en una TV real: `CORRECCIONES` en `construir_base.py`
  (con fecha y quién lo comprobó), y una prueba en `CodificadorTest`.
- Direcciones/comandos con la **misma convención que Flipper Zero** (NECext = 16 bits crudos, NEC42 = 13+8 bits).
  Los CSV de probonopd se leen del original (el conversor de Flipper rompe el protocolo «Aiwa»).
- Interfaz y comentarios en español. Paquete `app.irmando` (`do` es palabra reservada en Java).
- **Repo público** (`beiacox/ir-mando`, GPL-3.0). La clave de firma `android/keystore/mando-ir.jks` está **solo en local**
  (ignorada por git y purgada del historial); sin ella se firma con la de depuración. Releases: `gh release create vX.Y.Z` con el APK.

## Trampas
- `ConsumerIrManager.transmit` rechaza patrones ≥ 2 s; `Emisor` recorta y usa un hilo único.
- **POCO F8 Pro / HyperOS**: el controlador IR rechaza («ir-spi transmit too fast», solo en logcat, `transmit`
  no falla) todo envío antes de 250–300 ms desde el final del anterior. `Emisor.SEPARACION_MS` = 320 ms y,
  al mantener pulsado, se reenvía la trama completa (no el código corto de repetición NEC). Para medir:
  `adb shell setprop debug.irmando.pausa <ms>` + `adb shell input swipe …` y contar `too fast` en logcat
  (ojo: `grep reportIrToOneTrack` cuenta doble por las líneas de ContextImpl; usar `logcat -v brief | grep '^D/ConsumerIrService'`).
- RC5/RC6: el conmutador cambia en cada pulsación, no en las repeticiones (`codificar(s, repeticion = true)`).
- No hay emulador con IR: probar en el teléfono real (o ver logs «Emisor» en modo demostración).
