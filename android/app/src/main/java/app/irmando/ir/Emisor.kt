package app.irmando.ir

import android.content.Context
import android.hardware.ConsumerIrManager
import android.os.SystemClock
import android.util.Log
import app.irmando.datos.Senal
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Envía señales por el emisor infrarrojo del teléfono (ConsumerIrManager, permiso TRANSMIT_IR).
 * Todas las emisiones van por un único hilo para que no se mezclen; mantener pulsado repite.
 *
 * El ritmo lo marca el reloj, no `transmit()`: en algunos teléfonos (POCO F8 Pro / HyperOS) la llamada
 * vuelve antes de que la señal termine de salir, y si se encadenan envíos el controlador los rechaza
 * («ir-spi transmit too fast») y la TV recibe ráfagas rotas.
 */
class Emisor private constructor(ctx: Context) {
    private val ir = ctx.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "emisor-ir").apply { priority = Thread.MAX_PRIORITY } }
    private val pulsacion = AtomicInteger(0)
    /** Pausa tras cada señal; se puede ajustar para pruebas con `adb shell setprop debug.irmando.pausa <ms>`. */
    @Volatile private var separacionMs = SEPARACION_MS
    /** Momento (reloj de arranque, ms) a partir del cual se puede emitir la siguiente señal. */
    private var libreDesde = 0L

    /** Se llama (en el hilo del emisor) cada vez que sale una señal: sirve para el piloto de la interfaz. */
    @Volatile var alEmitir: ((Boolean) -> Unit)? = null

    val tieneEmisor: Boolean = runCatching { ir?.hasIrEmitter() == true }.getOrDefault(false)

    /** Rangos de portadora que admite el hardware (Hz), p. ej. 30000–60000. */
    val rangos: List<IntRange> = runCatching {
        ir?.carrierFrequencies?.map { it.minFrequency..it.maxFrequency }.orEmpty()
    }.getOrDefault(emptyList())

    /** Una pulsación corta. */
    fun enviar(s: Senal) {
        hilo.execute {
            val t = Codificador.codificar(s)
            emitir(t.primera, t.frecuencia)
        }
    }

    /**
     * Pulsación física: manda la trama al tocar y, mientras siga pulsado, las repeticiones del protocolo
     * (como un mando real: un toque corto es una sola orden). Devuelve un id para [soltar].
     */
    fun mantener(s: Senal): Int {
        val id = pulsacion.incrementAndGet()
        hilo.execute {
            separacionMs = leerPausaDepuracion() ?: SEPARACION_MS
            val t = Codificador.codificar(s)
            emitir(t.primera, t.frecuencia)
            // Mientras siga pulsado se reenvía la trama completa (no el código corto de repetición NEC):
            // con la pausa obligatoria entre envíos, la TV lo ve como pulsaciones seguidas, que es lo que
            // entienden todas. RC5/RC6 conservan el conmutador, así que para ellas sigue siendo «mantener».
            while (true) {
                esperarTurno()
                if (pulsacion.get() != id) break // se soltó mientras esperaba
                val r = Codificador.codificar(s, repeticion = true)
                emitir(r.primera, r.frecuencia)
            }
        }
        return id
    }

    fun soltar(id: Int) { pulsacion.compareAndSet(id, id + 1) }

    /** Envía y espera a que termine (para la búsqueda automática, que ya corre en segundo plano). */
    fun enviarYEsperar(s: Senal) {
        val t = Codificador.codificar(s)
        hilo.submit { emitir(t.primera, t.frecuencia) }.get()
    }

    /** Espera a que haya terminado de salir la señal anterior (más una pequeña separación). */
    private fun esperarTurno() = dormir(libreDesde - SystemClock.elapsedRealtime())

    private fun emitir(patron: IntArray, frecuencia: Int) {
        esperarTurno()
        val inicio = SystemClock.elapsedRealtime()
        val duracionMs = patron.sumOf { it.toLong() } / 1000
        alEmitir?.invoke(true)
        try {
            if (ir != null && tieneEmisor) {
                ir.transmit(ajustarFrecuencia(frecuencia), recortar(patron))
            } else {
                Log.i("Emisor", "Sin emisor IR (modo demostración): ${frecuencia} Hz, ${patron.size} tiempos")
            }
        } catch (e: Exception) {
            Log.w("Emisor", "Fallo al emitir", e)
        } finally {
            // Tanto si transmit() bloqueó mientras salía la señal como si volvió enseguida, la siguiente
            // espera a que acabe la señal y luego la pausa mínima del controlador.
            libreDesde = maxOf(inicio + duracionMs, SystemClock.elapsedRealtime()) + separacionMs
            alEmitir?.invoke(false)
        }
    }

    /** Si la portadora no está en los rangos del teléfono, usa la más cercana (casi siempre funciona). */
    private fun ajustarFrecuencia(f: Int): Int {
        if (rangos.isEmpty() || rangos.any { f in it }) return f
        return rangos.flatMap { listOf(it.first, it.last) }.minBy { kotlin.math.abs(it - f) }
    }

    /** Android solo emite patrones de menos de 2 s y con tiempos positivos. */
    private fun recortar(p: IntArray): IntArray {
        var suma = 0L
        val out = ArrayList<Int>(p.size)
        for (t in p) {
            val v = t.coerceIn(1, 1_000_000)
            if (suma + v > 1_900_000) break
            out += v; suma += v
        }
        return out.toIntArray()
    }

    private fun leerPausaDepuracion(): Long? = runCatching {
        Runtime.getRuntime().exec(arrayOf("getprop", "debug.irmando.pausa")).inputStream.bufferedReader().readText().trim().toLongOrNull()?.takeIf { it > 0 }
    }.getOrNull()

    private fun dormir(ms: Long) { if (ms > 0) try { Thread.sleep(ms) } catch (_: InterruptedException) {} }

    companion object {
        /**
         * Pausa mínima tras cada señal. El controlador IR del POCO F8 Pro (HyperOS) rechaza
         * («ir-spi transmit too fast») lo que llega antes de 250–300 ms desde el final del envío anterior
         * (medido en el teléfono: 250 ms → rechazos, 300 ms → ninguno). 320 ms deja margen.
         */
        const val SEPARACION_MS = 320L

        @Volatile private var instancia: Emisor? = null
        fun de(ctx: Context): Emisor = instancia ?: synchronized(this) {
            instancia ?: Emisor(ctx.applicationContext).also { instancia = it }
        }
    }
}
