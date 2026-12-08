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
    var selIdx by remember { mutableIntStateOf(0) }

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

    val gen = rows.indices.filter { rows[it]["teamid"] == "-1" }
    val curIdx = if (selIdx in gen) selIdx else (gen.firstOrNull() ?: 0)

    val onDuplicate: (Int) -> Unit = { i ->
        val newId = (rows.maxOfOrNull { it.i("formationid") } ?: 0) + 1
        val copy = rows[i] + mapOf(
            "formationid" to newId.toString(),
            "relativeformationid" to newId.toString()
        )
        val newIdx = rows.size
        rows = rows + listOf(copy)
        edited = edited + newIdx
        selIdx = newIdx
        msg = "Formación duplicada con id $newId."
    }

    val onRestore: (Int) -> Unit = { i ->
        val b = base.rows.firstOrNull {
            it["formationid"] == rows[i]["formationid"] && it["teamid"] == "-1"
        }
        if (b != null) {
            rows = rows.toMutableList().also { l -> l[i] = b }
            edited = edited - i
        }
    }

    val onApply: (Style) -> Unit = { st ->
        rows = rows.toMutableList().also { l -> l[curIdx] = applyStyle(l[curIdx], st) }
        edited = edited + curIdx
        tactic = st.tactic
        msg = "Estilo ${st.name} aplicado."
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Formación") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Táctica") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Estilos") })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Archivo") })
        }
        when (tab) {
            0 -> FormacionTab(rows, edited, selIdx, { selIdx = it }, onSet, onDuplicate, onRestore)
            1 -> TacticaTab(tactic) { tactic = it }
            2 -> EstilosTab(
                current = "${rows[curIdx]["formationid"]} · ${rows[curIdx]["formationname"]}",
                onApply = onApply
            )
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
fun FormacionTab(
    rows: List<Row>,
    edited: Set<Int>,
    selIdx: Int,
    onSelIdx: (Int) -> Unit,
    onSet: (Int, String, String) -> Unit,
    onDuplicate: (Int) -> Unit,
    onRestore: (Int) -> Unit
) {
    val gen = rows.indices.filter { rows[it]["teamid"] == "-1" }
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
            onSelIdx(gen[i])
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
        InsSelector(key1, row.l(key1), opts) { onSet(idx, key1, it.toString()) }
        InsSelector(key2, row.l(key2), opts) { onSet(idx, key2, it.toString()) }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onDuplicate(idx) }, modifier = Modifier.weight(1f)) {
                Text("Duplicar como nueva", fontSize = 13.sp)
            }
            OutlinedButton(onClick = { onRestore(idx) }, modifier = Modifier.weight(1f)) {
                Text("Restaurar original", fontSize = 13.sp)
            }
        }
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
fun InsSelector(label: String, value: Long, opts: List<Ins>, onChange: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val known = opts.fold(0L) { a, o -> a or o.code }
    val other = value and known.inv()
    val names = opts.filter { (value and it.code) != 0L }.map { it.name }.toMutableList()
    if (other != 0L) names.add("otros $other")
    val text = if (value == 0L) "Ninguna (0)" else names.joinToString(" + ") + " = $value"
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, fontSize = 12.sp, color = Color.Gray)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text(text, maxLines = 3, fontSize = 13.sp)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("Ninguna (0)") }, onClick = { onChange(0L) })
                opts.forEach { o ->
                    val on = (value and o.code) != 0L
                    DropdownMenuItem(
                        text = { Text((if (on) "✓ " else "     ") + "${o.name} (${o.code})") },
                        onClick = { onChange(value xor o.code) }
                    )
                }
                DropdownMenuItem(text = { Text("Cerrar") }, onClick = { open = false })
            }
        }
    }
}

// ---------- Estilos de juego ----------

data class Style(
    val name: String,
    val desc: String,
    val tactic: Tactic,
    val shiftDef: Float,
    val shiftMid: Float,
    val shiftAtt: Float,
    val widen: Float,
    val ins: Map<String, Long>
)

val estilos = listOf(
    Style(
        "Tiki-taka",
        "Posesión corta, línea alta y presión tras pérdida.",
        Tactic(40, 15, 0, 15, 20, 30, 0, 70, 45, 45, 1),
        0.04f, 0.03f, 0f, 0.9f,
        mapOf(
            "cb" to 16L, "fb" to 8L, "cdm" to 288L, "cm" to 134220032L,
            "cam" to 43008L, "wide" to 4360192L, "st" to 2392072L
        )
    ),
    Style(
        "Contraataque vertical",
        "Bloque medio-bajo y salida rápida hacia el área rival.",
        Tactic(75, 70, 1, 70, 50, 60, 1, 35, 55, 55, 0),
        -0.06f, -0.04f, 0.02f, 1f,
        mapOf(
            "cb" to 16L, "fb" to 16L, "cdm" to 48L, "cm" to 134220288L,
            "cam" to 75776L, "wide" to 1640448L, "st" to 34635776L
        )
    ),
    Style(
        "Gegenpressing",
        "Presión alta y agresiva para robar cerca del área rival.",
        Tactic(65, 40, 0, 45, 35, 45, 0, 90, 80, 60, 1),
        0.06f, 0.05f, 0.02f, 1f,
        mapOf(
            "cb" to 16L, "fb" to 8L, "cdm" to 544L, "cm" to 10752L,
            "cam" to 43008L, "wide" to 2394112L, "st" to 8650760L
        )
    ),
    Style(
        "Juego por bandas",
        "Laterales altos, mucha amplitud y centros al área.",
        Tactic(55, 50, 1, 40, 90, 50, 1, 50, 50, 90, 0),
        0f, 0f, 0.03f, 1.15f,
        mapOf(
            "cb" to 16L, "fb" to 4L, "cdm" to 80L, "cm" to 134220032L,
            "cam" to 43008L, "wide" to 1607680L, "st" to 100696064L
        )
    ),
    Style(
        "Catenaccio moderno",
        "Bloque bajo, líneas juntas y defensa muy ordenada.",
        Tactic(30, 45, 0, 30, 40, 35, 0, 25, 55, 40, 0),
        -0.08f, -0.06f, -0.04f, 0.9f,
        mapOf(
            "cb" to 16L, "fb" to 16L, "cdm" to 144L, "cm" to 134219792L,
            "cam" to 134236160L, "wide" to 2641920L, "st" to 33554472L
        )
    ),
    Style(
        "Falso nueve fluido",
        "Sin referencia fija arriba y mucha movilidad entre líneas.",
        Tactic(45, 25, 1, 25, 25, 40, 1, 65, 50, 50, 1),
        0.03f, 0.03f, -0.02f, 1f,
        mapOf(
            "cb" to 16L, "fb" to 8L, "cdm" to 288L, "cm" to 9728L,
            "cam" to 41984L, "wide" to 2262016L, "st" to 18907136L
        )
    )
)

fun groupOf(p: String): String = when (p) {
    "SW", "CB", "RCB", "LCB" -> "cb"
    "LB", "RB", "LWB", "RWB" -> "fb"
    "CDM", "RDM", "LDM" -> "cdm"
    "CM", "RCM", "LCM" -> "cm"
    "CAM", "RAM", "LAM" -> "cam"
    "LM", "RM", "LW", "RW" -> "wide"
    else -> "st"
}

fun applyStyle(r: Row, st: Style): Row {
    val m = r.toMutableMap()
    for (s in 1..10) {
        val pid = r.i("position$s")
        val name = posNames[pid] ?: continue
        val shift = when {
            pid in 1..8 -> st.shiftDef
            pid in 9..19 -> st.shiftMid
            else -> st.shiftAtt
        }
        val x = 0.5f + (r.f("offset${s}x") - 0.5f) * st.widen
        val y = r.f("offset${s}y") + shift
        m["offset${s}x"] = fmt(x.coerceIn(0.02f, 0.98f))
        m["offset${s}y"] = fmt(y.coerceIn(0.03f, 0.97f))
        val v = st.ins[groupOf(name)]
        if (v != null) m["playerinstruction${s}_1"] = v.toString()
    }
    return m
}

@Composable
fun EstilosTab(current: String, onApply: (Style) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Text("Estilos de juego", fontSize = 18.sp)
        Spacer(Modifier.height(4.dp))
        Text("Formación seleccionada: $current", fontSize = 14.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            "Al aplicar un estilo se ajustan los offsets, las instrucciones de jugador y los " +
                "ajustes de táctica. Si no te gusta, usa Restaurar original en la pestaña Formación.",
            fontSize = 13.sp, color = Color.Gray
        )
        Spacer(Modifier.height(12.dp))
        estilos.forEach { st ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(st.name, fontSize = 16.sp)
                    Text(st.desc, fontSize = 13.sp, color = Color.Gray)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { onApply(st) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Aplicar a la formación")
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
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
