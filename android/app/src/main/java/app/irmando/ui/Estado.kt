package app.irmando.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.irmando.datos.Almacen
import app.irmando.datos.BaseCodigos
import app.irmando.datos.Mando
import app.irmando.datos.Senal
import app.irmando.datos.Televisor
import app.irmando.ir.Emisor

/** Pantallas de la app (navegación simple con pila). */
sealed interface Pantalla {
    data object Mando : Pantalla
    data object Marcas : Pantalla
    data class Asistente(val marca: String) : Pantalla
    data object Busqueda : Pantalla
    data class EditarBoton(val tecla: String) : Pantalla
    data object Ajustes : Pantalla
}

/** Estado de la app compartido por las pantallas. */
class Estado(ctx: Context) {
    val almacen = Almacen(ctx)
    val emisor = Emisor.de(ctx)

    var base by mutableStateOf<BaseCodigos?>(null)
    var televisores by mutableStateOf(almacen.televisores())
        private set
    var actual by mutableStateOf(televisores.firstOrNull { it.id == almacen.actualId } ?: televisores.firstOrNull())
        private set
    var emitiendo by mutableStateOf(false)
    var modoEdicion by mutableStateOf(false)
    var pila by mutableStateOf(listOf<Pantalla>(Pantalla.Mando))
        private set
    var aviso by mutableStateOf<String?>(null)

    val pantalla: Pantalla get() = pila.last()
    fun ir(p: Pantalla) { pila = pila + p }
    fun atras(): Boolean = if (pila.size > 1) { pila = pila.dropLast(1); true } else false
    fun aInicio() { pila = listOf(Pantalla.Mando) }

    /** Botones efectivos del televisor: los de su mando de la base más los propios (que mandan). */
    fun botones(tv: Televisor? = actual): Map<String, Senal> {
        tv ?: return emptyMap()
        val delMando = base?.mando(tv.refMando)?.botones.orEmpty()
        return delMando + tv.propios
    }

    fun mandoDe(tv: Televisor?): Mando? = base?.mando(tv?.refMando)

    fun seleccionar(tv: Televisor?) {
        actual = tv
        almacen.actualId = tv?.id
        refrescarMosaico()
    }

    fun guardar(tv: Televisor, seleccionar: Boolean = true) {
        almacen.guardar(tv)
        televisores = almacen.televisores()
        if (seleccionar || actual?.id == tv.id) seleccionar(televisores.first { it.id == tv.id })
    }

    fun borrar(tv: Televisor) {
        almacen.borrar(tv.id)
        televisores = almacen.televisores()
        seleccionar(televisores.firstOrNull { it.id == almacen.actualId } ?: televisores.firstOrNull())
    }

    /** Crea un televisor a partir de un mando de la base. */
    fun crearDesde(m: Mando, nombre: String) {
        guardar(Televisor(almacen.nuevoId(), nombre, m.ref, emptyMap()))
    }

    fun asignar(tecla: String, senal: Senal?) {
        val tv = actual ?: return
        val propios = tv.propios.toMutableMap()
        if (senal == null) propios.remove(tecla) else propios[tecla] = senal
        guardar(tv.copy(propios = propios))
    }

    fun refrescarMosaico() {
        val b = botones()
        almacen.encendidoActual = b["POWER"] ?: b["POWER_OFF"] ?: b["POWER_ON"]
        almacen.nombreActual = actual?.nombre
    }

    fun enviar(tecla: String): Boolean {
        val s = botones()[tecla] ?: return false
        emisor.enviar(s)
        return true
    }
}
