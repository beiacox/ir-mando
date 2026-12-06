package app.irmando.ir

import app.irmando.datos.FormatoIr
import app.irmando.datos.Senal
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CodificadorTest {

    /** Decodifica distancia de pulsos LSB primero (para comprobar lo que generamos). */
    private fun bits(t: IntArray, desde: Int, n: Int, umbral: Int): Long {
        var v = 0L
        for (i in 0 until n) if (t[desde + 2 * i + 1] > umbral) v = v or (1L shl i)
        return v
    }

    @Test fun nec_lg_power() {
        // LG: NEC dirección 0x04, comando 0x08 → bytes 04 FB 08 F7
        val t = Codificador.codificar(Senal.Protocolo("NEC", 0x04, 0x08))
        assertEquals(38_000, t.frecuencia)
        assertEquals(9000, t.primera[0]); assertEquals(4500, t.primera[1])
        assertEquals(2 + 64 + 1, t.primera.size)
        assertEquals(0xF708FB04L, bits(t.primera, 2, 32, 1000))
        assertArrayEquals(intArrayOf(9000, 2250, 560), t.repeticion.copyOf(3))
    }

    @Test fun necext_tal_cual() {
        val t = Codificador.codificar(Senal.Protocolo("NECext", 0x7F00, 0xEA15))
        assertEquals(0xEA157F00L, bits(t.primera, 2, 32, 1000))
    }

    @Test fun nec42_aiwa() {
        // Aiwa D=0x7B S=0 F=0x4F: 13 bits dir + 13 bits ~dir + 8 cmd + 8 ~cmd = 42 bits
        val t = Codificador.codificar(Senal.Protocolo("NEC42", 0x7B, 0x4F))
        assertEquals(2 + 84 + 1, t.primera.size)
        val v = bits(t.primera, 2, 42, 1000)
        assertEquals(0x7BL, v and 0x1FFF)
        assertEquals(0x1FFFL xor 0x7B, (v shr 13) and 0x1FFF)
        assertEquals(0x4FL, (v shr 26) and 0xFF)
        assertEquals(0xB0L, (v shr 34) and 0xFF)
        // Repetición propia de Aiwa, no la de NEC
        assertArrayEquals(intArrayOf(8800, 4400, 550, 90_750), t.repeticion)
    }

    @Test fun samsung_power() {
        // Samsung TV: dirección 0x07, comando 0x02 → 07 07 02 FD
        val t = Codificador.codificar(Senal.Protocolo("Samsung32", 0x07, 0x02))
        assertEquals(4500, t.primera[0])
        assertEquals(0xFD020707L, bits(t.primera, 2, 32, 1000))
    }

    @Test fun sirc_tres_tramas() {
        val t = Codificador.codificar(Senal.Protocolo("SIRC", 0x01, 0x15)) // Sony power
        assertEquals(40_000, t.frecuencia)
        assertEquals(3, t.primera.count { it == 2400 })
    }

    @Test fun rc5_duracion_y_conmutador() {
        val a = Codificador.codificar(Senal.Protocolo("RC5", 0x00, 0x0C))
        val b = Codificador.codificar(Senal.Protocolo("RC5", 0x00, 0x0C))
        val r = Codificador.codificar(Senal.Protocolo("RC5", 0x00, 0x0C), repeticion = true)
        // 14 bits × 1778 µs menos el primer medio bit (silencio inicial)
        assertEquals(14 * 1778 - 1778, a.primera.sum()) // empieza en «1» y acaba en «0»
        assertTrue("el conmutador cambia entre pulsaciones", !a.primera.contentEquals(b.primera))
        assertArrayEquals("la repetición no cambia el conmutador", b.primera, r.primera)
        assertTrue(a.primera.all { it == 889 || it == 1778 })
    }

    @Test fun rc6_cabecera() {
        val t = Codificador.codificar(Senal.Protocolo("RC6", 0x00, 0x0C))
        assertEquals(2666, t.primera[0]); assertEquals(889, t.primera[1])
        assertEquals(36_000, t.frecuencia)
    }

    @Test fun todos_los_protocolos_codifican() {
        for (p in Codificador.PROTOCOLOS) {
            val t = Codificador.codificar(Senal.Protocolo(p, 0x12, 0x34))
            assertTrue(p, t.primera.size > 8 && t.primera.all { it > 0 } && t.duracionUs < 2_000_000)
            assertTrue(p, t.repeticion.isNotEmpty())
        }
    }

    @Test fun toda_la_base_codifica() {
        val f = File("src/main/assets/codigos.txt")
        var n = 0
        f.forEachLine { l ->
            if (l.isEmpty() || l[0] == '#' || l[0] == '@') return@forEachLine
            val p = l.split('\t')
            val s = if (p[1] == "P") Senal.Protocolo(p[2], p[3].toLong(16), p[4].toLong(16))
            else Senal.Cruda(p[2].toInt(), p[3].split(',').map { it.toInt() }.toIntArray())
            val t = Codificador.codificar(s)
            assertTrue(l, t.primera.isNotEmpty() && t.primera.all { it > 0 })
            n++
        }
        assertTrue("señales leídas: $n", n > 10_000)
    }

    @Test fun correccion_ok_kogan_aiwa() {
        // OK comprobado en la AIWA Google TV del usuario: NEC 0x40 / 0x0A (el archivo original dice 0x89)
        var dentro = false
        var ok: String? = null
        File("src/main/assets/codigos.txt").forEachLine { l ->
            if (l.startsWith("@")) dentro = l.startsWith("@Kogan\tKALED50XU9210STB\t")
            else if (dentro && l.startsWith("OK\t")) ok = l
        }
        assertEquals("OK\tP\tNEC\t40\tA", ok)
    }

    @Test fun pronto_nec() {
        // Pronto de NEC (LG power) recortado a cabecera + 2 bits + final: frecuencia ≈ 38 kHz
        val s = FormatoIr.pronto("0000 006D 0004 0000 0157 00AC 0015 0015 0015 0041 0015 0689")
        assertNotNull(s)
        assertTrue(s!!.frecuencia in 37_500..38_500)
        assertTrue(s.tiempos[0] in 8900..9100)
    }

    @Test fun importar_exportar_flipper() {
        val ir = """
            Filetype: IR signals file
            Version: 1
            #
            name: Power
            type: parsed
            protocol: NEC
            address: 04 00 00 00
            command: 08 00 00 00
            #
            name: Vol_up
            type: raw
            frequency: 38000
            duty_cycle: 0.330000
            data: 9000 4500 560 560
        """.trimIndent()
        val b = FormatoIr.importar(ir)
        assertEquals(Senal.Protocolo("NEC", 4, 8), b["POWER"])
        assertTrue(b["VOL_UP"] is Senal.Cruda)
        val vuelta = FormatoIr.importar(FormatoIr.exportar(b, "prueba"))
        assertEquals(b, vuelta)
    }
}
