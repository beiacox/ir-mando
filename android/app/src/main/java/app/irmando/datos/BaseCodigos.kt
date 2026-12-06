package app.irmando.datos

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader

/** Señal de encendido compartida por uno o varios mandos (para la búsqueda automática). */
class GrupoEncendido(val senal: Senal, val mandos: List<Mando>) {
    val marcas: String get() = mandos.map { it.marca }.distinct().take(4).joinToString(", ") +
        if (mandos.map { it.marca }.distinct().size > 4) "…" else ""
}

/**
 * Base de códigos de TV incluida en la app (assets/codigos.txt, generada por
 * herramientas/construir_base.py a partir de Flipper-IRDB y probonopd/irdb).
 */
class BaseCodigos(val mandos: List<Mando>) {

    private val porRef = mandos.associateBy { it.ref }

    val marcas: List<String> = mandos.map { it.marca }.distinct()
        .sortedWith(compareBy<String>({ it != "AIWA" }, { it == "Universal" }, { it.lowercase() }))

    fun mando(ref: String?): Mando? = ref?.let { porRef[it] }
    fun deMarca(marca: String): List<Mando> = mandos.filter { it.marca == marca }

    /**
     * Grupos de encendido para probar una marca: primero los de la marca y, si es AIWA (u otra marca
     * blanca), después los códigos genéricos de Android/Google TV de los fabricantes que la producen.
     */
    fun gruposParaMarca(marca: String): List<GrupoEncendido> {
        // Primero los mandos comprobados en una TV real de esa marca, luego los de la marca y sus OEM.
        val verificados = agrupar(VERIFICADOS[marca].orEmpty().mapNotNull { mando(it) })
        val propios = agrupar(deMarca(marca))
        val oem = if (marca in MARCAS_BLANCAS) agrupar(mandos.filter { it.marca in FABRICANTES_OEM }) else emptyList()
        return (verificados + propios + oem).distinctBy { it.senal.huella() }
    }

    /** Todos los encendidos distintos: primero AIWA y sus OEM, luego los más compartidos. */
    val todosLosEncendidos: List<GrupoEncendido> by lazy {
        val prioridad = gruposParaMarca("AIWA")
        val ya = prioridad.map { it.senal.huella() }.toSet()
        prioridad + agrupar(mandos).filter { it.senal.huella() !in ya }.sortedByDescending { it.mandos.size }
    }

    private fun agrupar(lista: List<Mando>): List<GrupoEncendido> {
        val mapa = LinkedHashMap<String, MutableList<Mando>>()
        val senales = HashMap<String, Senal>()
        for (m in lista) {
            val s = m.encendido ?: continue
            val h = s.huella()
            mapa.getOrPut(h) { mutableListOf() } += m
            senales.putIfAbsent(h, s)
        }
        return mapa.map { (h, ms) -> GrupoEncendido(senales.getValue(h), ms) }
    }

    companion object {
        /**
         * Mandos de la base comprobados en televisores reales de una marca (Mando.ref). Van los primeros.
         * AIWA Google TV de RD (2026-12-06): el Kogan KALED50XU9210STB controla todo (OK corregido en la base).
         */
        val VERIFICADOS = mapOf("AIWA" to listOf("Kogan|KALED50XU9210STB|flipper"))

        /** Marcas que venden TV fabricadas por terceros (sus mandos suelen ser los del fabricante). */
        val MARCAS_BLANCAS = setOf("AIWA")
        /** Fabricantes/plataformas de Android TV y Google TV genéricos cuyos códigos se prueban para AIWA. */
        val FABRICANTES_OEM = setOf(
            "Android", "TCL", "Hisense", "Xiaomi", "Skyworth", "FFalcon", "Haier", "Kogan", "onn.", "Element",
            "Westinghouse", "Sansui", "Hyundai", "Changhong", "Konka", "Polaroid", "Insignia", "Bauhn", "Seiki",
            "Sceptre", "Daewoo", "Akai", "Funai", "Philips",
        )

        @Volatile private var cache: BaseCodigos? = null

        fun cargar(ctx: Context): BaseCodigos = cache ?: synchronized(this) {
            cache ?: leer(ctx).also { cache = it }
        }

        private fun leer(ctx: Context): BaseCodigos {
            val mandos = ArrayList<Mando>(600)
            var marca = ""; var modelo = ""; var fuente = ""
            var botones = LinkedHashMap<String, Senal>()
            fun cerrar() {
                if (marca.isNotEmpty() && botones.isNotEmpty()) mandos += Mando(mandos.size, marca, modelo, fuente, botones)
                botones = LinkedHashMap()
            }
            BufferedReader(InputStreamReader(ctx.assets.open("codigos.txt"), Charsets.UTF_8)).useLines { lineas ->
                for (l in lineas) {
                    if (l.isEmpty() || l[0] == '#') continue
                    if (l[0] == '@') {
                        cerrar()
                        val p = l.substring(1).split('\t')
                        marca = p[0]; modelo = p.getOrElse(1) { "" }; fuente = p.getOrElse(2) { "" }
                        continue
                    }
                    val p = l.split('\t')
                    val s = when (p.getOrNull(1)) {
                        "P" -> Senal.Protocolo(p[2], p[3].toLong(16), p[4].toLong(16))
                        "R" -> Senal.Cruda(p[2].toInt(), p[3].split(',').map { it.toInt() }.toIntArray())
                        else -> null
                    }
                    if (s != null) botones[p[0]] = s
                }
            }
            cerrar()
            return BaseCodigos(mandos)
        }
    }
}
