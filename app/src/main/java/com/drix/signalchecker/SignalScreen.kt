package com.drix.signalchecker

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val Ink = Color(0xFF142B23)
private val Green = Color(0xFF24634B)
private val Muted = Color(0xFF65736D)
private val Background = Color(0xFFF7F8FA)
private val PaleGreen = Color(0xFFE9F1EC)

@Composable
fun SignalCheckerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Green, background = Background,
        surface = Color.White, onSurface = Ink, onBackground = Ink, secondary = Muted), content = content)
}

@Composable
fun SignalScreen(
    state: MeterState,
    onSelectSim: (Int) -> Unit,
    onPermission: () -> Unit,
    onRetry: () -> Unit,
    onSettings: () -> Unit,
) {
    var about by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(state.reportedAt) {
        while (true) { now = SystemClock.elapsedRealtime(); delay(1_000) }
    }
    val reading = state.reading.takeIf { state.status == MeterStatus.LIVE }
    val selected = state.sims.firstOrNull { it.id == state.selectedId }
    // The hero number is already oversized; keep it readable without clipping at large system fonts.
    val heroFontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Surface(color = Background, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            val contentHeight = maxHeight
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .heightIn(min = contentHeight).padding(horizontal = 28.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(Green, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        SignalBars(4, Modifier.size(21.dp), active = Color.White, inactive = Color.White)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("signal checker", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
                    TextButton(onClick = { about = true }) { Text("About", color = Muted) }
                }
                Spacer(Modifier.height(40.dp))
                Text("YOUR CELLULAR SIGNAL", fontSize = 11.sp, letterSpacing = 2.sp, color = Muted, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                if (selected != null) {
                    Surface(color = PaleGreen, shape = CircleShape) {
                        Text("${selected.name}  ·  ${reading?.metric?.network ?: "SIM ${selected.slot + 1}"}",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 13.sp,
                            fontWeight = FontWeight.Medium, color = Green, maxLines = 2, textAlign = TextAlign.Center)
                    }
                } else {
                    Text("A little clarity, wherever you are.", color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(34.dp))
                SignalBars(reading?.bars ?: 0, Modifier.width(100.dp).height(64.dp))
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                        contentDescription = reading?.let { "Signal strength ${it.percent} percent" } ?: "Signal strength unavailable"
                    }) {
                    Text(reading?.percent?.toString() ?: "—", color = Ink,
                        fontSize = (112 / heroFontScale).sp, lineHeight = (120 / heroFontScale).sp, fontWeight = FontWeight.Light,
                        letterSpacing = (-7).sp, maxLines = 1, softWrap = false)
                    if (reading != null) Text("%", color = Muted, fontSize = (36 / heroFontScale).sp, fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(start = 5.dp, bottom = 18.dp))
                }
                Text(reading?.let { "${it.dbm} dBm · ${it.metric.label}" } ?: "— dBm", color = Ink,
                    fontSize = 18.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                Text("Closer to zero means stronger.", color = Muted, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 7.dp), textAlign = TextAlign.Center)
                Spacer(Modifier.height(22.dp))
                if (reading != null) {
                    val seconds = state.reportedAt?.let { ((now - it).coerceAtLeast(0) / 1_000) }
                    val fresh = seconds != null && seconds < 30
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(if (fresh) Green else Muted, CircleShape))
                        Spacer(Modifier.width(7.dp))
                        Text(if (seconds == null) "Last reported reading" else if (seconds < 2) "Just reported" else "Reported ${seconds}s ago",
                            color = Muted, fontSize = 12.sp)
                    }
                } else {
                    StatusMessage(state.status, onPermission, onRetry, onSettings)
                }
                Spacer(Modifier.height(38.dp))
                if (state.sims.isNotEmpty()) {
                    Text("SELECT SIM", fontSize = 10.sp, letterSpacing = 1.8.sp, color = Muted, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    // A vertical list also accommodates larger text and long carrier names.
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        state.sims.forEach { sim ->
                            val isSelected = sim.id == state.selectedId
                            Surface(onClick = { onSelectSim(sim.id) }, shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) Green else Color.White,
                                modifier = Modifier.fillMaxWidth().semantics {
                                    contentDescription = "SIM ${sim.slot + 1}, ${sim.name}${if (isSelected) ", selected" else ""}"
                                }) {
                                Row(Modifier.padding(horizontal = 18.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${sim.slot + 1}", color = if (isSelected) Color.White else Green,
                                        fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.width(28.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(sim.name, color = if (isSelected) Color.White else Ink, fontWeight = FontWeight.Medium,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (sim.isDataSim) Text("Mobile data SIM", fontSize = 11.sp,
                                            color = if (isSelected) Color(0xFFCEE2D7) else Muted)
                                    }
                                    Text(if (isSelected) "Viewing" else "View", fontSize = 12.sp,
                                        color = if (isSelected) Color.White else Green)
                                }
                            }
                        }
                    }
                    Text("Selecting a SIM only changes this view.", color = Muted, fontSize = 11.sp,
                        modifier = Modifier.padding(top = 12.dp), textAlign = TextAlign.Center)
                }
                Spacer(Modifier.weight(1f))
                Text("Estimated strength. Not internet speed.", color = Muted, fontSize = 11.sp,
                    modifier = Modifier.padding(top = 30.dp, bottom = 8.dp), textAlign = TextAlign.Center)
            }
        }
    }
    if (about) {
        AlertDialog(onDismissRequest = { about = false }, title = { Text("A clearer signal") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("The percentage is an estimated strength score from 1% (weakest) to 100% (strongest). It is not a percentage of radio power or a speed test.")
                    Text("For 4G and 5G, −120 dBm or lower maps to 1%; −80 dBm or higher maps to 100%. Values in between follow a straight scale. Other network types use their own ranges.")
                    Text("Android supplies the readings. Updates and availability for a second SIM depend on your phone. A 5G connection may also report LTE; the label identifies the signal actually measured.")
                    Text("No account, location tracking, or internet connection required. Monitoring stops when you leave the app.")
                }
            }, confirmButton = { TextButton(onClick = { about = false }) { Text("Got it") } })
    }
}

@Composable
private fun SignalBars(level: Int, modifier: Modifier = Modifier, active: Color = Green, inactive: Color = Color(0xFFDCE4DF)) {
    Canvas(modifier.semantics { contentDescription = "$level of 4 signal bars" }) {
        val gap = size.width * 0.09f
        val width = (size.width - gap * 3) / 4
        repeat(4) { index ->
            val height = size.height * (0.28f + index * 0.24f)
            drawRoundRect(color = if (index < level) active else inactive,
                topLeft = Offset(index * (width + gap), size.height - height),
                size = Size(width, height), cornerRadius = CornerRadius(width * 0.20f))
        }
    }
}

@Composable
private fun StatusMessage(status: MeterStatus, onPermission: () -> Unit, onRetry: () -> Unit, onSettings: () -> Unit) {
    val (title, detail) = when (status) {
        MeterStatus.PERMISSION -> "Let’s find your signal" to "Allow phone access to read your SIMs and signal strength."
        MeterStatus.UNSUPPORTED -> "A cellular phone is needed" to "This device does not provide cellular signal readings."
        MeterStatus.NO_SIM -> "No active SIM" to "Insert or enable a SIM, then come back here."
        MeterStatus.WAITING -> "Listening for your signal" to "Waiting for a reading from your phone…"
        MeterStatus.NO_SERVICE -> "No cellular service" to "Your SIM is not connected to a cellular network."
        MeterStatus.AIRPLANE -> "Airplane mode is on" to "Turn it off to check your cellular signal."
        MeterStatus.ERROR -> "Couldn’t read the signal" to "Try connecting to the phone’s signal monitor again."
        else -> "Reading unavailable" to "Your phone hasn’t supplied a usable reading for this SIM."
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Text(detail, color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp), lineHeight = 19.sp)
        Spacer(Modifier.height(14.dp))
        when (status) {
            MeterStatus.PERMISSION -> Button(onClick = onPermission, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("Allow phone access") }
            MeterStatus.WAITING -> CircularProgressIndicator(Modifier.size(22.dp), color = Green, strokeWidth = 2.dp)
            MeterStatus.NO_SIM, MeterStatus.AIRPLANE -> OutlinedButton(onClick = onSettings) { Text("Open network settings") }
            MeterStatus.UNSUPPORTED -> Unit
            else -> OutlinedButton(onClick = onRetry) { Text("Try again") }
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun SignalPreview() {
    SignalCheckerTheme {
        SignalScreen(MeterState(listOf(SimOption(1, 0, "Globe", true), SimOption(2, 1, "Smart", false)),
            selectedId = 1, status = MeterStatus.LIVE, reading = RadioReading(-95, SignalMetric.LTE),
            reportedAt = SystemClock.elapsedRealtime()), {}, {}, {}, {})
    }
}
