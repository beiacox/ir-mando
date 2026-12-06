package app.irmando.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Botón del mando. Al pulsar emite la tecla y, si se mantiene, repite (volumen, canales, flechas).
 * Si el televisor no tiene esa tecla se ve apagado; en modo edición abre el editor de la tecla.
 */
@Composable
fun BotonIr(
    estado: Estado,
    tecla: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    texto: String? = null,
    tam: Dp = 64.dp,
    ancho: Dp = tam,
    forma: Shape = CircleShape,
    fondo: Color = Colores.boton,
    tinta: Color = Colores.texto,
    tamTexto: TextUnit = 15.sp,
) {
    val senal = estado.botones()[tecla]
    val activo = senal != null || estado.modoEdicion
    val vista = LocalView.current
    var pulsado by remember { mutableStateOf(false) }
    val etiqueta = app.irmando.datos.Tecla.etiqueta(tecla)
    val tintaFinal = if (activo) tinta else tinta.copy(alpha = 0.3f)
    Box(
        modifier
            .size(ancho, tam)
            .clip(forma)
            // Inactivo = colores atenuados (sin capa de transparencia: con Modifier.alpha el fondo de los
            // botones activos desaparecía al cargar la base).
            .background(if (pulsado) Colores.botonPulsado else if (activo) fondo else fondo.copy(alpha = fondo.alpha * 0.35f))
            .border(1.dp, if (estado.modoEdicion) Colores.acento.copy(alpha = 0.6f) else Colores.borde, forma)
            .semantics {
                contentDescription = etiqueta
                role = Role.Button
                onClick { if (estado.modoEdicion) estado.ir(Pantalla.EditarBoton(tecla)) else estado.enviar(tecla); true }
            }
            .pointerInput(tecla, senal, estado.modoEdicion) {
                detectTapGestures(onPress = {
                    if (estado.modoEdicion) {
                        if (tryAwaitRelease()) estado.ir(Pantalla.EditarBoton(tecla))
                        return@detectTapGestures
                    }
                    val s = senal ?: return@detectTapGestures
                    pulsado = true
                    if (estado.almacen.vibrar) vista.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    val id = estado.emisor.mantener(s)
                    tryAwaitRelease()
                    estado.emisor.soltar(id)
                    pulsado = false
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            icono != null -> Icon(icono, contentDescription = null, tint = tintaFinal, modifier = Modifier.size(tam * 0.42f))
            else -> Text(texto ?: etiqueta, color = tintaFinal, fontSize = tamTexto, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** Balancín vertical (+ arriba, − abajo) para volumen y canales. */
@Composable
fun Balancin(estado: Estado, arriba: String, abajo: String, etiqueta: String, iconoArriba: ImageVector, iconoAbajo: ImageVector) {
    Column(
        Modifier
            .clip(RoundedCornerShape(40.dp))
            .background(Colores.boton)
            .border(1.dp, Colores.borde, RoundedCornerShape(40.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BotonIr(estado, arriba, icono = iconoArriba, tam = 66.dp, ancho = 72.dp, forma = RoundedCornerShape(36.dp))
        Text(etiqueta, color = Colores.tenue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        BotonIr(estado, abajo, icono = iconoAbajo, tam = 66.dp, ancho = 72.dp, forma = RoundedCornerShape(36.dp))
    }
}

/** Piloto rojo que se enciende mientras sale señal por el infrarrojo. */
@Composable
fun Piloto(encendido: Boolean) {
    Box(
        Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (encendido) Colores.piloto else Colores.borde),
    )
}
