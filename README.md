# Mando IR

Mando a distancia universal para Android que usa el **emisor infrarrojo del teléfono** (los Xiaomi,
Redmi y POCO lo traen) para controlar cualquier televisor con receptor IR: sin wifi, sin emparejar, sin
cuentas y sin internet. Pensado para la TV AIWA de casa, pero funciona con cualquier marca.

## Qué hace

- **Mando completo**: encendido, entrada, silencio, volumen y canales (mantener pulsado repite),
  cruceta con OK, inicio/menú/atrás/salir, info/ajustes/guía, canal anterior, lista de canales,
  Netflix/YouTube/Prime/Disney+, teclado numérico, multimedia, teclas de colores y «Más botones» con
  todo lo que traiga el mando original (sus nombres originales).
- **Base de códigos incluida**: 509 mandos de TV de 148 marcas (~15 000 señales), sacada de
  [Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB) (CC0) y [probonopd/irdb](https://github.com/probonopd/irdb).
- **Asistente por marca**: manda el encendido de cada mando de la marca y pregunta «¿la TV respondió?».
  Si varios mandos comparten encendido, deja probar volumen/silencio/menú para elegir el bueno.
- **AIWA**: primero los mandos AIWA de TV y después los códigos genéricos de los fabricantes que hacen
  las Google TV / Android TV de marca blanca (TCL, Hisense, Xiaomi, Skyworth, Haier, Android TV genérico…).
- **Búsqueda automática**: recorre todos los encendidos distintos de la base (empezando por AIWA y sus
  OEM) a la velocidad que elijas; al pulsar «¡Se apagó!» confirma uno a uno los últimos enviados.
- **Editar botones**: el lápiz pone el mando en modo edición; cualquier botón se puede asignar por
  protocolo + dirección + comando, código **Pronto Hex**, tiempos en bruto o copiándolo de otro mando de la base.
- **Importar/exportar `.ir` de Flipper Zero**.
- **Botones de volumen del teléfono** controlan el volumen de la TV (opcional).
- **Mosaico de ajustes rápidos** «Encender TV».
- Varios televisores guardados (salón, cuarto…).
- Sin emisor IR, la app abre igual en modo demostración.

Protocolos: NEC, NECext, NEC42 (Aiwa), Samsung32, RC5, RC5X, RC6, Sony SIRC 12/15/20,
Kaseikyo/Panasonic, JVC, Sharp, RCA, Pioneer y señales en bruto/Pronto.

## Compilar e instalar

Requisitos: Android SDK (plataforma 36) en `~/Android/Sdk`. El JDK 21 y la caché de Gradle se toman de
`apps/ffmpeg-android/.tools` (no hace falta internet).

```bash
cd android
./gw.sh --offline testDebugUnitTest      # pruebas de los codificadores y de toda la base
./gw.sh --offline assembleRelease        # → android/dist/mando-ir-1.0.0.apk
./gw.sh instalar                         # compila e instala por ADB
```

## Actualizar la base de códigos

```bash
herramientas/descargar_fuentes.sh   # descarga lo necesario en .descargas/ y regenera assets/codigos.txt
```

`herramientas/construir_base.py` normaliza los nombres de botón (POWER, VOL_UP, NUM_1…), une marcas,
quita duplicados y escribe `android/app/src/main/assets/codigos.txt` (formato documentado en el script).

## Estructura

```
herramientas/            descarga de fuentes y generador de la base
android/app/src/main/
  assets/codigos.txt     base de códigos generada (se versiona)
  java/app/irmando/
    ir/Codificador.kt    protocolos IR → tiempos en µs
    ir/Emisor.kt         ConsumerIrManager (hilo propio, repetición al mantener)
    datos/               modelo, base de códigos, almacenamiento, formato .ir/Pronto
    ui/                  pantallas Compose (mando, marcas, asistente, búsqueda, editar, ajustes)
    MosaicoEncender.kt   mosaico de ajustes rápidos
```

## Limitaciones

- El teléfono **solo emite** infrarrojo: no puede «aprender» del mando original. Para un botón que no
  esté en la base, usa el editor (Pronto/tiempos) o importa un `.ir`.
- Si la TV solo tiene mando Bluetooth para algunas teclas (p. ej. el micrófono de Google), esas no van por IR;
  el encendido, volumen, cruceta, etc. de los Google TV sí suelen ir por IR.
