# Mando IR

Mando a distancia universal para Android que usa el **emisor infrarrojo del teléfono** para controlar
cualquier televisor con receptor de infrarrojos: sin wifi, sin emparejar, sin cuentas y sin internet.
Trae una base de **469 mandos de 148 marcas** y un asistente que encuentra el código de tu TV en segundos.

**[⬇ Descargar el APK (última versión)](https://github.com/beiacox/ir-mando/releases/latest)** · Android 10 o superior

<p align="center">
  <img src="docs/capturas/01-mando.png" width="230" alt="Mando principal">
  <img src="docs/capturas/04-asistente-aiwa.png" width="230" alt="Asistente que prueba los códigos de una marca">
  <img src="docs/capturas/05-editor-ok.png" width="230" alt="Editor de botones con códigos sugeridos">
</p>

## Qué hace

- **Mando completo**: encendido, entrada, silencio, volumen y canales (mantener pulsado repite),
  cruceta con OK, inicio/menú/atrás/salir, info/ajustes/guía, canal anterior, lista de canales,
  Netflix/YouTube/Prime/Disney+, teclado numérico, multimedia, teclas de colores y «Más botones» con
  todo lo que traiga el mando original.
- **Base de códigos incluida** (funciona sin conexión): 469 mandos de TV de 148 marcas y unas 13 500
  señales, de [Flipper-IRDB](https://github.com/Lucaslhm/Flipper-IRDB) (CC0) y
  [probonopd/irdb](https://github.com/probonopd/irdb).
- **Asistente por marca**: manda el encendido de cada mando de la marca y pregunta «¿la TV respondió?».
  Si varios mandos comparten encendido, deja probar volumen, silencio y menú para quedarse con el bueno.
- **Marcas blancas (AIWA y similares)**: después de los mandos de la marca prueba los de los fabricantes
  que hacen sus Google TV / Android TV (TCL, Hisense, Xiaomi, Skyworth, Haier, Kogan…).
- **Búsqueda automática**: recorre todos los códigos de encendido de la base a la velocidad que elijas;
  al pulsar «¡Se apagó!» confirma uno a uno los últimos enviados.
- **Editar botones**: con el lápiz, cualquier botón se puede asignar por protocolo + dirección + comando,
  código **Pronto Hex**, tiempos en bruto o copiándolo de otro mando. Muestra **códigos sugeridos**: los
  que usan para esa tecla otros mandos con la misma dirección que tu TV.
- **Importar y exportar `.ir`** de Flipper Zero.
- **Botones de volumen del teléfono** controlan el volumen de la TV (opcional).
- **Mosaico de ajustes rápidos** «Encender TV».
- Varios televisores guardados. Sin emisor infrarrojo, la app abre igual en modo demostración.

Protocolos: NEC, NECext, NEC42 (Aiwa), Samsung32, RC5, RC5X, RC6, Sony SIRC 12/15/20,
Kaseikyo/Panasonic, JVC, Sharp, RCA, Pioneer y señales en bruto/Pronto.

## Capturas

| Inicio | Mando | Más botones | Marcas |
|---|---|---|---|
| <img src="docs/capturas/00-bienvenida.png" width="200"> | <img src="docs/capturas/01-mando.png" width="200"> | <img src="docs/capturas/02-mando-abajo.png" width="200"> | <img src="docs/capturas/03-marcas.png" width="200"> |
| **Asistente** | **Editar botón** | **Ajustes** | **Búsqueda automática** |
| <img src="docs/capturas/04-asistente-aiwa.png" width="200"> | <img src="docs/capturas/05-editor-ok.png" width="200"> | <img src="docs/capturas/06-ajustes.png" width="200"> | <img src="docs/capturas/07-busqueda.png" width="200"> |

## Instalar

1. Descarga `mando-ir-X.Y.Z.apk` de la [última versión](https://github.com/beiacox/ir-mando/releases/latest).
2. Ábrelo en el teléfono y permite instalar apps de origen desconocido si te lo pide.
3. Abre **Mando IR**, elige la marca de tu TV (o la búsqueda automática) y apunta la parte de arriba del
   teléfono hacia la TV.

Hace falta un teléfono **con emisor infrarrojo**: la mayoría de Xiaomi, Redmi y POCO, algunos Huawei,
Honor, Vivo y Realme, y Samsung/LG/HTC antiguos. Ajustes → Emisor infrarrojo indica si el tuyo lo tiene.

Probado en un POCO F8 Pro (HyperOS) con una AIWA Google TV: todos los botones funcionan con el mando
Kogan KALED50XU9210STB de la base, que el asistente AIWA prueba en primer lugar.

## Compilar

Requisitos: JDK 17 o 21 y Android SDK con la plataforma 36.

```bash
cd android
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testDebugUnitTest       # pruebas de los codificadores y de toda la base de códigos
./gradlew assembleRelease         # → android/dist/mando-ir-<versión>.apk
```

La clave de firma de las versiones publicadas no está en el repositorio: sin ella el APK se firma con la
clave de depuración de tu PC (se instala bien, pero no puede actualizar una instalación de las releases).
`gw.sh` es un atajo para el entorno del autor (JDK y caché de Gradle locales, instalación por ADB).

### Actualizar la base de códigos

```bash
herramientas/descargar_fuentes.sh   # descarga lo necesario en .descargas/ y regenera assets/codigos.txt
```

`herramientas/construir_base.py` normaliza los nombres de botón (POWER, VOL_UP, NUM_1…), une marcas,
quita duplicados, aplica las correcciones comprobadas en televisores reales (`CORRECCIONES`) y escribe
`android/app/src/main/assets/codigos.txt` (formato documentado en el script).

## Estructura

```
herramientas/            descarga de fuentes y generador de la base
docs/capturas/           capturas del README
android/app/src/main/
  assets/codigos.txt     base de códigos generada (se versiona)
  java/app/irmando/
    ir/Codificador.kt    protocolos IR → tiempos en µs
    ir/Emisor.kt         ConsumerIrManager (hilo propio, ritmo de envío, repetición al mantener)
    datos/               modelo, base de códigos, almacenamiento, formato .ir/Pronto
    ui/                  pantallas Compose (mando, marcas, asistente, búsqueda, editar, ajustes)
    MosaicoEncender.kt   mosaico de ajustes rápidos
```

## Limitaciones

- El teléfono **solo emite** infrarrojo: no puede «aprender» del mando original. Para un botón que no
  esté en la base, usa el editor (sugeridos, Pronto, tiempos) o importa un `.ir`.
- Algunos teléfonos limitan la frecuencia de envío (el POCO F8 Pro rechaza señales a menos de ~300 ms
  unas de otras): la app espera lo necesario entre señales, así que al pulsar muy rápido salen en cola.
- Las teclas que en el mando original van por Bluetooth (p. ej. el micrófono de Google) no van por
  infrarrojo; encendido, volumen, cruceta, etc. sí.

## Licencia

[GPL-3.0](LICENSE). Los códigos IR proceden de Flipper-IRDB (CC0-1.0) y probonopd/irdb.
