package app.irmando

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.irmando.ui.App
import app.irmando.ui.Estado

class MainActivity : ComponentActivity() {
    private lateinit var estado: Estado
    private var repeticion: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        estado = Estado(this)
        estado.emisor.alEmitir = { activo -> runOnUiThread { estado.emitiendo = activo } }
        setContent { App(estado) }
    }

    /** Con la opción activada, los botones de volumen del teléfono suben/bajan el volumen de la TV. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val tecla = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> "VOL_UP"
            KeyEvent.KEYCODE_VOLUME_DOWN -> "VOL_DOWN"
            else -> return super.dispatchKeyEvent(event)
        }
        if (!estado.almacen.teclasVolumen || estado.actual == null) return super.dispatchKeyEvent(event)
        val senal = estado.botones()[tecla] ?: return super.dispatchKeyEvent(event)
        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                repeticion?.let { estado.emisor.soltar(it) }
                repeticion = estado.emisor.mantener(senal)
            }
            KeyEvent.ACTION_UP -> { repeticion?.let { estado.emisor.soltar(it) }; repeticion = null }
        }
        return true
    }

    override fun onPause() {
        super.onPause()
        repeticion?.let { estado.emisor.soltar(it) }
        repeticion = null
    }
}
