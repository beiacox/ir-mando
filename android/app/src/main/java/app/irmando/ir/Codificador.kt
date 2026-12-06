package app.irmando.ir

import app.irmando.datos.Senal

/**
 * Señal lista para el emisor: [primera] se manda al pulsar; mientras se mantiene pulsado se manda
 * [repeticion] cada vez (ya incluye su silencio final). Tiempos en microsegundos, empezando por pulso.
 */
class Trama(val frecuencia: Int, val primera: IntArray, val repeticion: IntArray) {
    val duracionUs: Long get() = primera.sumOf { it.toLong() }
}

/**
 * Codifica los protocolos de la base (mismas convenciones de dirección/comando que Flipper Zero, para
 * que los archivos .ir importados funcionen tal cual) más JVC, Sharp y Panasonic del formato IRP de irdb.
 */
object Codificador {

    /** Bit de conmutación de RC5/RC6: cambia en cada pulsación nueva, no en las repeticiones. */
    @Volatile private var conmutador = false

    val PROTOCOLOS = listOf(
        "NEC", "NECext", "NEC42", "NEC42ext", "Samsung32", "RC5", "RC5X", "RC6", "SIRC", "SIRC15", "SIRC20",
        "Kaseikyo", "Panasonic", "RCA", "Pioneer", "JVC", "Sharp",
    )

    /** [repeticion] = true cuando se reenvía por mantener pulsado (no cambia el conmutador RC5/RC6). */
    fun codificar(s: Senal, repeticion: Boolean = false): Trama = when (s) {
        is Senal.Cruda -> {
            val t = s.tiempos
            Trama(s.frecuencia, t, conSilencio(t, 40_000))
        }
        is Senal.Protocolo -> protocolo(s.protocolo, s.direccion, s.comando, !repeticion)
    }

    private fun protocolo(p: String, a: Long, c: Long, nueva: Boolean): Trama {
        return when (p) {
            "NEC" -> nec(a and 0xFF or ((a.inv() and 0xFF) shl 8) or ((c and 0xFF) shl 16) or ((c.inv() and 0xFF) shl 24), 32)
            "NECext" -> nec((a and 0xFFFF) or ((c and 0xFFFF) shl 16), 32)
            "NEC42" -> nec(
                (a and 0x1FFF) or ((a.inv() and 0x1FFF) shl 13) or ((c and 0xFF) shl 26) or ((c.inv() and 0xFF) shl 34), 42,
                repeticionAiwa = true,
            )
            "NEC42ext" -> nec((a and 0x3FFFFFF) or ((c and 0xFFFF) shl 26), 42, repeticionAiwa = true)
            "Samsung32" -> {
                // Dirección de 8 bits (se repite) o de 16 bits (variante NECx de irdb).
                val dir = if (a > 0xFF) a and 0xFFFF else (a and 0xFF) or ((a and 0xFF) shl 8)
                val datos = dir or ((c and 0xFF) shl 16) or ((c.inv() and 0xFF) shl 24)
                val f = distancia(4500, 4500, 550, 550, 1650, datos, 32, 550)
                Trama(38_000, f, conSilencio(f, 108_000 - f.sum()))
            }
            "RC5", "RC5X" -> {
                if (nueva) conmutador = !conmutador
                rc5(a.toInt(), c.toInt(), p == "RC5X")
            }
            "RC6" -> {
                if (nueva) conmutador = !conmutador
                rc6(a.toInt(), c.toInt())
            }
            "SIRC", "SIRC15", "SIRC20" -> {
                val bits = when (p) { "SIRC" -> 12; "SIRC15" -> 15; else -> 20 }
                val mascara = when (p) { "SIRC" -> 0x1FL; "SIRC15" -> 0xFFL; else -> 0x1FFFL }
                val datos = (c and 0x7F) or ((a and mascara) shl 7)
                val f = distancia(2400, 600, 600, 600, 600, datos, bits, 0, sirc = true)
                val una = conSilencio(f, 45_000 - f.sum())
                Trama(40_000, una + una + f, una)
            }
            "Kaseikyo" -> {
                val id = ((a shr 24) and 3).toInt()
                val vendor = ((a shr 8) and 0xFFFF).toInt()
                val g1 = ((a shr 4) and 0xF).toInt()
                val g2 = (a and 0xF).toInt()
                val b = IntArray(6)
                b[0] = vendor and 0xFF; b[1] = vendor shr 8
                var par = b[0] xor b[1]; par = (par and 0xF) xor (par shr 4)
                b[2] = (par and 0xF) or (g1 shl 4)
                b[3] = g2 or ((c.toInt() and 0xF) shl 4)
                b[4] = (id shl 6) or ((c.toInt() shr 4) and 0x3F)
                b[5] = b[2] xor b[3] xor b[4]
                kaseikyo(b)
            }
            "Panasonic" -> {
                // IRP: vendor 0x2002, D, S, F, D^S^F
                val d = (a and 0xFF).toInt(); val s = ((a shr 8) and 0xFF).toInt(); val f = (c and 0xFF).toInt()
                kaseikyo(intArrayOf(0x02, 0x20, d, s, f, d xor s xor f))
            }
            "RCA" -> {
                val datos = (a and 0xF) or ((c and 0xFF) shl 4) or ((a.inv() and 0xF) shl 12) or ((c.inv() and 0xFF) shl 16)
                val f = distancia(4000, 4000, 500, 1000, 2000, datos, 24, 500)
                Trama(38_000, f, conSilencio(f, 8_000))
            }
            "Pioneer" -> {
                val datos = (a and 0xFF) or ((a.inv() and 0xFF) shl 8) or ((c and 0xFF) shl 16) or ((c.inv() and 0xFF) shl 24)
                val f = distancia(8500, 4225, 500, 500, 1500, datos, 32, 500)
                val una = conSilencio(f, 26_000)
                Trama(40_000, una + f, una)
            }
            "JVC" -> {
                val datos = (a and 0xFF) or ((c and 0xFF) shl 8)
                val f = distancia(8400, 4200, 525, 525, 1575, datos, 16, 525)
                val sinCabecera = distancia(0, 0, 525, 525, 1575, datos, 16, 525)
                Trama(38_000, conSilencio(f, 23_625) + sinCabecera, conSilencio(sinCabecera, 23_625))
            }
            "Sharp" -> {
                // IRP: (D:5,F:8,1:2,1,-165, D:5,~F:8,2:2,1,-165)  unidad 264 µs
                val d = a and 0x1F; val f = c and 0xFF
                val m1 = d or (f shl 5) or (1L shl 13)
                val m2 = d or ((f.inv() and 0xFF) shl 5) or (2L shl 13)
                val t1 = conSilencio(distancia(0, 0, 264, 792, 1848, m1, 15, 264), 43_560)
                val t2 = conSilencio(distancia(0, 0, 264, 792, 1848, m2, 15, 264), 43_560)
                Trama(38_000, t1 + t2, t1 + t2)
            }
            else -> throw IllegalArgumentException("Protocolo no soportado: $p")
        }
    }

    // ---------------------------------------------------------------- familias

    private fun nec(datos: Long, bits: Int, repeticionAiwa: Boolean = false): Trama {
        val f = distancia(9000, 4500, 560, 560, 1690, datos, bits, 560)
        val rep = if (repeticionAiwa) {
            // Aiwa (IRP «(16,-8,1,-165)*», unidad 550 µs): 8,8 ms + 4,4 ms + 550 µs y 90,75 ms de silencio.
            conSilencio(intArrayOf(8800, 4400, 550), 90_750)
        } else {
            // Repetición NEC: 9 ms + 2,25 ms + 560 µs cada 110 ms.
            conSilencio(intArrayOf(9000, 2250, 560), 110_000 - 11_810)
        }
        return Trama(38_000, f, rep)
    }

    private fun kaseikyo(b: IntArray): Trama {
        var datos = 0L
        for (i in b.indices) datos = datos or ((b[i].toLong() and 0xFF) shl (8 * i))
        val f = distancia(3456, 1728, 432, 432, 1296, datos, 48, 432)
        return Trama(37_000, f, conSilencio(f, 74_000))
    }

    /** Distancia de pulsos, LSB primero. Con [sirc] el valor del bit va en la longitud del pulso. */
    private fun distancia(
        cabPulso: Int, cabEspacio: Int, pulso: Int, esp0: Int, esp1: Int,
        datos: Long, bits: Int, pulsoFinal: Int, sirc: Boolean = false,
    ): IntArray {
        val l = ArrayList<Int>(bits * 2 + 4)
        if (cabPulso > 0) { l += cabPulso; l += cabEspacio }
        for (i in 0 until bits) {
            val uno = (datos shr i) and 1L == 1L
            if (sirc) { l += if (uno) 1200 else 600; l += 600 }
            else { l += pulso; l += if (uno) esp1 else esp0 }
        }
        if (sirc) l.removeAt(l.lastIndex) // SIRC termina en pulso
        else l += pulsoFinal
        return l.toIntArray()
    }

    /** Manchester: lista de niveles de medio bit → tiempos alternados empezando por pulso. */
    private fun deNiveles(niveles: List<Pair<Boolean, Int>>): IntArray {
        val out = ArrayList<Int>()
        var nivelActual: Boolean? = null
        for ((nivel, dur) in niveles) {
            if (out.isEmpty() && !nivel) continue // no se puede empezar con silencio
            if (nivel == nivelActual) out[out.lastIndex] += dur else { out += dur; nivelActual = nivel }
        }
        if (nivelActual == false) out.removeAt(out.lastIndex)
        return out.toIntArray()
    }

    private fun rc5(a: Int, c: Int, extendido: Boolean): Trama {
        val bits = ArrayList<Boolean>()
        bits += true
        bits += if (extendido) (c and 0x40) == 0 else true
        bits += conmutador
        for (i in 4 downTo 0) bits += (a shr i) and 1 == 1
        for (i in 5 downTo 0) bits += (c shr i) and 1 == 1
        val t = 889
        val niveles = bits.flatMap { if (it) listOf(false to t, true to t) else listOf(true to t, false to t) }
        val f = deNiveles(niveles)
        return Trama(36_000, f, conSilencio(f, 113_778 - f.sum()))
    }

    private fun rc6(a: Int, c: Int): Trama {
        val t = 444
        val niveles = ArrayList<Pair<Boolean, Int>>()
        niveles += true to 2666; niveles += false to 889
        fun bit(v: Boolean, u: Int = t) { if (v) { niveles += true to u; niveles += false to u } else { niveles += false to u; niveles += true to u } }
        bit(true)                  // bit de inicio
        repeat(3) { bit(false) }   // modo 0
        bit(conmutador, 2 * t)     // conmutador (doble ancho)
        for (i in 7 downTo 0) bit((a shr i) and 1 == 1)
        for (i in 7 downTo 0) bit((c shr i) and 1 == 1)
        val f = deNiveles(niveles)
        return Trama(36_000, f, conSilencio(f, 106_000 - f.sum()))
    }

    /** Devuelve la trama terminada en silencio de [silencio] µs (para concatenar o repetir). */
    fun conSilencio(t: IntArray, silencio: Int): IntArray {
        val s = maxOf(silencio, 5_000)
        return if (t.size % 2 == 1) t + s else t.copyOf().also { it[it.lastIndex] += s }
    }
}
