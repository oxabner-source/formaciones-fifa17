package com.formaciones.fifa17

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

data class Slot(val pos: String, val x: Float, val y: Float)

// Offsets de ejemplo (placeholders); luego los reemplazamos por los reales
val base433 = listOf(
    Slot("GK", 0.5f, 0.015f),
    Slot("LB", 0.1f, 0.25f), Slot("CB", 0.35f, 0.2f),
    Slot("CB", 0.65f, 0.2f), Slot("RB", 0.9f, 0.25f),
    Slot("CDM", 0.5f, 0.38f), Slot("CM", 0.3f, 0.5f), Slot("CM", 0.7f, 0.5f),
    Slot("LW", 0.15f, 0.75f), Slot("ST", 0.5f, 0.8f), Slot("RW", 0.85f, 0.75f)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Editor() } }
    }
}

@Composable
fun Editor() {
    var slots by remember { mutableStateOf(base433) }
    var sel by remember { mutableIntStateOf(0) }
    val s = slots[sel]

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Formación 4-3-3", fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth().aspectRatio(0.75f).background(Color(0xFF2E7D32))
        ) {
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
        Spacer(Modifier.height(12.dp))
        Text("Slot $sel · ${s.pos}")
        Text("offset${sel}x: " + "%.6f".format(Locale.US, s.x))
        Slider(
            value = s.x,
            onValueChange = { v ->
                slots = slots.toMutableList().also { it[sel] = s.copy(x = v) }
            },
            valueRange = 0f..0.999999f
        )
        Text("offset${sel}y: " + "%.6f".format(Locale.US, s.y))
        Slider(
            value = s.y,
            onValueChange = { v ->
                slots = slots.toMutableList().also { it[sel] = s.copy(y = v) }
            },
            valueRange = 0f..0.999999f
        )
    }
}
