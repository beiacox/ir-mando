package app.irmando.datos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Televisores guardados y ajustes, en SharedPreferences (JSON). Sin dependencias externas. */
class Almacen(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("mando", Context.MODE_PRIVATE)

    fun televisores(): List<Televisor> {
        val arr = JSONArray(prefs.getString("televisores", "[]"))
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val propios = LinkedHashMap<String, Senal>()
            o.optJSONObject("propios")?.let { p -> p.keys().forEach { k -> Senal.deserializar(p.getString(k))?.let { propios[k] = it } } }
            Televisor(o.getString("id"), o.getString("nombre"), o.optString("ref").ifEmpty { null }, propios)
        }
    }

    private fun guardarTodos(lista: List<Televisor>) {
        val arr = JSONArray()
        lista.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id); put("nombre", t.nombre); put("ref", t.refMando ?: "")
                put("propios", JSONObject().apply { t.propios.forEach { (k, s) -> put(k, s.serializar()) } })
            })
        }
        prefs.edit().putString("televisores", arr.toString()).apply()
    }

    fun guardar(t: Televisor) {
        val lista = televisores().toMutableList()
        val i = lista.indexOfFirst { it.id == t.id }
        if (i >= 0) lista[i] = t else lista += t
        guardarTodos(lista)
    }

    fun borrar(id: String) {
        guardarTodos(televisores().filter { it.id != id })
        if (actualId == id) actualId = televisores().firstOrNull()?.id
    }

    fun nuevoId(): String = UUID.randomUUID().toString()

    var actualId: String?
        get() = prefs.getString("actual", null)
        set(v) { prefs.edit().putString("actual", v).apply() }

    /** Señal de encendido del televisor actual, para el mosaico de ajustes rápidos (sin cargar la base). */
    var encendidoActual: Senal?
        get() = prefs.getString("encendido_actual", null)?.let { Senal.deserializar(it) }
        set(v) { prefs.edit().putString("encendido_actual", v?.serializar()).apply() }
    var nombreActual: String?
        get() = prefs.getString("nombre_actual", null)
        set(v) { prefs.edit().putString("nombre_actual", v).apply() }

    var vibrar: Boolean
        get() = prefs.getBoolean("vibrar", true)
        set(v) { prefs.edit().putBoolean("vibrar", v).apply() }
    var teclasVolumen: Boolean
        get() = prefs.getBoolean("teclas_volumen", true)
        set(v) { prefs.edit().putBoolean("teclas_volumen", v).apply() }
    /** Milisegundos entre códigos en la búsqueda automática. */
    var intervaloBusqueda: Int
        get() = prefs.getInt("intervalo_busqueda", 1500)
        set(v) { prefs.edit().putInt("intervalo_busqueda", v).apply() }
    var mostrarNumeros: Boolean
        get() = prefs.getBoolean("mostrar_numeros", false)
        set(v) { prefs.edit().putBoolean("mostrar_numeros", v).apply() }
}
