package app.irmando.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.irmando.datos.BaseCodigos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun App(estado: Estado) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) {
        estado.base = withContext(Dispatchers.Default) { BaseCodigos.cargar(ctx) }
        estado.refrescarMosaico()
    }
    LaunchedEffect(estado.aviso) {
        if (estado.aviso != null) { delay(3500); estado.aviso = null }
    }
    BackHandler(enabled = estado.pila.size > 1 || estado.modoEdicion) {
        if (estado.modoEdicion && estado.pantalla == Pantalla.Mando) estado.modoEdicion = false else estado.atras()
    }
    TemaMando {
        Box(Modifier.fillMaxSize()) {
            when (val p = estado.pantalla) {
                Pantalla.Mando -> PantallaMando(estado)
                Pantalla.Marcas -> PantallaMarcas(estado)
                is Pantalla.Asistente -> PantallaAsistente(estado, p.marca)
                Pantalla.Busqueda -> PantallaBusqueda(estado)
                is Pantalla.EditarBoton -> PantallaEditarBoton(estado, p.tecla)
                Pantalla.Ajustes -> PantallaAjustes(estado)
            }
            estado.aviso?.let { Snackbar(Modifier.align(Alignment.BottomCenter).padding(16.dp)) { Text(it) } }
        }
    }
}
