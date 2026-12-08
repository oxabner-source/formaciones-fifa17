package com.formaciones.fifa17

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

data class Slot(
    val pos: String,
    val x: Float,
    val y: Float,
    val i1: Int = 0,
    val i2: Int = 0
)

data class Ins(val code: Int, val name: String)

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

val posIds = linkedMapOf(
    "GK" to 0, "SW" to 1, "RWB" to 2, "RB" to 3, "RCB" to 4, "CB" to 5,
    "LCB" to 6, "LB" to 7, "LWB" to 8, "RDM" to 9, "CDM" to 10, "LDM" to 11,
    "RM" to 12, "RCM" to 13, "CM" to 14, "LCM" to 15, "LM" to 16, "RAM" to 17,
    "CAM" to 18, "LAM" to 19, "RF" to 20, "CF" to 21, "LF" to 22, "RW" to 23,
    "RS" to 24, "ST" to 25, "LS" to 26, "LW" to 27
)

val posList = posIds.keys.toList()

fun posLabel(p: String): String = "$p (${posIds[p]})"

val base433 = listOf(
    Slot("GK", 0.5f, 0.015f),
    Slot("LB", 0.1f, 0.25f), Slot("LCB", 0.35f, 0.2f),
    Slot("RCB", 0.65f, 0.2f), Slot("RB", 0.9f, 0.25f),
    Slot("CDM", 0.5f, 0.38f), Slot("LCM", 0.3f, 0.5f), Slot("RCM", 0.7f, 0.5f),
    Slot("LW", 0.15f, 0.75f), Slot("ST", 0.5f, 0.8f), Slot("RW", 0.85f, 0.75f)
)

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

fun insFor(pos: String): List<Ins> {
    val none = listOf(Ins(0, "Ninguna"))
    return none + when (pos) {
        "SW", "CB", "RCB", "LCB" -> insCb
        "LB", "RB", "LWB", "RWB" -> insFb
        "CDM", "RDM", "LDM" -> insCdm
        "CM", "RCM", "LCM" -> insCm
        "CAM", "RAM", "LAM" -> insCam
        "LM", "RM", "LW", "RW" -> insWide
        "ST", "CF", "RF", "LF", "RS", "LS" -> insSt
        else -> emptyList()
    }
}

val posOpciones = listOf("Organizado", "Forma libre")
val lineaOpciones = listOf("Cubrir", "Fuera de juego")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { App() } }
    }
}

@Composable
fun App() {
    var tab by remember { mutableIntStateOf(0) }
    var slots by remember { mutableStateOf(base433) }
    var tactic by remember { mutableStateOf(Tactic()) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Formación") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Táctica") })
        }
        if (tab == 0) {
            FormacionTab(slots) { slots = it }
        } else {
            TacticaTab(tactic) { tactic = it }
        }
    }
}

@Composable
fun FormacionTab(slots: List<Slot>, onChange: (List<Slot>) -> Unit) {
    var sel by remember { mutableIntStateOf(0) }
    val s = slots[sel]
    val opciones = insFor(s.pos)

    fun update(n: Slot) {
        onChange(slots.toMutableList().also { it[sel] = n })
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Text("Formación 4-3-3", fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(0.8f).background(Color(0xFF2E7D32))) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(18.dp)) {
                slots.forEachIndexed { i, p ->
                    Box(
                        Modifier
                            .offset(maxWidth * p.x - 16.dp, maxHeight * (1f - p.y) - 16.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (i == sel) Color.Yellow else Color.White)
                            .clickable { sel = i },
                        contentAlignment = Alignment.Center
                    ) { Text("$i", fontSize = 12.sp, color = Color.Black) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Slot $sel · ${posLabel(s.pos)}", fontSize = 16.sp)

        Text("offset${sel}x: " + "%.6f".format(Locale.US, s.x))
        Slider(
            value = s.x,
            onValueChange = { update(s.copy(x = it)) },
            valueRange = 0f..0.999999f
        )
        Text("offset${sel}y: " + "%.6f".format(Locale.US, s.y))
        Slider(
            value = s.y,
            onValueChange = { update(s.copy(y = it)) },
            valueRange = 0f..0.999999f
        )

        Selector(
            label = "position${sel}",
            current = posLabel(s.pos),
            options = posList.map { posLabel(it) }
        ) { i -> update(s.copy(pos = posList[i], i1 = 0, i2 = 0)) }

        if (opciones.size > 1) {
            val cur1 = opciones.firstOrNull { it.code == s.i1 } ?: opciones[0]
            val cur2 = opciones.firstOrNull { it.code == s.i2 } ?: opciones[0]
            Selector(
                label = "playerinstruction${sel}_1",
                current = "${cur1.name} (${cur1.code})",
                options = opciones.map { "${it.name} (${it.code})" }
            ) { i -> update(s.copy(i1 = opciones[i].code)) }
            Selector(
                label = "playerinstruction${sel}_2",
                current = "${cur2.name} (${cur2.code})",
                options = opciones.map { "${it.name} (${it.code})" }
            ) { i -> update(s.copy(i2 = opciones[i].code)) }
        } else {
            Spacer(Modifier.height(8.dp))
            Text("Esta posición no tiene instrucciones.", fontSize = 13.sp, color = Color.Gray)
        }
        Spacer(Modifier.height(24.dp))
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
