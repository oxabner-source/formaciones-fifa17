package com.formaciones.fifa17

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

// ---------- Tabla ----------

typealias Row = Map<String, String>

class Table(val cols: List<String>, val rows: List<Row>)

fun parseTable(text: String): Table? {
    val lines = text.lines().filter { it.isNotBlank() }
    if (lines.size < 2) return null
    val delim = if (lines[0].contains('\t')) '\t' else ';'
    val head = lines[0].split(delim).map { it.trim() }
    val rows = lines.drop(1).mapNotNull { l ->
        val c = l.split(delim)
        if (c.size < head.size) null
        else head.indices.associate { i -> head[i] to c[i].trim().replace(',', '.') }
    }
    if (!head.contains("formationid") || rows.isEmpty()) return null
    return Table(head, rows)
}

fun outValue(v: String): String =
    if (Regex("-?\\d+\\.\\d+").matches(v)) v.replace('.', ',') else v

fun buildBytes(cols: List<String>, rows: List<Row>): ByteArray {
    val sb = StringBuilder()
    sb.append(cols.joinToString("\t")).append("\r\n")
    for (r in rows) {
        sb.append(cols.joinToString("\t") { outValue(r[it] ?: "") }).append("\r\n")
    }
    val bom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
    return bom + sb.toString().toByteArray(Charsets.UTF_16LE)
}

fun decodeBytes(b: ByteArray): String {
    if (b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte())
        return String(b, 2, b.size - 2, Charsets.UTF_16LE)
    if (b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte())
        return String(b, 2, b.size - 2, Charsets.UTF_16BE)
    return String(b, Charsets.UTF_8)
}

fun Row.f(k: String): Float = this[k]?.toFloatOrNull() ?: 0f
fun Row.l(k: String): Long = this[k]?.toLongOrNull() ?: 0L
fun Row.i(k: String): Int = this[k]?.toIntOrNull() ?: 0

fun fmt(v: Float): String =
    String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')

// ---------- Posiciones e instrucciones ----------

val posIds = linkedMapOf(
    "GK" to 0, "SW" to 1, "RWB" to 2, "RB" to 3, "RCB" to 4, "CB" to 5,
    "LCB" to 6, "LB" to 7, "LWB" to 8, "RDM" to 9, "CDM" to 10, "LDM" to 11,
    "RM" to 12, "RCM" to 13, "CM" to 14, "LCM" to 15, "LM" to 16, "RAM" to 17,
    "CAM" to 18, "LAM" to 19, "RF" to 20, "CF" to 21, "LF" to 22, "RW" to 23,
    "RS" to 24, "ST" to 25, "LS" to 26, "LW" to 27
)
val posList = posIds.keys.toList()
val posNames = posIds.entries.associate { it.value to it.key }

fun posLabel(p: String): String = "$p (${posIds[p]})"

data class Ins(val code: Long, val name: String)

val insCb = listOf(Ins(1, "Join The Attack"), Ins(16, "Neither"), Ins(2, "Play As Striker"))
val insFb = listOf(Ins(4, "Always Overlap"), Ins(8, "Mixed Attack"), Ins(16, "Stay Back"))
val insCdm = listOf(
    Ins(32, "Cut Passing Lanes"), Ins(64, "Varied Defense"), Ins(128, "Man Marking"),
    Ins(16, "Stay Back"), Ins(256, "Varied Attack"), Ins(512, "Get Forward")
)
val insCm = listOf(
    Ins(16, "Stay Back"), Ins(256, "Varied Attack"), Ins(512, "Get Forward"),
    Ins(1024, "Get Into The Box"), Ins(2048, "Mixed Attack"), Ins(4096, "Stay On Edge"),
    Ins(8192, "Free Roam"), Ins(134217728, "Stick To Tactic")
)
val insCam = listOf(
    Ins(16384, "Come Back On Defence"), Ins(32768, "Mixed Defense"), Ins(65536, "Stay Forward"),
    Ins(1024, "Get Into The Box"), Ins(2048, "Mixed Attack"), Ins(4096, "Stay On Edge"),
    Ins(8192, "Free Roam"), Ins(134217728, "Stick To Tactic")
)
val insWide = listOf(
    Ins(16384, "Come Back On Defence"), Ins(32768, "Mixed Defense"), Ins(65536, "Stay Forward"),
    Ins(131072, "Cut Inside"), Ins(262144, "Varied Width"), Ins(524288, "Stay Wide"),
    Ins(4194304, "Come Short"), Ins(2097152, "Mixed Support"), Ins(1048576, "Get In Behind"),
    Ins(1024, "Get Into The Box"), Ins(2048, "Mixed Attack"), Ins(4096, "Stay On Edge")
)
val insSt = listOf(
    Ins(32, "Cut Passing Lanes"), Ins(32768, "Mixed Defense"), Ins(8388608, "Press Back Line"),
    Ins(16777216, "Drift Wide"), Ins(262144, "Varied Width"), Ins(33554432, "Stay Central"),
    Ins(1048576, "Get In Behind"), Ins(2048, "Mixed Attack"),
    Ins(67108864, "Target Man"), Ins(2097152, "False Nine")
)

fun insFor(pos: String): List<Ins> = when (pos) {
    "SW", "CB", "RCB", "LCB" -> insCb
    "LB", "RB", "LWB", "RWB" -> insFb
    "CDM", "RDM", "LDM" -> insCdm
    "CM", "RCM", "LCM" -> insCm
    "CAM", "RAM", "LAM" -> insCam
    "LM", "RM", "LW", "RW" -> insWide
    "ST", "CF", "RF", "LF", "RS", "LS" -> insSt
    else -> emptyList()
}

// ---------- Táctica ----------

data class Tactic(
    val velocidad: Int = 39,
    val pasesPlan: Int = 39,
    val posPlan: Int = 0,
    val pasesCrear: Int = 34,
    val centros: Int = 74,
    val tiros: Int = 34,
    val posCrear: Int = 1,
    val presion: Int = 58,
    val agresividad: Int = 50,
    val anchura: Int = 64,
    val linea: Int = 0
)

val posOpciones = listOf("Organizado", "Forma libre")
val lineaOpciones = listOf("Cubrir", "Fuera de juego")

// ---------- App ----------

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { App() } }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val base = remember { parseTable(BASE_TABLE)!! }
    var tab by remember { mutableIntStateOf(0) }
    var cols by remember { mutableStateOf(base.cols) }
    var rows by remember { mutableStateOf(base.rows) }
    var edited by remember { mutableStateOf(setOf<Int>()) }
    var tactic by remember { mutableStateOf(Tactic()) }
    var msg by remember { mutableStateOf("") }
    var onlyEdited by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                val t = parseTable(decodeBytes(bytes))
                if (t == null) {
                    msg = "No pude leer el archivo."
                } else {
                    cols = t.cols
                    rows = t.rows
                    edited = emptySet()
                    msg = "Importadas ${t.rows.size} filas."
                }
            } catch (e: Exception) {
                msg = "Error al importar: ${e.message}"
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val list = if (onlyEdited) rows.filterIndexed { i, _ -> i in edited } else rows
                ctx.contentResolver.openOutputStream(uri)!!.use { it.write(buildBytes(cols, list)) }
                msg = "Exportadas ${list.size} filas."
            } catch (e: Exception) {
                msg = "Error al exportar: ${e.message}"
            }
        }
    }

    val onSet: (Int, String, String) -> Unit = { i, k, v ->
        rows = rows.toMutableList().also { list -> list[i] = list[i] + (k to v) }
        edited = edited + i
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Formación") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Táctica") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Archivo") })
        }
        when (tab) {
            0 -> FormacionTab(rows, edited, onSet)
            1 -> TacticaTab(tactic) { tactic = it }
            else -> ArchivoTab(
                total = rows.size,
                editedCount = edited.size,
                msg = msg,
                onImport = { importLauncher.launch(arrayOf("*/*")) },
                onExportAll = {
                    onlyEdited = false
                    exportLauncher.launch("formations.txt")
                },
                onExportEdited = {
                    if (edited.isEmpty()) {
                        msg = "Todavía no has editado ninguna formación."
                    } else {
                        onlyEdited = true
                        exportLauncher.launch("formations_editadas.txt")
                    }
                }
            )
        }
    }
}

@Composable
fun FormacionTab(rows: List<Row>, edited: Set<Int>, onSet: (Int, String, String) -> Unit) {
    val gen = rows.indices.filter { rows[it]["teamid"] == "-1" }
    var selIdx by remember { mutableIntStateOf(gen.firstOrNull() ?: 0) }
    var slot by remember { mutableIntStateOf(0) }
    val idx = if (selIdx in gen) selIdx else (gen.firstOrNull() ?: 0)
    val row = rows[idx]

    fun label(i: Int): String {
        val r = rows[i]
        val mark = if (i in edited) " ✎" else ""
        return "${r["formationid"]} · ${r["formationname"]} · ofensiva ${r["offensiverating"]}$mark"
    }

    val posId = row.i("position$slot")
    val posName = posNames[posId] ?: "?"
    val key1 = "playerinstruction${slot}_1"
    val key2 = "playerinstruction${slot}_2"

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Selector(
            label = "Formación",
            current = label(idx),
            options = gen.map { label(it) }
        ) { i ->
            selIdx = gen[i]
            slot = 0
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(0.8f).background(Color(0xFF2E7D32))) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(18.dp)) {
                for (i in 0..10) {
                    val x = row.f("offset${i}x")
                    val y = row.f("offset${i}y")
                    Box(
                        Modifier
                            .offset(maxWidth * x - 16.dp, maxHeight * (1f - y) - 16.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (i == slot) Color.Yellow else Color.White)
                            .clickable { slot = i },
                        contentAlignment = Alignment.Center
                    ) { Text("$i", fontSize = 12.sp, color = Color.Black) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Slot $slot · $posName ($posId)", fontSize = 16.sp)

        Text("offset${slot}x: " + fmt(row.f("offset${slot}x")))
        Slider(
            value = row.f("offset${slot}x").coerceIn(0f, 0.999999f),
            onValueChange = { onSet(idx, "offset${slot}x", fmt(it)) },
            valueRange = 0f..0.999999f
        )
        Text("offset${slot}y: " + fmt(row.f("offset${slot}y")))
        Slider(
            value = row.f("offset${slot}y").coerceIn(0f, 0.999999f),
            onValueChange = { onSet(idx, "offset${slot}y", fmt(it)) },
            valueRange = 0f..0.999999f
        )

        Selector(
            label = "position$slot",
            current = posLabel(posName),
            options = posList.map { posLabel(it) }
        ) { i -> onSet(idx, "position$slot", posIds[posList[i]].toString()) }

        val opts = insFor(posName)
        InsBlock(key1, row.l(key1), opts) { onSet(idx, key1, it.toString()) }

        Spacer(Modifier.height(8.dp))
        Text("$key2 (número)", fontSize = 12.sp, color = Color.Gray)
        OutlinedTextField(
            value = row[key2] ?: "0",
            onValueChange = { v ->
                val n = v.toLongOrNull()
                if (v.isEmpty()) onSet(idx, key2, "0")
                else if (n != null) onSet(idx, key2, n.toString())
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun InsBlock(label: String, value: Long, opts: List<Ins>, onChange: (Long) -> Unit) {
    val known = opts.fold(0L) { a, o -> a or o.code }
    val other = value and known.inv()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("$label = $value", fontSize = 12.sp, color = Color.Gray)
        if (opts.isEmpty()) {
            Text("Esta posición no tiene instrucciones con nombre.", fontSize = 13.sp, color = Color.Gray)
        }
        opts.forEach { o ->
            Row(
                Modifier.fillMaxWidth().clickable { onChange(value xor o.code) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = (value and o.code) != 0L,
                    onCheckedChange = { onChange(value xor o.code) }
                )
                Text("${o.name} (${o.code})", fontSize = 14.sp)
            }
        }
        if (other != 0L) {
            Text("Bits sin nombre: $other (se conservan)", fontSize = 12.sp, color = Color.Gray)
        }
    }
}

@Composable
fun ArchivoTab(
    total: Int,
    editedCount: Int,
    msg: String,
    onImport: () -> Unit,
    onExportAll: () -> Unit,
    onExportEdited: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Text("Tabla cargada", fontSize = 18.sp)
        Spacer(Modifier.height(4.dp))
        Text("Filas: $total · Formaciones editadas: $editedCount", fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            "Importa tu formations.txt exportado de RDBM para trabajar con la tabla completa. " +
                "Al exportar, el archivo sale con el mismo formato (UTF-16, tabuladores, decimales con coma).",
            fontSize = 13.sp, color = Color.Gray
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("Importar tabla") }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) { Text("Exportar tabla completa") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onExportEdited, modifier = Modifier.fillMaxWidth()) {
            Text("Exportar solo las editadas")
        }
        Spacer(Modifier.height(16.dp))
        if (msg.isNotEmpty()) Text(msg, fontSize = 14.sp)
    }
}

@Composable
fun TacticaTab(t: Tactic, onChange: (Tactic) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Text("Plan de juego", fontSize = 16.sp)
        Param("Velocidad", t.velocidad) { onChange(t.copy(velocidad = it)) }
        Param("Pases", t.pasesPlan) { onChange(t.copy(pasesPlan = it)) }
        Selector("Posicionamiento", posOpciones[t.posPlan], posOpciones) { onChange(t.copy(posPlan = it)) }

        Spacer(Modifier.height(16.dp))
        Text("Crear oportunidad", fontSize = 16.sp)
        Param("Pases", t.pasesCrear) { onChange(t.copy(pasesCrear = it)) }
        Param("Centros", t.centros) { onChange(t.copy(centros = it)) }
        Param("Tiros", t.tiros) { onChange(t.copy(tiros = it)) }
        Selector("Posicionamiento", posOpciones[t.posCrear], posOpciones) { onChange(t.copy(posCrear = it)) }

        Spacer(Modifier.height(16.dp))
        Text("Defensa", fontSize = 16.sp)
        Param("Presión", t.presion) { onChange(t.copy(presion = it)) }
        Param("Agresividad", t.agresividad) { onChange(t.copy(agresividad = it)) }
        Param("Anchura del equipo", t.anchura) { onChange(t.copy(anchura = it)) }
        Selector("Línea defensiva", lineaOpciones[t.linea], lineaOpciones) { onChange(t.copy(linea = it)) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun Param(name: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.width(120.dp), fontSize = 14.sp)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.weight(1f)
        )
        Text("$value", Modifier.width(32.dp), fontSize = 14.sp)
    }
}

@Composable
fun Selector(label: String, current: String, options: List<String>, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, fontSize = 12.sp, color = Color.Gray)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text(current, maxLines = 1)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEachIndexed { i, o ->
                    DropdownMenuItem(text = { Text(o) }, onClick = { onPick(i); open = false })
                }
            }
        }
    }
}
