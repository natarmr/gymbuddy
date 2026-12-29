package com.heracles.coach.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heracles.coach.data.spotter.*

@Composable
fun SpotterScreen(snapshot: SpotterSnapshot, onStart: () -> Unit, onGo: () -> Unit, onStop: () -> Unit,
    onPause: () -> Unit, onResume: () -> Unit, onFinish: () -> Unit, onShowLog: () -> Unit,
    onBack: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val state = snapshot.state
    val completed = state == SpotterState.SET_DONE || state == SpotterState.WORKOUT_DONE
    SoftLightSurface(modifier) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                Text("Spotter", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onShowLog) { Icon(Icons.Outlined.History, "Saved history") }
            }
            if (state == SpotterState.IDLE || state == SpotterState.LISTENING_CONFIG || state == SpotterState.ERROR) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice counted sets", style = MaterialTheme.typography.labelMedium, color = c.primary)
                    Text(if (state == SpotterState.ERROR) "Try your setup again" else "Count your next set by voice", style = MaterialTheme.typography.headlineMedium)
                    Text("Say the exercise, sets and reps to set up your workout", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VoiceMeter(if (state == SpotterState.LISTENING_CONFIG) snapshot.micLevel else 0f)
                    Text(if (state == SpotterState.LISTENING_CONFIG) "Voice setup" else "Your session starts with your voice", style = MaterialTheme.typography.labelMedium, color = c.primary)
                }
                if (state == SpotterState.LISTENING_CONFIG) {
                    SoftPanel(Modifier.fillMaxWidth()) {
                        Text("What you said", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                        Text(snapshot.transcript.ifBlank { "Say your exercise, sets, and reps." }, style = MaterialTheme.typography.bodyLarge)
                    }
                } else {
                    SoftPanel(Modifier.fillMaxWidth()) {
                        Text("Try saying", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                        Text("“Squats, 3 sets and 12 reps.”", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (state == SpotterState.IDLE || state == SpotterState.ERROR) {
                    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(10.dp)) {
                        Text(if (state == SpotterState.ERROR) "Try microphone again" else "Start with your voice", Modifier.weight(1f))
                        Icon(Icons.Outlined.Mic, null, Modifier.size(20.dp))
                    }
                }
            } else if (completed) {
                Text("Set recap", style = MaterialTheme.typography.labelMedium, color = c.primary)
                Text(if (state == SpotterState.WORKOUT_DONE) "Workout complete" else "Set saved", style = MaterialTheme.typography.headlineMedium)
                SoftPanel(Modifier.fillMaxWidth()) { SessionSummary(snapshot.sessionRecords) }
                Text(if (state == SpotterState.SET_DONE) "Say “go” when you're ready for the next set." else "Say “new workout” to begin again.", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                Button(onClick = if (state == SpotterState.SET_DONE) onGo else onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(10.dp)) {
                    Text(if (state == SpotterState.SET_DONE) "Next set" else "New workout")
                }
                if (state == SpotterState.SET_DONE) TextButton(onClick = onFinish) { Text("Finish workout") }
                TextButton(onClick = onShowLog) { Text("View saved history") }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(snapshot.config?.exercise?.replace('-', ' ')?.replaceFirstChar { it.uppercase() } ?: "Your workout", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    snapshot.config?.let {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.width(4.dp).height(20.dp).background(c.primary, RoundedCornerShape(2.dp)))
                            Text("Set ${snapshot.setIndex} / ${it.sets}", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().heightIn(min = 260.dp).padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(when(state) { SpotterState.COUNTDOWN -> "Get ready"; SpotterState.AWAIT_GO -> "Ready when you are"; SpotterState.PAUSED -> "Paused"; else -> "Your count" }, style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Text(when(state) { SpotterState.COUNTDOWN -> snapshot.countdown.toString(); SpotterState.AWAIT_GO -> "Go"; else -> snapshot.currentReps.toString() }, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 100.sp, lineHeight = 108.sp, fontFeatureSettings = "tnum", letterSpacing = (-3).sp, fontWeight = FontWeight.Medium), color = c.onSurface)
                    Text(if (state == SpotterState.PAUSED) "Paused · say “resume”" else if (state == SpotterState.AWAIT_GO) "Say “go” to begin" else "of ${snapshot.config?.reps ?: 0} timed reps", style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    if (state == SpotterState.COUNTING) {
                        LinearProgressIndicator(progress = { snapshot.currentReps.toFloat() / (snapshot.config?.reps ?: 1).coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth(), color = c.primary, trackColor = c.surfaceContainerHigh)
                        Text("${snapshot.elapsedSec.toInt()}s active", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    VoiceMeter(snapshot.micLevel)
                }
                when (state) {
                    SpotterState.AWAIT_GO -> Button(onClick = onGo, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(10.dp)) { Text("Start set") }
                    SpotterState.COUNTING, SpotterState.PAUSED -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = if (state == SpotterState.PAUSED) onResume else onPause, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp)) { Text(if (state == SpotterState.PAUSED) "Resume" else "Pause") }
                        OutlinedButton(onClick = onStop, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp)) { Text("Finish set") }
                    }
                    else -> Unit
                }
                if (state == SpotterState.COUNTDOWN || state == SpotterState.AWAIT_GO) TextButton(onClick = onPause) { Text("Pause session") }
                TextButton(onClick = onFinish, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Finish workout") }
                if (state == SpotterState.COUNTING) Text("Say “pause”, “stop”, or “finish workout”.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            if (snapshot.statusMessage.isNotBlank()) {
                SoftPanel(Modifier.fillMaxWidth()) {
                    Text(snapshot.statusMessage, style = MaterialTheme.typography.bodyMedium, color = if (state == SpotterState.ERROR) c.error else c.onSurfaceVariant, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            Text("Timed voice counting. Use safety rails or a human spotter for heavy sets.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

@Composable
private fun VoiceMeter(level: Float) {
    val amplitude by animateFloatAsState(level.coerceIn(0f, 1f), tween(100), label = "microphone level")
    Row(Modifier.height(40.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(12, 25, 36, 21, 32, 16, 28).forEach { height ->
            Box(Modifier.width(5.dp).height((6 + height * amplitude).dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)))
        }
    }
}

@Composable
fun SpotterLogScreen(
    records: List<SpotterSetRecord>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    SoftLightSurface(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("History", style = MaterialTheme.typography.displaySmall, color = colors.onSurface)
            }
            Text("${records.size} sets · ${records.sumOf { it.actualReps }} reps", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            if (records.isEmpty()) {
                Text("No saved sets yet. Finish your first set to see it here.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(records.sortedByDescending { it.timestampMs }) { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceContainerLowest, RoundedCornerShape(16.dp))
                                .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    r.exercise.replace('-', ' ').replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                )
                                Text(
                                    "${r.day} · Set ${r.setIndex}/${r.totalSets} · ${r.durationSec.toInt()}s" +
                                        (r.weightKg?.let { " · ${it} kg" } ?: "") +
                                        if (r.completedEarly) " · stopped early" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Text("${r.actualReps}/${r.targetReps} timed reps", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                        }
                    }
                }
            }
        }
    }
}
