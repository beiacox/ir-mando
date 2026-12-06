package app.irmando.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.irmando.datos.FormatoIr
import app.irmando.datos.GrupoEncendido
import app.irmando.datos.Mando
import app.irmando.datos.Televisor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Cabecera(titulo: String, estado: Estado, contenido: @Composable (Modifier) -> Unit) {
    Scaffold(
        containerColor = Colores.fondo,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Colores.fondo),
                title = { Text(titulo, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { estado.atras() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Atrás") } },
            )
        },
    ) { pad -> contenido(Modifier.padding(pad)) }
}

/** Importa un archivo .ir de Flipper Zero como televisor nuevo. */
@Composable
fun rememberImportador(estado: Estado): () -> Unit {
    val ctx = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val texto = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
        val botones = texto?.let { FormatoIr.importar(it) }.orEmpty()
        if (botones.isEmpty()) {
            estado.aviso = "No se encontró ningún botón válido en ese archivo."
        } else {
            val nombre = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "TV importada"
            estado.guardar(Televisor(estado.almacen.nuevoId(), nombre, null, botones))
            estado.aviso = "Importados ${botones.size} botones."
            estado.aInicio()
        }
    }
    return { lanzador.launch(arrayOf("*/*")) }
}

@Composable
fun Bienvenida(estado: Estado, modifier: Modifier) {
    val importar = rememberImportador(estado)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Rounded.Tv, null, tint = Colores.acento, modifier = Modifier.size(56.dp))
        Text("Configura tu televisor", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "Apunta la parte de arriba del teléfono hacia la TV. Elige la marca y la app probará sus códigos " +
                "hasta dar con el que funciona; si no sabes cuál es, usa la búsqueda automática.",
            color = Colores.tenue,
        )
        if (!estado.emisor.tieneEmisor) AvisoSinEmisor()
        Opcion(Icons.Rounded.Tv, "Mi TV es AIWA", "Prueba los mandos AIWA y los de los fabricantes de sus Google TV / Android TV") {
            estado.ir(Pantalla.Asistente("AIWA"))
        }
        Opcion(Icons.Rounded.Search, "Elegir otra marca", "${estado.base?.marcas?.size ?: "…"} marcas en la base de códigos") {
            estado.ir(Pantalla.Marcas)
        }
        Opcion(Icons.Rounded.AutoMode, "Búsqueda automática", "Prueba todos los códigos de encendido hasta que la TV responda") {
            estado.ir(Pantalla.Busqueda)
        }
        Opcion(Icons.Rounded.FileOpen, "Importar archivo .ir", "Mandos de Flipper Zero / Flipper-IRDB") { importar() }
    }
}

@Composable
private fun Opcion(icono: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, detalle: String, alPulsar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Colores.superficie).clickable(onClick = alPulsar).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icono, null, tint = Colores.acento, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(titulo, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(detalle, color = Colores.tenue, fontSize = 13.sp)
        }
    }
}

@Composable
fun PantallaMarcas(estado: Estado) {
    var filtro by remember { mutableStateOf("") }
    val importar = rememberImportador(estado)
    Cabecera("Elige la marca", estado) { mod ->
        Column(mod.fillMaxSize().padding(horizontal = 16.dp)) {
            OutlinedTextField(
                filtro, { filtro = it }, Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar marca…") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
            )
            Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { estado.ir(Pantalla.Busqueda) }) { Text("Búsqueda automática") }
                OutlinedButton(onClick = importar) { Text("Importar .ir") }
            }
            val base = estado.base
            if (base == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                return@Column
            }
            val lista = base.marcas.filter { it.contains(filtro.trim(), ignoreCase = true) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(lista, key = { it }) { m ->
                    val n = base.deMarca(m).size
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { estado.ir(Pantalla.Asistente(m)) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(m, Modifier.weight(1f), fontSize = 17.sp, fontWeight = if (m == "AIWA") FontWeight.Bold else FontWeight.Normal,
                            color = if (m == "AIWA") Colores.acento else Colores.texto)
                        Text("$n ${if (n == 1) "mando" else "mandos"}", color = Colores.tenue, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * Prueba guiada: manda el encendido de cada grupo y pregunta si la TV respondió. Al acertar, deja elegir
 * entre los mandos que comparten ese encendido probando volumen y silencio.
 */
@Composable
fun PantallaAsistente(estado: Estado, marca: String, gruposDados: List<GrupoEncendido>? = null, titulo: String? = null) {
    val base = estado.base
    val grupos = remember(base, marca, gruposDados) { gruposDados ?: base?.gruposParaMarca(marca).orEmpty() }
    var i by remember { mutableIntStateOf(0) }
    var enviado by remember { mutableStateOf(false) }
    var acierto by remember { mutableStateOf<GrupoEncendido?>(null) }
    val nPropios = remember(base, marca) {
        base?.let { b ->
            (app.irmando.datos.BaseCodigos.VERIFICADOS[marca].orEmpty().mapNotNull { b.mando(it) } + b.deMarca(marca))
                .mapNotNull { it.encendido?.huella() }.distinct().size
        } ?: 0
    }

    Cabecera(titulo ?: "Probar códigos · $marca", estado) { mod ->
        val g = acierto
        if (g != null) {
            ElegirMando(estado, g.mandos, marca) { acierto = null }
            return@Cabecera
        }
        Column(mod.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (grupos.isEmpty()) {
                Text(if (base == null) "Cargando la base de códigos…" else "No hay códigos de encendido para esta marca.")
                return@Column
            }
            val grupo = grupos[i.coerceIn(grupos.indices)]
            LinearProgressIndicator({ (i + 1f) / grupos.size }, Modifier.fillMaxWidth())
            Text("Código ${i + 1} de ${grupos.size}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (gruposDados == null && BaseCodigos_esBlanca(marca) && i >= nPropios) {
                Text("Ya probamos los mandos $marca. Ahora van los códigos de los fabricantes que hacen sus Google TV / Android TV.",
                    color = Colores.amarillo, fontSize = 13.sp)
            }
            Text("De: ${grupo.marcas} · ${grupo.mandos.size} ${if (grupo.mandos.size == 1) "mando" else "mandos"}", color = Colores.tenue)
            Text(
                "1. Apunta el teléfono a la TV.\n2. Pulsa el botón rojo.\n3. Si la TV se apaga (o se enciende), ¡ese es!",
                color = Colores.texto,
            )
            Button(
                onClick = { estado.emisor.enviar(grupo.senal); enviado = true },
                modifier = Modifier.fillMaxWidth().height(72.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Colores.encendido, contentColor = Color.White),
            ) {
                Icon(Icons.Rounded.PowerSettingsNew, null, Modifier.size(30.dp)); Spacer(Modifier.width(10.dp))
                Text(if (enviado) "Enviar otra vez" else "Enviar encendido", fontSize = 18.sp)
            }
            if (enviado) {
                Text("¿La TV respondió?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { acierto = grupo }, Modifier.weight(1f).height(56.dp)) { Text("Sí, funcionó", fontSize = 16.sp) }
                    OutlinedButton(
                        onClick = { if (i < grupos.lastIndex) { i++; enviado = false } else estado.aviso = "Se acabaron los códigos. Prueba la búsqueda automática." },
                        modifier = Modifier.weight(1f).height(56.dp),
                    ) { Text("No, siguiente", fontSize = 16.sp) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (i > 0) OutlinedButton(onClick = { i--; enviado = false }) { Text("Anterior") }
                if (!enviado && i < grupos.lastIndex) OutlinedButton(onClick = { i++ }) { Text("Saltar") }
            }
            Spacer(Modifier.weight(1f))
            Text("Consejo: si la TV no reacciona a ninguno, acércate a 1–3 m y apunta directo al sensor (abajo en el marco).",
                color = Colores.tenue, fontSize = 12.sp)
        }
    }
}

private fun BaseCodigos_esBlanca(marca: String) = marca in app.irmando.datos.BaseCodigos.MARCAS_BLANCAS

/** Varios mandos comparten encendido: se prueban volumen/silencio para escoger el que controla todo. */
@Composable
private fun ElegirMando(estado: Estado, mandos: List<Mando>, marca: String, volver: () -> Unit) {
    var elegido by remember { mutableStateOf(if (mandos.size == 1) mandos.first() else null) }
    val m = elegido
    if (m != null) {
        var nombre by remember { mutableStateOf(if (marca.isNotBlank() && marca != "?") "TV $marca" else "TV ${m.marca}") }
        Column(Modifier.fillMaxSize().padding(24.dp).padding(top = 64.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("¡Encontrado!", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Colores.acento)
            Text("Mando: ${m.nombre} · ${m.botones.size} botones", color = Colores.tenue)
            OutlinedTextField(nombre, { nombre = it }, Modifier.fillMaxWidth(), label = { Text("Nombre del televisor") }, singleLine = true)
            Button(onClick = { estado.crearDesde(m, nombre.ifBlank { "Mi TV" }); estado.aInicio() }, Modifier.fillMaxWidth().height(56.dp)) {
                Text("Guardar y usar", fontSize = 17.sp)
            }
            if (mandos.size > 1) OutlinedButton(onClick = { elegido = null }) { Text("Elegir otro mando") }
            Text("Si algún botón no va, toca el lápiz en el mando para asignarle otro código.", color = Colores.tenue, fontSize = 13.sp)
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(16.dp).padding(top = 64.dp)) {
        Text("Este encendido lo comparten ${mandos.size} mandos", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Prueba volumen y silencio en cada uno y quédate con el que haga todo.", color = Colores.tenue)
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(mandos, key = { it.id }) { mm ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Colores.superficie).padding(14.dp)) {
                    Text(mm.nombre, fontWeight = FontWeight.SemiBold)
                    Text("${mm.botones.size} botones · ${mm.fuente}", color = Colores.tenue, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        listOf("VOL_UP" to "Vol +", "VOL_DOWN" to "Vol −", "MUTE" to "Silencio", "MENU" to "Menú").forEach { (t, txt) ->
                            val s = mm.botones[t]
                            OutlinedButton(onClick = { s?.let { estado.emisor.enviar(it) } }, enabled = s != null) { Text(txt, fontSize = 12.sp) }
                        }
                    }
                    Button(onClick = { elegido = mm }, Modifier.padding(top = 6.dp)) { Text("Este funciona") }
                }
            }
        }
        OutlinedButton(onClick = volver) { Text("Volver a probar encendidos") }
    }
}

/**
 * Búsqueda automática: manda todos los encendidos distintos de la base, uno tras otro. Cuando la TV
 * responde, se para y se confirman uno a uno los últimos códigos enviados (por el tiempo de reacción).
 */
@Composable
fun PantallaBusqueda(estado: Estado) {
    val grupos = remember(estado.base) { estado.base?.todosLosEncendidos.orEmpty() }
    var corriendo by remember { mutableStateOf(false) }
    var i by remember { mutableIntStateOf(0) }
    var intervalo by remember { mutableIntStateOf(estado.almacen.intervaloBusqueda) }
    var candidatos by remember { mutableStateOf<List<GrupoEncendido>?>(null) }
    val alcance = rememberCoroutineScope()

    LaunchedEffect(corriendo) {
        while (corriendo && i < grupos.size) {
            withContext(Dispatchers.IO) { estado.emisor.enviarYEsperar(grupos[i].senal) }
            delay(intervalo.toLong())
            if (corriendo) i++
        }
        if (i >= grupos.size) corriendo = false
    }

    val c = candidatos
    if (c != null) {
        PantallaAsistente(estado, "?", c, "Confirmar el código")
        return
    }
    Cabecera("Búsqueda automática", estado) { mod ->
        Column(mod.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Con la TV ENCENDIDA, apunta el teléfono hacia ella y pulsa Empezar. La app irá mandando códigos " +
                    "de encendido; en cuanto la TV se apague, pulsa «¡Se apagó!».",
                color = Colores.texto,
            )
            if (grupos.isEmpty()) { LinearProgressIndicator(Modifier.fillMaxWidth()); return@Column }
            LinearProgressIndicator({ i.toFloat() / grupos.size }, Modifier.fillMaxWidth())
            Text("Código ${minOf(i + 1, grupos.size)} de ${grupos.size}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(grupos.getOrNull(i)?.marcas.orEmpty(), color = Colores.tenue)
            if (corriendo || i > 0) {
                Button(
                    onClick = {
                        corriendo = false
                        // Por el tiempo de reacción, puede haber sido el actual o uno de los dos anteriores.
                        candidatos = (i downTo maxOf(0, i - 3)).mapNotNull { grupos.getOrNull(it) }
                    },
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Colores.acento),
                ) { Text("¡Se apagó!", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { corriendo = !corriendo }, Modifier.weight(1f).height(52.dp)) {
                    Text(if (corriendo) "Pausa" else if (i == 0) "Empezar" else "Seguir")
                }
                OutlinedButton(onClick = { corriendo = false; i = 0 }, Modifier.weight(1f).height(52.dp)) { Text("Reiniciar") }
            }
            Text("Tiempo entre códigos: ${"%.1f".format(intervalo / 1000f)} s", color = Colores.tenue)
            Slider(
                value = intervalo.toFloat(), valueRange = 600f..4000f,
                onValueChange = { intervalo = it.toInt() },
                onValueChangeFinished = { alcance.launch { estado.almacen.intervaloBusqueda = intervalo } },
            )
            Text("Más lento = más fácil de identificar. La búsqueda empieza por los códigos AIWA y de sus fabricantes.",
                color = Colores.tenue, fontSize = 12.sp)
        }
    }
}
