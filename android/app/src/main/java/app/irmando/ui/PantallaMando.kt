package app.irmando.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.irmando.datos.Tecla

/** Teclas que ya tienen sitio fijo en el mando (el resto sale en «Más botones»). */
private val EN_PANTALLA = setOf(
    "POWER", "INPUT", "MUTE", "VOL_UP", "VOL_DOWN", "CH_UP", "CH_DOWN", "UP", "DOWN", "LEFT", "RIGHT", "OK",
    "MENU", "BACK", "HOME", "EXIT", "INFO", "SETTINGS", "GUIDE", "PREV_CH", "CH_LIST", "APPS",
    "NETFLIX", "YOUTUBE", "PRIME", "DISNEY", "RED", "GREEN", "YELLOW", "BLUE",
    "REWIND", "PLAY", "PAUSE", "PLAY_PAUSE", "STOP", "FORWARD", "PREV", "NEXT", "RECORD", "SUBTITLE", "DASH",
) + (0..9).map { "NUM_$it" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaMando(estado: Estado) {
    val tv = estado.actual
    var menuTv by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = Colores.fondo,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Colores.fondo),
                title = {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).padding(4.dp),
                        ) {
                            TextButton(onClick = { menuTv = true }) {
                                Text(tv?.nombre ?: "Mando IR", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Colores.texto)
                                Icon(Icons.Rounded.ExpandMore, null, tint = Colores.tenue)
                            }
                        }
                        DropdownMenu(menuTv, onDismissRequest = { menuTv = false }) {
                            estado.televisores.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.nombre) },
                                    leadingIcon = { if (t.id == tv?.id) Icon(Icons.Rounded.Check, null) },
                                    onClick = { menuTv = false; estado.seleccionar(t) },
                                )
                            }
                            if (estado.televisores.isNotEmpty()) HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Añadir televisor") },
                                leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                onClick = { menuTv = false; estado.ir(Pantalla.Marcas) },
                            )
                        }
                    }
                },
                actions = {
                    Piloto(estado.emitiendo)
                    Spacer(Modifier.width(8.dp))
                    if (tv != null) {
                        IconButton(onClick = { estado.modoEdicion = !estado.modoEdicion }) {
                            Icon(if (estado.modoEdicion) Icons.Rounded.Check else Icons.Rounded.Edit, "Editar botones",
                                tint = if (estado.modoEdicion) Colores.acento else Colores.texto)
                        }
                    }
                    IconButton(onClick = { estado.ir(Pantalla.Ajustes) }) { Icon(Icons.Rounded.Settings, "Ajustes") }
                },
            )
        },
    ) { pad ->
        if (tv == null) {
            Bienvenida(estado, Modifier.padding(pad))
            return@Scaffold
        }
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (estado.modoEdicion) {
                Text(
                    "Modo edición: toca cualquier botón para asignarle o cambiarle el código. Pulsa ✓ arriba al terminar.",
                    color = Colores.acento, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (!estado.emisor.tieneEmisor) AvisoSinEmisor()
            // Fila superior: encendido, entrada, silencio
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BotonIr(estado, "POWER", icono = Icons.Rounded.PowerSettingsNew, tam = 72.dp, fondo = Colores.encendido, tinta = Color.White)
                BotonIr(estado, "INPUT", icono = Icons.Rounded.Input)
                BotonIr(estado, "MUTE", icono = Icons.Rounded.VolumeOff)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BotonIr(estado, "HOME", icono = Icons.Rounded.Home, tam = 52.dp, ancho = 92.dp, forma = RoundedCornerShape(26.dp))
                BotonIr(estado, "MENU", icono = Icons.Rounded.Menu, tam = 52.dp, ancho = 92.dp, forma = RoundedCornerShape(26.dp))
                BotonIr(estado, "BACK", icono = Icons.AutoMirrored.Rounded.ArrowBack, tam = 52.dp, ancho = 92.dp, forma = RoundedCornerShape(26.dp))
            }
            Cruceta(estado)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BotonIr(estado, "EXIT", icono = Icons.Rounded.Close, tam = 52.dp, ancho = 92.dp, forma = RoundedCornerShape(26.dp))
                BotonIr(estado, "INFO", icono = Icons.Rounded.Info, tam = 52.dp, ancho = 92.dp, forma = RoundedCornerShape(26.dp))
                BotonIr(estado, "SETTINGS", icono = Icons.Rounded.Tune, tam = 52.dp, ancho = 92.dp, forma = RoundedCornerShape(26.dp))
            }
            // Volumen y canales
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Balancin(estado, "VOL_UP", "VOL_DOWN", "VOL", Icons.Rounded.Add, Icons.Rounded.Remove)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BotonIr(estado, "GUIDE", texto = "GUÍA", tam = 44.dp, ancho = 96.dp, forma = RoundedCornerShape(22.dp), tamTexto = 13.sp)
                    BotonIr(estado, "PREV_CH", icono = Icons.Rounded.History, tam = 44.dp, ancho = 96.dp, forma = RoundedCornerShape(22.dp))
                    BotonIr(estado, "CH_LIST", icono = Icons.AutoMirrored.Rounded.ListAlt, tam = 44.dp, ancho = 96.dp, forma = RoundedCornerShape(22.dp))
                }
                Balancin(estado, "CH_UP", "CH_DOWN", "CH", Icons.Rounded.KeyboardArrowUp, Icons.Rounded.KeyboardArrowDown)
            }
            FilaApps(estado)
            Numeros(estado)
            // Multimedia
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val chico = 50.dp
                BotonIr(estado, "REWIND", icono = Icons.Rounded.FastRewind, tam = chico)
                BotonIr(estado, if ("PLAY" in estado.botones() || "PLAY_PAUSE" !in estado.botones()) "PLAY" else "PLAY_PAUSE", icono = Icons.Rounded.PlayArrow, tam = chico)
                BotonIr(estado, "PAUSE", icono = Icons.Rounded.Pause, tam = chico)
                BotonIr(estado, "STOP", icono = Icons.Rounded.Stop, tam = chico)
                BotonIr(estado, "FORWARD", icono = Icons.Rounded.FastForward, tam = chico)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val chico = 50.dp
                BotonIr(estado, "PREV", icono = Icons.Rounded.SkipPrevious, tam = chico)
                BotonIr(estado, "RECORD", icono = Icons.Rounded.FiberManualRecord, tam = chico, tinta = Colores.encendido)
                BotonIr(estado, "SUBTITLE", icono = Icons.Rounded.Subtitles, tam = chico)
                BotonIr(estado, "APPS", icono = Icons.Rounded.Apps, tam = chico)
                BotonIr(estado, "NEXT", icono = Icons.Rounded.SkipNext, tam = chico)
            }
            // Teclas de colores
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("RED" to Colores.rojo, "GREEN" to Colores.verde, "YELLOW" to Colores.amarillo, "BLUE" to Colores.azul).forEach { (t, c) ->
                    BotonIr(estado, t, texto = "", tam = 30.dp, ancho = 70.dp, forma = RoundedCornerShape(15.dp), fondo = c)
                }
            }
            MasBotones(estado)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Cruceta(estado: Estado) {
    val d = 236.dp
    Box(
        Modifier.size(d).clip(CircleShape).background(Colores.superficie).border(1.dp, Colores.borde, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val flecha = 70.dp
        BotonIr(estado, "UP", icono = Icons.Rounded.KeyboardArrowUp, tam = flecha, fondo = Color.Transparent, modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
        BotonIr(estado, "DOWN", icono = Icons.Rounded.KeyboardArrowDown, tam = flecha, fondo = Color.Transparent, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
        BotonIr(estado, "LEFT", icono = Icons.Rounded.KeyboardArrowLeft, tam = flecha, fondo = Color.Transparent, modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp))
        BotonIr(estado, "RIGHT", icono = Icons.Rounded.KeyboardArrowRight, tam = flecha, fondo = Color.Transparent, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 6.dp))
        BotonIr(estado, "OK", texto = "OK", tam = 86.dp, fondo = Colores.boton, tamTexto = 18.sp)
    }
}

@Composable
private fun FilaApps(estado: Estado) {
    val b = estado.botones()
    val apps = listOf(
        Triple("NETFLIX", "NETFLIX", Colores.netflix), Triple("YOUTUBE", "YouTube", Colores.youtube),
        Triple("PRIME", "prime", Colores.prime), Triple("DISNEY", "Disney+", Colores.disney),
    ).filter { it.first in b || estado.modoEdicion }
    if (apps.isEmpty()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        apps.forEach { (t, txt, c) ->
            BotonIr(estado, t, texto = txt, tam = 44.dp, ancho = 78.dp, forma = RoundedCornerShape(12.dp), fondo = c, tinta = Color.White, tamTexto = 13.sp)
        }
    }
}

@Composable
private fun Numeros(estado: Estado) {
    var abierto by remember { mutableStateOf(estado.almacen.mostrarNumeros) }
    TextButton(onClick = { abierto = !abierto; estado.almacen.mostrarNumeros = abierto }) {
        Icon(Icons.Rounded.Dialpad, null)
        Spacer(Modifier.width(8.dp))
        Text(if (abierto) "Ocultar teclado numérico" else "Teclado numérico")
    }
    if (!abierto) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("DASH", "0", "PREV_CH")).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                fila.forEach { n ->
                    val tecla = if (n.length == 1) "NUM_$n" else n
                    when (n) {
                        "PREV_CH" -> BotonIr(estado, tecla, icono = Icons.Rounded.History, tam = 60.dp, ancho = 84.dp, forma = RoundedCornerShape(30.dp))
                        "DASH" -> BotonIr(estado, tecla, texto = "–", tam = 60.dp, ancho = 84.dp, forma = RoundedCornerShape(30.dp), tamTexto = 22.sp)
                        else -> BotonIr(estado, tecla, texto = n, tam = 60.dp, ancho = 84.dp, forma = RoundedCornerShape(30.dp), tamTexto = 22.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MasBotones(estado: Estado) {
    val extra = estado.botones().keys.filter { it !in EN_PANTALLA }
    val sinUsar = if (estado.modoEdicion) Tecla.entries.map { it.name }.filter { it !in EN_PANTALLA && it !in extra } else emptyList()
    if (extra.isEmpty() && sinUsar.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Más botones", color = Colores.tenue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (extra + sinUsar).forEach { t ->
                BotonIr(estado, t, texto = Tecla.etiqueta(t), tam = 40.dp, ancho = 108.dp, forma = RoundedCornerShape(20.dp), tamTexto = 12.sp)
            }
        }
    }
}

@Composable
fun AvisoSinEmisor() {
    Text(
        "Este teléfono no tiene emisor infrarrojo (o el sistema no lo expone). La app funciona en modo " +
            "demostración: los botones no llegarán a la TV.",
        color = Colores.amarillo, fontSize = 13.sp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Colores.superficie).padding(12.dp),
    )
}
