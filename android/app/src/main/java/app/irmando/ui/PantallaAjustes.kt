package app.irmando.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.irmando.datos.FormatoIr
import app.irmando.datos.Senal
import app.irmando.datos.Tecla
import app.irmando.ir.Codificador

/** Asignar o cambiar el código de una tecla del televisor actual. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaEditarBoton(estado: Estado, tecla: String) {
    val actual = estado.botones()[tecla]
    val propio = estado.actual?.propios?.containsKey(tecla) == true
    var modo by remember { mutableIntStateOf(if (actual is Senal.Cruda) 2 else 0) }
    var protocolo by remember { mutableStateOf((actual as? Senal.Protocolo)?.protocolo ?: "NEC") }
    var dir by remember { mutableStateOf((actual as? Senal.Protocolo)?.direccion?.toString(16)?.uppercase() ?: "") }
    var cmd by remember { mutableStateOf((actual as? Senal.Protocolo)?.comando?.toString(16)?.uppercase() ?: "") }
    var pronto by remember { mutableStateOf("") }
    var frec by remember { mutableStateOf(((actual as? Senal.Cruda)?.frecuencia ?: 38000).toString()) }
    var tiempos by remember { mutableStateOf((actual as? Senal.Cruda)?.tiempos?.joinToString(" ") ?: "") }
    var abierto by remember { mutableStateOf(false) }
    var copiarDe by remember { mutableStateOf(false) }

    fun construir(): Senal? = when (modo) {
        0 -> runCatching { Senal.Protocolo(protocolo, dir.trim().removePrefix("0x").toLong(16), cmd.trim().removePrefix("0x").toLong(16)) }.getOrNull()
        1 -> FormatoIr.pronto(pronto)
        else -> frec.trim().toIntOrNull()?.let { FormatoIr.crudos(it, tiempos) }
    }

    Cabecera("Botón: ${Tecla.etiqueta(tecla)}", estado) { mod ->
        Column(mod.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(actual?.descripcion()?.let { "Ahora: $it" + if (propio) " (personalizado)" else "" } ?: "Este televisor no tiene código para este botón.",
                color = Colores.tenue)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Protocolo", "Pronto", "Tiempos").forEachIndexed { i, t ->
                    SegmentedButton(selected = modo == i, onClick = { modo = i }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(t) }
                }
            }
            when (modo) {
                0 -> {
                    ExposedDropdownMenuBox(abierto, { abierto = it }) {
                        OutlinedTextField(
                            protocolo, {}, readOnly = true, label = { Text("Protocolo") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(abierto) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                        )
                        ExposedDropdownMenu(abierto, { abierto = false }) {
                            Codificador.PROTOCOLOS.forEach { p -> DropdownMenuItem(text = { Text(p) }, onClick = { protocolo = p; abierto = false }) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(dir, { dir = it }, Modifier.weight(1f), label = { Text("Dirección (hex)") }, singleLine = true)
                        OutlinedTextField(cmd, { cmd = it }, Modifier.weight(1f), label = { Text("Comando (hex)") }, singleLine = true)
                    }
                    Text("Mismo formato que Flipper Zero: NEC usa dirección y comando de 8 bits; NECext de 16 bits tal cual se envían.",
                        color = Colores.tenue, fontSize = 12.sp)
                }
                1 -> {
                    OutlinedTextField(pronto, { pronto = it }, Modifier.fillMaxWidth(), label = { Text("Código Pronto Hex") },
                        placeholder = { Text("0000 006D 0022 0002 0157 00AC …") }, minLines = 4)
                    Text("Se encuentran en Remote Central, IRDB y en manuales de integradores.", color = Colores.tenue, fontSize = 12.sp)
                }
                else -> {
                    OutlinedTextField(frec, { frec = it }, Modifier.fillMaxWidth(), label = { Text("Frecuencia portadora (Hz)") }, singleLine = true)
                    OutlinedTextField(tiempos, { tiempos = it }, Modifier.fillMaxWidth(), label = { Text("Tiempos en µs (pulso, pausa, pulso…)") },
                        minLines = 4, textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    val s = construir()
                    if (s == null) estado.aviso = "El código no es válido." else estado.emisor.enviar(s)
                }, Modifier.weight(1f)) { Text("Probar") }
                Button(onClick = {
                    val s = construir()
                    if (s == null) estado.aviso = "El código no es válido." else { estado.asignar(tecla, s); estado.atras() }
                }, Modifier.weight(1f)) { Text("Guardar") }
            }
            Sugeridos(estado, tecla, actual)
            OutlinedButton(onClick = { copiarDe = true }, Modifier.fillMaxWidth()) { Text("Copiar de otro mando de la base…") }
            if (propio) {
                TextButton(onClick = { estado.asignar(tecla, null); estado.atras() }) { Text("Quitar personalización (volver al código de la base)") }
            }
        }
    }
    if (copiarDe) CopiarDeMando(estado, tecla) { copiarDe = false }
}

/**
 * Códigos que usan para esta tecla otros mandos de la base con el mismo protocolo y dirección que el
 * televisor (los fabricantes reutilizan la misma placa con mandos casi iguales), ordenados por cuántos
 * mandos los comparten. Sirve cuando el archivo del mando elegido trae mal una tecla suelta.
 */
@Composable
private fun Sugeridos(estado: Estado, tecla: String, actual: Senal?) {
    val b = estado.botones()
    val referencia = listOf("POWER", "VOL_UP", "UP", "MENU", "MUTE").firstNotNullOfOrNull { b[it] as? Senal.Protocolo } ?: return
    val lista = remember(estado.base, tecla, referencia, actual) {
        estado.base?.mandos.orEmpty()
            .mapNotNull { it.botones[tecla] as? Senal.Protocolo }
            .filter { it.protocolo == referencia.protocolo && it.direccion == referencia.direccion && it != actual }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(8)
    }
    if (lista.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Colores.superficie).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Códigos sugeridos (misma dirección que tu TV)", color = Colores.acento, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        lista.forEach { (s, n) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${s.protocolo} · cmd 0x${s.comando.toString(16).uppercase()} · $n ${if (n == 1) "mando" else "mandos"}",
                    Modifier.weight(1f), fontSize = 13.sp)
                TextButton(onClick = { estado.emisor.enviar(s) }) { Text("Probar") }
                TextButton(onClick = { estado.asignar(tecla, s); estado.aviso = "Guardado."; estado.atras() }) { Text("Usar") }
            }
        }
    }
}

/** Lista los mandos de la base que tienen esta tecla, para probar y copiar su código. */
@Composable
private fun CopiarDeMando(estado: Estado, tecla: String, cerrar: () -> Unit) {
    var filtro by remember { mutableStateOf(estado.mandoDe(estado.actual)?.marca ?: "") }
    val lista = estado.base?.mandos.orEmpty()
        .filter { tecla in it.botones && (filtro.isBlank() || it.nombre.contains(filtro.trim(), true)) }.take(60)
    AlertDialog(
        onDismissRequest = cerrar,
        confirmButton = { TextButton(onClick = cerrar) { Text("Cerrar") } },
        title = { Text("Copiar «${Tecla.etiqueta(tecla)}»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(filtro, { filtro = it }, label = { Text("Filtrar por marca/modelo") }, singleLine = true)
                androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(max = 360.dp)) {
                    items(lista.size) { i ->
                        val m = lista[i]
                        val s = m.botones.getValue(tecla)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(m.nombre, Modifier.weight(1f), fontSize = 13.sp)
                            TextButton(onClick = { estado.emisor.enviar(s) }) { Text("Probar") }
                            TextButton(onClick = { estado.asignar(tecla, s); cerrar(); estado.atras() }) { Text("Usar") }
                        }
                    }
                }
            }
        },
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PantallaAjustes(estado: Estado) {
    val ctx = LocalContext.current
    var vibrar by remember { mutableStateOf(estado.almacen.vibrar) }
    var teclas by remember { mutableStateOf(estado.almacen.teclasVolumen) }
    var renombrar by remember { mutableStateOf(false) }
    var borrar by remember { mutableStateOf(false) }
    val importar = rememberImportador(estado)
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val tv = estado.actual ?: return@rememberLauncherForActivityResult
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(FormatoIr.exportar(estado.botones(tv), "Exportado por Mando IR: ${tv.nombre}").toByteArray()) }
        }.onSuccess { estado.aviso = "Mando exportado." }.onFailure { estado.aviso = "No se pudo exportar." }
    }
    val tv = estado.actual

    Cabecera("Ajustes", estado) { mod ->
        Column(mod.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Seccion("Televisor actual") {
                if (tv == null) Text("Ninguno configurado.", color = Colores.tenue)
                else {
                    Text(tv.nombre, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    val m = estado.mandoDe(tv)
                    Text((m?.let { "Mando de la base: ${it.nombre} (${it.fuente})" } ?: "Mando importado/personalizado") +
                        " · ${estado.botones(tv).size} botones" + if (tv.propios.isNotEmpty()) " · ${tv.propios.size} " + if (tv.propios.size == 1) "personalizado" else "personalizados" else "",
                        color = Colores.tenue, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { renombrar = true }) { Text("Renombrar") }
                        OutlinedButton(onClick = { exportar.launch("${tv.nombre}.ir") }) { Text("Exportar .ir") }
                        OutlinedButton(onClick = { borrar = true }) { Text("Borrar") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { estado.ir(Pantalla.Marcas) }) { Text("Añadir televisor") }
                    OutlinedButton(onClick = importar) { Text("Importar .ir") }
                }
            }
            Seccion("Uso") {
                Fila("Vibrar al pulsar", vibrar) { vibrar = it; estado.almacen.vibrar = it }
                Fila("Botones de volumen del teléfono controlan la TV", teclas) { teclas = it; estado.almacen.teclasVolumen = it }
                Text("También hay un mosaico «Encender TV» en los ajustes rápidos (desliza la barra de notificaciones y edítalos).",
                    color = Colores.tenue, fontSize = 13.sp)
            }
            Seccion("Emisor infrarrojo") {
                Text(if (estado.emisor.tieneEmisor) "Disponible" else "No disponible en este teléfono (modo demostración)",
                    color = if (estado.emisor.tieneEmisor) Colores.acento else Colores.amarillo)
                if (estado.emisor.rangos.isNotEmpty()) {
                    Text("Frecuencias: " + estado.emisor.rangos.joinToString { "${it.first / 1000}–${it.last / 1000} kHz" }, color = Colores.tenue, fontSize = 13.sp)
                }
                Text("Base de códigos: ${estado.base?.mandos?.size ?: "…"} mandos de ${estado.base?.marcas?.size ?: "…"} marcas.",
                    color = Colores.tenue, fontSize = 13.sp)
            }
            Seccion("Acerca de") {
                Text(
                    "Mando IR usa el emisor infrarrojo del teléfono, así que funciona con cualquier TV que tenga " +
                        "receptor de infrarrojos, sin wifi ni emparejar nada.\n\nCódigos: Flipper-IRDB (CC0-1.0, " +
                        "github.com/Lucaslhm/Flipper-IRDB) y probonopd/irdb (github.com/probonopd/irdb). " +
                        "Protocolos: NEC, NECext, NEC42/Aiwa, Samsung, RC5, RC6, Sony SIRC, Panasonic/Kaseikyo, " +
                        "JVC, Sharp, RCA, Pioneer, Pronto y señales en bruto.",
                    color = Colores.tenue, fontSize = 13.sp,
                )
            }
        }
    }
    if (renombrar && tv != null) {
        var nombre by remember { mutableStateOf(tv.nombre) }
        AlertDialog(
            onDismissRequest = { renombrar = false },
            title = { Text("Renombrar") },
            text = { OutlinedTextField(nombre, { nombre = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { estado.guardar(tv.copy(nombre = nombre.ifBlank { tv.nombre })); renombrar = false }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { renombrar = false }) { Text("Cancelar") } },
        )
    }
    if (borrar && tv != null) {
        AlertDialog(
            onDismissRequest = { borrar = false },
            title = { Text("¿Borrar «${tv.nombre}»?") },
            text = { Text("Se pierden también los botones personalizados de este televisor.") },
            confirmButton = { TextButton(onClick = { estado.borrar(tv); borrar = false }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { borrar = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Colores.superficie).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(titulo, color = Colores.acento, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        contenido()
    }
}

@Composable
private fun Fila(texto: String, valor: Boolean, cambiar: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(texto, Modifier.weight(1f))
        Switch(valor, cambiar)
    }
}
