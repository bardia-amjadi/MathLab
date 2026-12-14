package com.powermath.wear

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.powermath.math.AngleMode
import com.powermath.math.ResultMode
import com.powermath.math.Workspace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Bg = Color(0xFF000000)
private val KeyNum = Color(0xFF2A2A2E)
private val KeyOp = Color(0xFF3B4254)
private val KeyFn = Color(0xFF1E2A3C)
private val KeyAct = Color(0xFF4A2B2B)
private val KeyEq = Color(0xFF2F6BFF)
private val Dim = Color(0xFFB0B0B0)
private val Accent = Color(0xFF7DB7FF)
private val ErrorColor = Color(0xFFFF8A80)

@Composable
fun WatchApp(prefs: SharedPreferences) {
    val ws = remember { Workspace() }
    var ui by remember { mutableStateOf(loadSettings(prefs)) }
    var preview by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val jobHolder = remember { arrayOfNulls<Job>(1) }

    // Live preview while typing (kept off the main thread, restarted on every change).
    LaunchedEffect(ui.editor.text, ui.angle, ui.mode) {
        if (ui.editor.text.isBlank()) {
            preview = null
        } else {
            delay(150)
            val snapshot = ui
            preview = withContext(Dispatchers.Default) { WatchLogic.preview(snapshot, ws) }
        }
    }

    fun press(a: Act) {
        when (a) {
            Act.ClearAll -> {
                jobHolder[0]?.cancel()
                busy = false
                details = false
                ui = WatchLogic.apply(ui, ws, a)
            }
            Act.ToggleAngle, Act.ToggleMode -> {
                ui = WatchLogic.apply(ui, ws, a)
                saveSettings(prefs, ui)
            }
            Act.Equals, is Act.Wrap -> if (!busy) {
                busy = true
                val snapshot = ui
                jobHolder[0] = scope.launch {
                    val next = withContext(Dispatchers.Default) { WatchLogic.apply(snapshot, ws, a) }
                    ui = next
                    busy = false
                }
            }
            else -> if (!busy) ui = WatchLogic.apply(ui, ws, a)
        }
    }

    BackHandler(enabled = details) { details = false }

    MaterialTheme {
        Box(Modifier.fillMaxSize().background(Bg)) {
            if (details) {
                DetailsView(ui = ui, onBack = { details = false })
            } else {
                Column(Modifier.fillMaxSize()) {
                    val dm = WatchLogic.display(ui, preview, busy)
                    DisplayArea(dm = dm, onTap = { if (dm.hasDetails && !busy) details = true })
                    Keypad(ui = ui, onPress = { press(it) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DisplayArea(dm: DisplayModel, onTap: () -> Unit) {
    val mainSize = when {
        dm.main.length <= 9 -> 22.sp
        dm.main.length <= 16 -> 17.sp
        else -> 13.sp
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clickable(enabled = dm.hasDetails, onClick = onTap)
            .padding(start = 26.dp, end = 26.dp, top = 22.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = dm.expression,
            color = Dim,
            fontSize = 13.sp,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = dm.main,
            color = if (dm.isError) ErrorColor else if (dm.isPreview) Dim else Color.White,
            fontSize = mainSize,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth()
        )
        if (dm.hasDetails) {
            Text(
                text = "▾ details",
                color = Accent,
                fontSize = 9.sp,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun Keypad(ui: CalcUi, onPress: (Act) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (row in WatchKeys.rows) {
            Row(
                modifier = Modifier.fillMaxWidth().height(38.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (key in row) {
                    val label = when (key.act) {
                        Act.ToggleAngle -> if (ui.angle == AngleMode.DEG) "DEG" else "RAD"
                        Act.ToggleMode -> when (ui.mode) {
                            ResultMode.EXACT -> "Exact"
                            ResultMode.DECIMAL -> "Decimal"
                            ResultMode.SCIENTIFIC -> "Sci"
                        }
                        else -> key.label ?: ""
                    }
                    KeyButton(
                        label = label,
                        kind = key.kind,
                        onClick = { onPress(key.act) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
        Spacer(Modifier.height(44.dp))
    }
}

@Composable
private fun KeyButton(label: String, kind: KeyKind, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = when (kind) {
        KeyKind.NUM -> KeyNum
        KeyKind.OP -> KeyOp
        KeyKind.FN -> KeyFn
        KeyKind.ACT -> KeyAct
        KeyKind.EQ -> KeyEq
    }
    val size = when {
        label.length <= 2 -> 16.sp
        label.length == 3 -> 13.sp
        else -> 11.sp
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = size,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DetailsView(ui: CalcUi, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(30.dp))
        when (val r = ui.result) {
            is ResultUi.Ok -> {
                Text(text = r.input, color = Dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                for (line in WatchLogic.resultLines(r, ui.mode)) {
                    Text(text = line, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                if (r.outcome.steps.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(text = "Steps", color = Accent, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    for (step in r.outcome.steps) {
                        Spacer(Modifier.height(4.dp))
                        Text(text = step, color = Dim, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            is ResultUi.Err -> {
                Text(text = r.input, color = Dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text(text = r.message, color = ErrorColor, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            ResultUi.None -> {}
        }
        Spacer(Modifier.height(12.dp))
        KeyButton(label = "Back", kind = KeyKind.EQ, onClick = onBack, modifier = Modifier.fillMaxWidth().height(40.dp))
        Spacer(Modifier.height(44.dp))
    }
}
