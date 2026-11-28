package app.irmando.datos

/** Una señal infrarroja: o bien protocolo + dirección + comando, o bien tiempos en bruto. */
sealed interface Senal {
    data class Protocolo(val protocolo: String, val direccion: Long, val comando: Long) : Senal
    class Cruda(val frecuencia: Int, val tiempos: IntArray) : Senal {
        override fun equals(other: Any?) = other is Cruda && other.frecuencia == frecuencia && other.tiempos.contentEquals(tiempos)
        override fun hashCode() = frecuencia * 31 + tiempos.contentHashCode()
    }

    /** Texto compacto para guardar: «P NEC 4 8» o «R 38000 9000,4500,…» (hex en dirección/comando). */
    fun serializar(): String = when (this) {
        is Protocolo -> "P $protocolo ${direccion.toString(16)} ${comando.toString(16)}"
        is Cruda -> "R $frecuencia ${tiempos.joinToString(",")}"
    }

    /** Clave para agrupar señales iguales (búsqueda automática). Las crudas se redondean a 50 µs. */
    fun huella(): String = when (this) {
        is Protocolo -> "$protocolo:$direccion:$comando"
        is Cruda -> "R:" + tiempos.take(40).joinToString(",") { ((it + 25) / 50).toString() }
    }

    fun descripcion(): String = when (this) {
        is Protocolo -> "$protocolo · dir 0x${direccion.toString(16).uppercase()} · cmd 0x${comando.toString(16).uppercase()}"
        is Cruda -> "Señal en bruto · ${frecuencia / 1000} kHz · ${tiempos.size} tiempos"
    }

    companion object {
        fun deserializar(s: String): Senal? = runCatching {
            val p = s.trim().split(' ', limit = 4)
            when (p[0]) {
                "P" -> Protocolo(p[1], p[2].toLong(16), p[3].toLong(16))
                "R" -> Cruda(p[1].toInt(), p[2].split(',').map { it.trim().toInt() }.toIntArray())
                else -> null
            }
        }.getOrNull()
    }
}

/** Un mando de la base de códigos. Las teclas son nombres canónicos ([Tecla]) o «X:<nombre original>». */
class Mando(
    val id: Int,
    val marca: String,
    val modelo: String,
    val fuente: String,
    val botones: Map<String, Senal>,
) {
    /** Identificador estable entre versiones de la base (el índice puede cambiar). */
    val ref: String get() = "$marca|$modelo|$fuente"
    val encendido: Senal? get() = botones["POWER"] ?: botones["POWER_OFF"] ?: botones["POWER_ON"]
    val nombre: String get() = "$marca $modelo"
}

/** Teclas canónicas del mando con su etiqueta en pantalla. */
enum class Tecla(val etiqueta: String) {
    POWER("Encender / apagar"), POWER_ON("Encender"), POWER_OFF("Apagar"),
    INPUT("Entrada"), MUTE("Silencio"), VOL_UP("Volumen +"), VOL_DOWN("Volumen −"),
    CH_UP("Canal +"), CH_DOWN("Canal −"),
    UP("Arriba"), DOWN("Abajo"), LEFT("Izquierda"), RIGHT("Derecha"), OK("OK"),
    MENU("Menú"), BACK("Atrás"), HOME("Inicio"), EXIT("Salir"), INFO("Info"), GUIDE("Guía"), SETTINGS("Ajustes"),
    NUM_0("0"), NUM_1("1"), NUM_2("2"), NUM_3("3"), NUM_4("4"), NUM_5("5"), NUM_6("6"), NUM_7("7"), NUM_8("8"), NUM_9("9"),
    DASH("—"), PREV_CH("Canal anterior"), CH_LIST("Lista de canales"),
    RED("Rojo"), GREEN("Verde"), YELLOW("Amarillo"), BLUE("Azul"),
    PLAY("Reproducir"), PAUSE("Pausa"), PLAY_PAUSE("Reproducir/pausa"), STOP("Detener"),
    REWIND("Retroceder"), FORWARD("Avanzar"), PREV("Anterior"), NEXT("Siguiente"), RECORD("Grabar"),
    NETFLIX("Netflix"), YOUTUBE("YouTube"), PRIME("Prime Video"), DISNEY("Disney+"), APPS("Aplicaciones"),
    SUBTITLE("Subtítulos"), AUDIO("Audio / idioma"), SLEEP("Apagado automático"), ASPECT("Formato de imagen"),
    PIC_MODE("Modo de imagen"), SOUND_MODE("Modo de sonido"), TEXT("Teletexto"), FAV("Favoritos"),
    SEARCH("Buscar"), TV("TV");

    companion object {
        private val porNombre = entries.associateBy { it.name }
        fun de(clave: String): Tecla? = porNombre[clave]
        fun etiqueta(clave: String): String = de(clave)?.etiqueta ?: clave.removePrefix("X:")
    }
}

/** Un televisor guardado por el usuario: un mando de la base más los botones que haya cambiado o añadido. */
data class Televisor(
    val id: String,
    val nombre: String,
    val refMando: String?,              // Mando.ref, o null si es totalmente personalizado/importado
    val propios: Map<String, Senal>,    // botones añadidos o reasignados (tienen prioridad)
)
