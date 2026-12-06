#!/usr/bin/env python3
"""Construye la base de códigos IR de televisores que lleva la app (assets/codigos.txt).

Fuentes (descargadas con herramientas/descargar_fuentes.sh en .descargas/, fuera de git):
  1. Flipper-IRDB (CC0-1.0)  https://github.com/Lucaslhm/Flipper-IRDB
     TVs/, Universal_TV_Remotes/, Monitors/ y las carpetas de TV de _Converted_/{IR_Plus,Pronto}.
  2. probonopd/irdb          https://github.com/probonopd/irdb
     Categorías de TV (TV, Plasma, Unknown_TV…) y los mandos AIWA, leídos del CSV original para
     conservar el protocolo exacto (el conversor de Flipper pierde protocolos como «Aiwa»).

Formato de salida (texto, UTF-8, separado por tabuladores; lo lee datos/BaseCodigos.kt):
  @<marca>\t<modelo>\t<fuente>
  <tecla>\tP\t<protocolo>\t<dirección hex>\t<comando hex>
  <tecla>\tR\t<frecuencia Hz>\t<µs separados por comas, empezando por pulso>
<tecla> es un nombre canónico (POWER, VOL_UP…) o «X:<nombre original>» para botones sin equivalente.

Uso: python3 -I herramientas/construir_base.py
"""
from __future__ import annotations

import csv
import pathlib
import re
import sys
from collections import Counter

RAIZ = pathlib.Path(__file__).resolve().parent.parent
DESC = RAIZ / ".descargas"
FLIPPER = DESC / "irdb"
PROBONOPD = DESC / "probonopd" / "codes"
SALIDA = RAIZ / "android/app/src/main/assets/codigos.txt"

# ---------------------------------------------------------------- teclas canónicas
# (nombre normalizado → (tecla, prioridad)); con prioridad menor gana si un mando trae varias.
_T: dict[str, tuple[str, int]] = {}


def _alias(tecla: str, prio: int, *nombres: str) -> None:
    for n in nombres:
        _T.setdefault(n, (tecla, prio))


_alias("POWER", 0, "POWER", "PWR", "POWER_TOGGLE", "ON_OFF", "POWER_ON_OFF", "ONOFF", "TV_POWER", "POWERTOGGLE")
_alias("POWER", 1, "STANDBY", "POWER_TV", "TVPOWER", "POW", "POWER_BUTTON")
_alias("POWER_ON", 0, "POWER_ON", "ON", "PWR_ON", "POWERON", "DISCRETE_ON")
_alias("POWER_OFF", 0, "POWER_OFF", "OFF", "PWR_OFF", "POWEROFF", "DISCRETE_OFF")
_alias("MUTE", 0, "MUTE", "MUTING", "MUTE_TOGGLE", "SOUND_OFF", "TV_MUTE")
_alias("VOL_UP", 0, "VOL_UP", "VOL_PLUS", "VOLUME_UP", "VOLUME_PLUS", "VOLUP", "VOLUMEUP", "V_PLUS", "VOL",
       "TV_VOL_UP", "VOLPLUS", "VOL_UP_")
_alias("VOL_DOWN", 0, "VOL_DN", "VOL_DOWN", "VOL_MINUS", "VOLUME_DOWN", "VOLUME_MINUS", "VOL_DWN", "VOLDOWN",
       "VOLUMEDOWN", "V_MINUS", "VOLDN", "TV_VOL_DOWN", "VOLMINUS", "VOL_DN_")
_alias("CH_UP", 0, "CH_NEXT", "CH_UP", "CH_PLUS", "CHANNEL_UP", "CHANNEL_PLUS", "CHANNELUP", "P_PLUS",
       "PROG_PLUS", "CHUP", "PR_PLUS", "PROGRAM_UP", "CHAN_UP", "CH", "TV_CH_UP", "CHPLUS", "CHANNEL_NEXT")
_alias("CH_DOWN", 0, "CH_PREV", "CH_DOWN", "CH_MINUS", "CHANNEL_DOWN", "CHANNEL_MINUS", "CHANNELDOWN",
       "P_MINUS", "PROG_MINUS", "CHDOWN", "CH_DN", "PR_MINUS", "PROGRAM_DOWN", "CHAN_DOWN", "TV_CH_DOWN",
       "CHMINUS", "CHANNEL_PREV")
for d, nombres in (("UP", ("UP", "CURSOR_UP", "ARROW_UP", "UP_ARROW", "NAV_UP", "DPAD_UP", "MENU_UP")),
                   ("DOWN", ("DOWN", "CURSOR_DOWN", "ARROW_DOWN", "DOWN_ARROW", "NAV_DOWN", "DPAD_DOWN", "MENU_DOWN")),
                   ("LEFT", ("LEFT", "CURSOR_LEFT", "ARROW_LEFT", "LEFT_ARROW", "NAV_LEFT", "DPAD_LEFT", "MENU_LEFT")),
                   ("RIGHT", ("RIGHT", "CURSOR_RIGHT", "ARROW_RIGHT", "RIGHT_ARROW", "NAV_RIGHT", "DPAD_RIGHT",
                              "MENU_RIGHT"))):
    _alias(d, 0, *nombres)
_alias("OK", 0, "OK", "CURSOR_ENTER", "CONFIRM", "CENTER", "DPAD_CENTER", "OK_SELECT", "OK_ENTER")
_alias("OK", 1, "ENTER", "SELECT", "MENU_SELECT", "MENU_ENTER")
_alias("MENU", 0, "MENU", "TV_MENU", "MAIN_MENU")
_alias("MENU", 1, "SETUP", "Q_MENU", "QUICK_MENU")
_alias("BACK", 0, "BACK", "RETURN", "GO_BACK")
_alias("EXIT", 0, "EXIT", "CANCEL_EXIT")
_alias("HOME", 0, "HOME", "SMART_HUB", "SMART", "SMART_TV", "HOME_MENU", "DASHBOARD")
_alias("INFO", 0, "INFO", "DISPLAY", "STATUS", "INFORMATION", "OSD")
_alias("GUIDE", 0, "GUIDE", "EPG", "TV_GUIDE")
_alias("SETTINGS", 0, "SETTINGS", "SETTING")
_alias("SETTINGS", 1, "OPTIONS", "OPTION", "TOOLS")
_alias("INPUT", 0, "SOURCE", "INPUT", "INPUT_SOURCE", "TV_VIDEO", "TV_AV", "AV_TV", "INPUT_SELECT", "SRC", "TV_INPUT")
_alias("INPUT", 1, "AV", "TV_VCR", "INPUT_TV", "AV_MODE", "VIDEO")
for n in range(10):
    _alias(f"NUM_{n}", 0, str(n), f"NUM_{n}", f"DIGIT_{n}", f"NUMBER_{n}", f"BTN_{n}", f"N{n}", f"KEY_{n}")
_alias("DASH", 0, "DASH", "DOT", "MINUS", "HYPHEN", "SUB_CH", "PERIOD")
_alias("PREV_CH", 0, "PRE_CH", "PREV_CH", "LAST", "RECALL", "FLASHBACK", "JUMP", "Q_VIEW", "PREVIOUS_CHANNEL",
       "LAST_CH", "LAST_CHANNEL", "RETURN_CH")
_alias("CH_LIST", 0, "CH_LIST", "LIST", "CHANNEL_LIST", "CHLIST")
for c in ("RED", "GREEN", "YELLOW", "BLUE"):
    _alias(c, 0, c, f"KEY_{c}", f"{c}_BUTTON")
_alias("PLAY", 0, "PLAY")
_alias("PAUSE", 0, "PAUSE")
_alias("PLAY_PAUSE", 0, "PLAY_PAUSE", "PLAYPAUSE", "PLAY_PA")
_alias("STOP", 0, "STOP")
_alias("REWIND", 0, "REWIND", "REW", "FAST_BA", "FAST_BACKWARD", "RWD", "FAST_REVERSE", "REVERSE")
_alias("FORWARD", 0, "FAST_FORWARD", "FORWARD", "FF", "FWD", "FASTFORWARD", "FAST_FO", "FAST_FWD")
_alias("PREV", 0, "PREVIOUS", "PREV", "SKIP_BACK", "SKIP_PREV", "PREV_TRACK")
_alias("NEXT", 0, "NEXT", "SKIP", "SKIP_FORWARD", "SKIP_NEXT", "NEXT_TRACK")
_alias("RECORD", 0, "RECORD", "REC")
_alias("NETFLIX", 0, "NETFLIX")
_alias("YOUTUBE", 0, "YOUTUBE", "YOU_TUBE")
_alias("PRIME", 0, "PRIME_VIDEO", "PRIME", "AMAZON", "AMAZON_PRIME", "PRIMEVIDEO")
_alias("DISNEY", 0, "DISNEY_PLUS", "DISNEY", "DISNEYPLUS")
_alias("APPS", 0, "APPS", "APP", "MY_APPS", "APPLICATIONS")
_alias("SUBTITLE", 0, "SUBTITLE", "SUBTITLES", "CC", "CAPTION", "STTL", "CLOSED_CAPTION", "CAPTIONS", "SUBT")
_alias("AUDIO", 0, "AUDIO", "MTS", "SAP", "LANG", "LANGUAGE", "MTS_SAP", "AUDIO_LANG", "I_II", "DUAL")
_alias("SLEEP", 0, "SLEEP", "SLEEP_TIMER")
_alias("ASPECT", 0, "ASPECT", "ASPECT_RATIO", "WIDE", "P_SIZE", "ZOOM", "RATIO", "FORMAT", "PICTURE_SIZE",
       "SCREEN", "SIZE")
_alias("PIC_MODE", 0, "PICTURE", "P_MODE", "PICTURE_MODE", "PIC", "PMODE", "PIC_MODE")
_alias("SOUND_MODE", 0, "SOUND", "S_MODE", "SMODE", "SOUND_MODE")
_alias("TEXT", 0, "TEXT", "TXT", "TELETEXT", "TTX")
_alias("FAV", 0, "FAV", "FAVORITE", "FAVORITES", "FAVOURITE")
_alias("SEARCH", 0, "SEARCH")
_alias("TV", 0, "TV", "LIVE_TV", "DTV")

IGNORAR = {"", "UNKNOWN", "_", "X_0KC", "BUTTON", "KEY"}


def tecla_canonica(nombre: str) -> tuple[str, int] | None:
    s = nombre.strip().upper()
    s = s.replace("+", "_PLUS").replace("-", "_MINUS").replace("/", "_")
    s = re.sub(r"[^A-Z0-9]+", "_", s).strip("_")
    s = re.sub(r"^KEY_(?=[A-Z])", "", s)  # KEY_POWER → POWER (no toca KEY_1)
    if s in IGNORAR:
        return None
    if s in _T:
        return _T[s]
    s2 = s.replace("_", "")
    for k, v in _T.items():
        if k.replace("_", "") == s2:
            return v
    return ("X:" + nombre.strip().replace("\t", " ")[:24], 9)


# ---------------------------------------------------------------- marcas
SIGLAS = {"LG", "TCL", "RCA", "JVC", "NEC", "BBK", "CCE", "GPX", "AOC", "SEG", "AWA", "PDI", "BGH", "JBL",
          "HKC", "BTC", "TPV", "IBM", "HP", "AEG", "DGM", "ADS", "TMT", "MTC", "KTC", "TCM"}
CANON_MARCA = {"aiwa": "AIWA", "pdi": "PDi", "dyon": "DYON", "finlux": "Finlux", "ffalcon": "FFalcon",
               "onn": "onn.", "amazonbasics": "AmazonBasics", "continentaledison": "Continental Edison"}
_marcas: dict[str, str] = {}


def marca(nombre: str) -> str:
    nombre = nombre.replace("_", " ").strip()
    clave = re.sub(r"[^a-z0-9]", "", nombre.lower())
    if clave in CANON_MARCA:
        return CANON_MARCA[clave]
    if clave not in _marcas:
        if nombre.upper() in SIGLAS or len(nombre) <= 3:
            bonita = nombre.upper()
        elif nombre.isupper() or nombre.islower():
            bonita = nombre.title()
        else:
            bonita = nombre
        _marcas[clave] = bonita
    return _marcas[clave]


# ---------------------------------------------------------------- lectura Flipper (.ir)
PROTOS_FLIPPER = {"NEC", "NECext", "NEC42", "NEC42ext", "Samsung32", "RC5", "RC5X", "RC6", "SIRC", "SIRC15",
                  "SIRC20", "Kaseikyo", "RCA", "Pioneer"}


def le_bytes(txt: str) -> int:
    v = 0
    for i, b in enumerate(txt.split()):
        v |= int(b, 16) << (8 * i)
    return v


def leer_ir(ruta: pathlib.Path) -> list[tuple[str, tuple]]:
    """Devuelve [(nombre, señal)], señal = ('P', proto, addr, cmd) | ('R', freq, (µs…))."""
    senales = []
    bloque: dict[str, str] = {}

    def cerrar():
        if "name" not in bloque:
            return
        t = bloque.get("type", "")
        try:
            if t == "parsed" and bloque.get("protocol") in PROTOS_FLIPPER:
                senales.append((bloque["name"], ("P", bloque["protocol"], le_bytes(bloque["address"]),
                                                 le_bytes(bloque["command"]))))
            elif t == "raw" and "data" in bloque:
                freq = int(float(bloque.get("frequency", "38000")))
                datos = tuple(int(x) for x in bloque["data"].split())
                if 10_000 <= freq <= 500_000 and 4 <= len(datos) <= 1024 and sum(datos) < 1_900_000:
                    senales.append((bloque["name"], ("R", freq, datos)))
        except (KeyError, ValueError):
            pass

    for linea in ruta.read_text(errors="replace").splitlines():
        linea = linea.strip()
        if linea.startswith("#"):
            cerrar()
            bloque = {}
            continue
        if ":" in linea:
            k, v = linea.split(":", 1)
            k = k.strip().lower()
            if k == "name" and "name" in bloque:
                cerrar()
                bloque = {}
            bloque[k] = v.strip()
    cerrar()
    return senales


# ---------------------------------------------------------------- lectura probonopd (.csv)
def senal_irp(proto: str, d: int, s: int, f: int):
    """Convierte (protocolo IRP, device, subdevice, function) a una señal que sabe emitir la app."""
    p = proto.strip()
    if p in ("NEC", "NEC1", "NEC2"):
        if s < 0:
            s = (~d) & 0xFF
        return ("P", "NECext", d | (s << 8), f | (((~f) & 0xFF) << 8))
    if p in ("NECx1", "NECx2"):
        if s < 0:
            s = d
        return ("P", "Samsung32", d if s == d else d | (s << 8), f)
    if p == "RC5":
        return ("P", "RC5X" if f > 63 else "RC5", d, f)
    if p == "RC6":
        return ("P", "RC6", d, f)
    if p == "Sony12":
        return ("P", "SIRC", d, f)
    if p == "Sony15":
        return ("P", "SIRC15", d, f)
    if p == "Sony20":
        return ("P", "SIRC20", d | (max(s, 0) << 5), f)
    if p == "Aiwa":
        return ("P", "NEC42", d | (max(s, 0) << 8), f)
    if p == "JVC":
        return ("P", "JVC", d, f)
    if p == "Sharp":
        return ("P", "Sharp", d, f)
    if p == "Panasonic":
        return ("P", "Panasonic", d | (max(s, 0) << 8), f)
    if p == "Pioneer" and (s < 0 or s == (~d) & 0xFF):
        return ("P", "Pioneer", d, f)
    return None


def leer_csv(ruta: pathlib.Path) -> list[tuple[str, tuple]]:
    senales = []
    with ruta.open(newline="", errors="replace") as fh:
        for fila in csv.DictReader(fh):
            try:
                sen = senal_irp(fila["protocol"], int(fila["device"]), int(fila["subdevice"]),
                                int(fila["function"]))
            except (KeyError, ValueError, TypeError):
                continue
            if sen:
                senales.append((fila["functionname"], sen))
    return senales


# ---------------------------------------------------------------- recopilación
def mando(senales: list[tuple[str, tuple]]) -> dict[str, tuple]:
    botones: dict[str, tuple[int, tuple]] = {}
    for nombre, sen in senales:
        tc = tecla_canonica(nombre)
        if not tc:
            continue
        tecla, prio = tc
        if tecla not in botones or prio < botones[tecla][0]:
            botones[tecla] = (prio, sen)
    return {k: v[1] for k, v in botones.items()}


def es_tv(botones: dict) -> bool:
    """Un mando sirve para TV si tiene encendido y al menos volumen o canal o flechas."""
    tiene_pow = any(k in botones for k in ("POWER", "POWER_ON", "POWER_OFF"))
    extra = sum(k in botones for k in ("VOL_UP", "VOL_DOWN", "CH_UP", "CH_DOWN", "MUTE", "UP", "OK", "MENU"))
    return tiene_pow and extra >= 2


RE_AUDIO = re.compile(r"TAPE|DECK|CASS|TUNER|BAND|FM|CD|DISC|KARAOKE|EQ|BASS|BBE|PRGM|RANDOM|EDIT", re.I)


def es_tv_estricto(botones: dict) -> bool:
    """Para marcas con mucho equipo de audio (AIWA): exige volumen + canal/menú y nada de audio."""
    if not es_tv(botones) or "VOL_UP" not in botones:
        return False
    if not any(k in botones for k in ("CH_UP", "CH_DOWN", "MENU", "RED")):
        return False
    return not any(k.startswith("X:") and RE_AUDIO.search(k) for k in botones)


# Correcciones comprobadas en televisores reales: (marca, modelo, tecla) → señal.
# El archivo de origen trae mal esa tecla; se documenta aquí quién y cuándo lo verificó.
CORRECCIONES = {
    # OK: Flipper-IRDB dice NEC 0x40/0x89, que no hace nada. 0x0A (el del Grandin Google TV y el Supra, misma
    # placa) funciona en la AIWA Google TV del usuario (RD), comprobado el 2026-12-06.
    ("Kogan", "KALED50XU9210STB", "OK"): ("P", "NEC", 0x40, 0x0A),
}


RE_TV = re.compile(r"(^|/)(TV[^/]*|[^/]*_TV|LCD[^/]*|LED[^/]*|Television|Plasma)(/|$)", re.I)


def main() -> int:
    if not FLIPPER.exists() or not PROBONOPD.exists():
        print("Faltan las fuentes: ejecuta herramientas/descargar_fuentes.sh", file=sys.stderr)
        return 1
    mandos: list[tuple[str, str, str, dict]] = []

    def anadir(m: str, modelo: str, fuente: str, sen: list, exigir_tv: bool = True):
        b = mando(sen)
        if b and m.lower() == "aiwa" and not es_tv_estricto(b):
            return
        if b and (not exigir_tv or es_tv(b)):
            mandos.append((marca(m), modelo.replace("_", " ").strip(), fuente, b))

    # 1. Flipper-IRDB curado
    for ruta in sorted((FLIPPER / "TVs").rglob("*.ir")) + sorted((FLIPPER / "Monitors").rglob("*.ir")):
        m = ruta.parent.name
        modelo = re.sub("^" + re.escape(m) + r"[_ ]?", "", ruta.stem, flags=re.I) or ruta.stem
        anadir(m, modelo, "flipper", leer_ir(ruta), exigir_tv=ruta.is_relative_to(FLIPPER / "Monitors"))
    for ruta in sorted((FLIPPER / "Universal_TV_Remotes").rglob("*.ir")):
        anadir("Universal", ruta.stem, "flipper", leer_ir(ruta), exigir_tv=False)
    # 2. Flipper-IRDB convertido (solo IR_Plus y Pronto; el CSV se lee del original de probonopd)
    for sub in ("IR_Plus", "Pronto"):
        base = FLIPPER / "_Converted_" / sub
        for ruta in sorted(base.rglob("*.ir")):
            rel = ruta.relative_to(base).as_posix()
            partes = rel.split("/")  # Letra/Marca/…/archivo
            if len(partes) < 3:
                continue
            if not (RE_TV.search("/".join(partes[2:])) or partes[1].lower() == "aiwa"):
                continue
            anadir(partes[1], " ".join(partes[2:])[:-3], sub.lower(), leer_ir(ruta),
                   exigir_tv=partes[1].lower() != "aiwa")
    # 3. probonopd/irdb (CSV con protocolo original)
    for ruta in sorted(PROBONOPD.rglob("*.csv")):
        rel = ruta.relative_to(PROBONOPD).as_posix()
        m, cat = rel.split("/")[0], rel.split("/")[1]
        es_aiwa = m.lower() == "aiwa"
        if not (RE_TV.search(cat) or cat.lower().startswith("unknown_tv") or es_aiwa):
            continue
        modelo = re.sub(r"^Unknown_?", "", cat) or "Genérico"
        modelo = f"{modelo} ({ruta.stem})" if modelo in ("TV", "Plasma", "Genérico", "") else modelo
        anadir(m, modelo, "irdb", leer_csv(ruta))  # en AIWA solo entran los que parecen de TV

    # Aplicar correcciones comprobadas
    aplicadas = 0
    for mrc, modelo, _fuente, b in mandos:
        for (cm, cmod, tecla), sen in CORRECCIONES.items():
            if mrc == cm and modelo == cmod:
                b[tecla] = sen
                aplicadas += 1
    if aplicadas != len(CORRECCIONES):
        print(f"Aviso: se aplicaron {aplicadas} de {len(CORRECCIONES)} correcciones", file=sys.stderr)

    # Quitar duplicados exactos (mismo conjunto de señales)
    vistos, unicos = set(), []
    for mrc, modelo, fuente, b in mandos:
        firma = (mrc, tuple(sorted(b.items())))
        if firma in vistos:
            continue
        vistos.add(firma)
        unicos.append((mrc, modelo, fuente, b))
    unicos.sort(key=lambda x: (x[0].lower() != "aiwa", x[0].lower(), x[1].lower()))

    SALIDA.parent.mkdir(parents=True, exist_ok=True)
    protos = Counter()
    with SALIDA.open("w", encoding="utf-8") as out:
        out.write("# Base de códigos IR de TV para Mando IR. Generado por herramientas/construir_base.py\n")
        out.write("# Fuentes: Flipper-IRDB (CC0-1.0) y probonopd/irdb. No editar a mano.\n")
        for mrc, modelo, fuente, b in unicos:
            out.write(f"@{mrc}\t{modelo}\t{fuente}\n")
            for tecla in sorted(b):
                sen = b[tecla]
                if sen[0] == "P":
                    out.write(f"{tecla}\tP\t{sen[1]}\t{sen[2]:X}\t{sen[3]:X}\n")
                    protos[sen[1]] += 1
                else:
                    out.write(f"{tecla}\tR\t{sen[1]}\t{','.join(map(str, sen[2]))}\n")
                    protos["raw"] += 1
    n_marcas = len({u[0] for u in unicos})
    print(f"{len(unicos)} mandos, {n_marcas} marcas, {sum(protos.values())} señales → {SALIDA}")
    print("Protocolos:", dict(protos.most_common()))
    print("AIWA:", [u[1] for u in unicos if u[0] == "AIWA"])
    return 0


if __name__ == "__main__":
    sys.exit(main())
