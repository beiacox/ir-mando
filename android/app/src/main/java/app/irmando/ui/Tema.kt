package app.irmando.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Colores {
    val fondo = Color(0xFF0D1015)
    val superficie = Color(0xFF181C23)
    val boton = Color(0xFF232933)
    val botonPulsado = Color(0xFF34404F)
    val borde = Color(0xFF2E3542)
    val acento = Color(0xFF3DDC97)
    val texto = Color(0xFFE7EBF0)
    val tenue = Color(0xFF8A93A1)
    val encendido = Color(0xFFE5484D)
    val rojo = Color(0xFFE5484D)
    val verde = Color(0xFF30A46C)
    val amarillo = Color(0xFFF5D90A)
    val azul = Color(0xFF3E63DD)
    val netflix = Color(0xFFE50914)
    val youtube = Color(0xFFFF0033)
    val prime = Color(0xFF1399FF)
    val disney = Color(0xFF113CCF)
    val piloto = Color(0xFFFF3B3B)
}

@Composable
fun TemaMando(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Colores.acento,
            onPrimary = Color(0xFF00150B),
            background = Colores.fondo,
            surface = Colores.superficie,
            surfaceVariant = Colores.boton,
            onBackground = Colores.texto,
            onSurface = Colores.texto,
            onSurfaceVariant = Colores.tenue,
            error = Colores.encendido,
            surfaceContainer = Colores.superficie,
            surfaceContainerHigh = Colores.boton,
            surfaceContainerHighest = Colores.botonPulsado,
        ),
        content = contenido,
    )
}
