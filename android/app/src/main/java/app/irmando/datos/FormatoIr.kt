package app.irmando.datos

import app.irmando.ir.Codificador

/** Importar/exportar archivos .ir de Flipper Zero, leer códigos Pronto y normalizar nombres de botón. */
object FormatoIr {

    private val ALIAS: Map<String, String> = buildMap {
        fun a(t: String, vararg n: String) = n.forEach { putIfAbsent(it, t) }
        a("POWER", "POWER", "PWR", "POWER_TOGGLE", "ON_OFF", "STANDBY", "ONOFF")
        a("POWER_ON", "POWER_ON", "ON", "PWR_ON"); a("POWER_OFF", "POWER_OFF", "OFF", "PWR_OFF")
        a("MUTE", "MUTE", "MUTING")
        a("VOL_UP", "VOL_UP", "VOL_PLUS", "VOLUME_UP", "VOLUME_PLUS", "VOLUP", "VOLUMEUP")
        a("VOL_DOWN", "VOL_DN", "VOL_DOWN", "VOL_MINUS", "VOLUME_DOWN", "VOLUME_MINUS", "VOLDOWN", "VOLUMEDOWN", "VOL_DWN")
        a("CH_UP", "CH_NEXT", "CH_UP", "CH_PLUS", "CHANNEL_UP", "CHANNEL_PLUS", "CHANNELUP", "P_PLUS", "PROG_PLUS")
        a("CH_DOWN", "CH_PREV", "CH_DOWN", "CH_MINUS", "CHANNEL_DOWN", "CHANNEL_MINUS", "CHANNELDOWN", "P_MINUS", "PROG_MINUS", "CH_DN")
        listOf("UP", "DOWN", "LEFT", "RIGHT").forEach { d -> a(d, d, "CURSOR_$d", "ARROW_$d", "${d}_ARROW", "NAV_$d", "DPAD_$d") }
        a("OK", "OK", "ENTER", "SELECT", "CURSOR_ENTER", "CONFIRM")
        a("MENU", "MENU", "SETUP"); a("BACK", "BACK", "RETURN"); a("EXIT", "EXIT")
        a("HOME", "HOME", "SMART_HUB", "SMART"); a("INFO", "INFO", "DISPLAY", "STATUS"); a("GUIDE", "GUIDE", "EPG")
        a("SETTINGS", "SETTINGS", "OPTIONS", "TOOLS"); a("INPUT", "SOURCE", "INPUT", "INPUT_SOURCE", "TV_AV", "AV", "TV_VIDEO")
        (0..9).forEach { a("NUM_$it", "$it", "NUM_$it", "DIGIT_$it", "KEY_$it") }
        a("DASH", "DASH", "DOT", "MINUS"); a("PREV_CH", "PRE_CH", "PREV_CH", "LAST", "RECALL", "FLASHBACK", "JUMP")
        a("CH_LIST", "CH_LIST", "LIST"); listOf("RED", "GREEN", "YELLOW", "BLUE").forEach { a(it, it) }
        a("PLAY", "PLAY"); a("PAUSE", "PAUSE"); a("PLAY_PAUSE", "PLAY_PAUSE", "PLAYPAUSE"); a("STOP", "STOP")
        a("REWIND", "REWIND", "REW", "RWD"); a("FORWARD", "FAST_FORWARD", "FORWARD", "FF", "FWD")
        a("PREV", "PREVIOUS", "PREV"); a("NEXT", "NEXT"); a("RECORD", "RECORD", "REC")
        a("NETFLIX", "NETFLIX"); a("YOUTUBE", "YOUTUBE"); a("PRIME", "PRIME_VIDEO", "PRIME", "AMAZON"); a("DISNEY", "DISNEY_PLUS", "DISNEY")
        a("APPS", "APPS"); a("SUBTITLE", "SUBTITLE", "SUBTITLES", "CC"); a("AUDIO", "AUDIO", "MTS", "SAP", "LANG")
        a("SLEEP", "SLEEP"); a("ASPECT", "ASPECT", "WIDE", "ZOOM", "P_SIZE"); a("PIC_MODE", "PICTURE", "P_MODE", "PICTURE_MODE")
        a("SOUND_MODE", "SOUND", "S_MODE"); a("TEXT", "TEXT", "TXT", "TELETEXT"); a("FAV", "FAV", "FAVORITE", "FAVORITES")
        a("SEARCH", "SEARCH"); a("TV", "TV")
    }

    fun teclaCanonica(nombre: String): String {
        val s = nombre.trim().uppercase().replace("+", "_PLUS").replace("-", "_MINUS")
            .replace(Regex("[^A-Z0-9]+"), "_").trim('_').replace(Regex("^KEY_(?=[A-Z])"), "")
        return ALIAS[s] ?: ALIAS.entries.firstOrNull { it.key.replace("_", "") == s.replace("_", "") }?.value
            ?: "X:${nombre.trim().take(24)}"
    }

    /** Lee un archivo .ir de Flipper Zero. Devuelve los botones reconocidos (los repetidos se ignoran). */
    fun importar(texto: String): Map<String, Senal> {
        val out = LinkedHashMap<String, Senal>()
        var b = HashMap<String, String>()
        fun cerrar() {
            val nombre = b["name"] ?: return
            val s: Senal? = runCatching {
                when (b["type"]) {
                    "parsed" -> b["protocol"]?.takeIf { it in Codificador.PROTOCOLOS }?.let {
                        Senal.Protocolo(it, bytesLE(b.getValue("address")), bytesLE(b.getValue("command")))
                    }
                    "raw" -> Senal.Cruda(
                        b["frequency"]?.toDouble()?.toInt() ?: 38_000,
                        b.getValue("data").trim().split(Regex("\\s+")).map { it.toInt() }.toIntArray(),
                    )
                    else -> null
                }
            }.getOrNull()
            if (s != null) out.putIfAbsent(teclaCanonica(nombre), s)
        }
        for (linea in texto.lines()) {
            val l = linea.trim()
            if (l.startsWith("#")) { cerrar(); b = HashMap(); continue }
            val i = l.indexOf(':')
            if (i <= 0) continue
            val k = l.substring(0, i).trim().lowercase()
            if (k == "name" && "name" in b) { cerrar(); b = HashMap() }
            b[k] = l.substring(i + 1).trim()
        }
        cerrar()
        return out
    }

    /** Escribe un .ir de Flipper Zero. Protocolos que Flipper no conoce (JVC, Sharp, Panasonic) van en bruto. */
    fun exportar(botones: Map<String, Senal>, comentario: String): String = buildString {
        append("Filetype: IR signals file\nVersion: 1\n# $comentario\n")
        for ((k, s) in botones) {
            append("#\nname: ").append(if (k.startsWith("X:")) k.removePrefix("X:") else k).append('\n')
            if (s is Senal.Protocolo && s.protocolo !in setOf("JVC", "Sharp", "Panasonic")) {
                append("type: parsed\nprotocol: ${s.protocolo}\n")
                append("address: ${bytesTexto(s.direccion)}\ncommand: ${bytesTexto(s.comando)}\n")
            } else {
                val t = Codificador.codificar(s)
                append("type: raw\nfrequency: ${t.frecuencia}\nduty_cycle: 0.330000\n")
                append("data: ${t.primera.joinToString(" ")}\n")
            }
        }
    }

    /**
     * Código Pronto Hex (formato 0000 de aprendizaje), p. ej. «0000 006D 0022 0002 0157 00AC …».
     * Se envía la secuencia de una vez seguida de la de repetición si la primera está vacía.
     */
    fun pronto(texto: String): Senal.Cruda? = runCatching {
        val w = texto.trim().split(Regex("[\\s,]+")).filter { it.isNotEmpty() }.map { it.toInt(16) }
        require(w.size >= 6 && w[0] == 0)
        val periodo = w[1] * 0.241246 // µs por ciclo de portadora
        val frecuencia = (1_000_000 / periodo).toInt()
        val n1 = w[2]; val n2 = w[3]
        val pares = w.drop(4)
        val usar = if (n1 > 0) pares.take(n1 * 2) else pares.drop(n1 * 2).take(n2 * 2)
        require(usar.size >= 4)
        val tiempos = usar.map { (it * periodo).toInt().coerceAtLeast(1) }.toIntArray()
        Senal.Cruda(frecuencia, tiempos)
    }.getOrNull()

    /** Tiempos en bruto escritos a mano: «9000 4500 560 560…» (µs, empezando por pulso). */
    fun crudos(frecuencia: Int, texto: String): Senal.Cruda? = runCatching {
        val t = texto.trim().split(Regex("[\\s,;]+")).filter { it.isNotEmpty() }.map { kotlin.math.abs(it.toInt()) }
        require(t.size >= 2)
        Senal.Cruda(frecuencia, t.toIntArray())
    }.getOrNull()

    private fun bytesLE(t: String): Long {
        var v = 0L
        t.trim().split(Regex("\\s+")).forEachIndexed { i, b -> v = v or (b.toLong(16) shl (8 * i)) }
        return v
    }

    private fun bytesTexto(v: Long) = (0 until 4).joinToString(" ") { "%02X".format((v shr (8 * it)) and 0xFF) }
}
