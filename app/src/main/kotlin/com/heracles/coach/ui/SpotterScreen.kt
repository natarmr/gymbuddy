package com.heracles.coach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.heracles.coach.data.spotter.SpotterSetRecord
import com.heracles.coach.data.spotter.SpotterSnapshot
import com.heracles.coach.data.spotter.SpotterState

@Composable
fun SpotterScreen(
    snapshot: SpotterSnapshot,
    onStart: () -> Unit,
    onGo: () -> Unit,
    onStop: () -> Unit,
    onShowLog: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Spotter", style = MaterialTheme.typography.displaySmall, color = colors.onSurface)
                    Text("Voice-controlled counting", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Text(
                    "Today's log",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    modifier = Modifier.clickable(onClick = onShowLog),
                )
            }

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFFF6E7C8), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (snapshot.state) {
                        SpotterState.IDLE -> {
                            Text("Ready to spot", style = MaterialTheme.typography.titleMedium, color = Color(0xFF5A3C06))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Tap the mic, then say your exercise, reps and sets.\nExample: \"Squat, 12 reps, 3 sets, 40 kg\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF5A3C06),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(24.dp))
                            MicButton(level = snapshot.micLevel, onClick = onStart)
                        }
                        SpotterState.LISTENING_CONFIG -> {
                            MicButton(level = snapshot.micLevel, onClick = {})
                            Spacer(Modifier.height(16.dp))
                            Text("Listening…", style = MaterialTheme.typography.titleMedium, color = Color(0xFF5A3C06))
                            Text(
                                if (snapshot.transcript.isNotBlank()) "\"${snapshot.transcript}\""
                                else "Say: squat, 12 reps, 3 sets",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF5A3C06),
                                textAlign = TextAlign.Center,
                            )
                        }
                        SpotterState.COUNTDOWN -> {
                            Text("Get ready", style = MaterialTheme.typography.titleMedium, color = Color(0xFF5A3C06))
                            Text("${snapshot.countdown}", style = MaterialTheme.typography.displayLarge, color = Color(0xFF392755))
                            snapshot.config?.let { Text("${it.exercise} · ${it.reps} reps × ${it.sets} sets", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5A3C06)) }
                        }
                        SpotterState.AWAIT_GO -> {
                            Text("Set ${snapshot.setIndex}", style = MaterialTheme.typography.titleMedium, color = Color(0xFF5A3C06))
                            Spacer(Modifier.height(8.dp))
                            Text("Say GO", style = MaterialTheme.typography.displayLarge, color = Color(0xFF392755))
                            snapshot.config?.let { Text("${it.exercise} · ${it.reps} reps", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5A3C06)) }
                            Spacer(Modifier.height(20.dp))
                            Button(onClick = onGo) { Text("GO") }
                        }
                        SpotterState.COUNTING -> {
                            Text("${snapshot.currentReps}", style = MaterialTheme.typography.displayLarge, color = Color(0xFF392755))
                            snapshot.config?.let {
                                Text("of ${it.reps} reps · set ${snapshot.setIndex}/${it.sets}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5A3C06))
                            }
                            Text("${snapshot.elapsedSec.toInt()}s", style = MaterialTheme.typography.labelMedium, color = Color(0xFF5A3C06))
                            Spacer(Modifier.height(20.dp))
                            Button(onClick = onStop) { Text("Stop set") }
                        }
                        SpotterState.SET_DONE, SpotterState.WORKOUT_DONE -> {
                            Text(
                                if (snapshot.state == SpotterState.WORKOUT_DONE) "Workout done" else "Set done",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color(0xFF392755),
                            )
                            Text("Today: ${snapshot.todayRecords.size} sets logged", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5A3C06))
                            Spacer(Modifier.height(20.dp))
                            Button(onClick = onShowLog) { Text("View today's log") }
                        }
                        SpotterState.ERROR -> {
                            Text(snapshot.statusMessage, style = MaterialTheme.typography.bodyMedium, color = colors.error)
                            Spacer(Modifier.height(16.dp))
                            MicButton(level = 0f, onClick = onStart)
                        }
                    }
                }
            }

            if (snapshot.statusMessage.isNotBlank() && snapshot.state != SpotterState.ERROR) {
                Spacer(Modifier.height(8.dp))
                Text(snapshot.statusMessage, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Voice count only — not a physical spotter. Use safety rails or a human spotter for heavy sets.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MicButton(level: Float, onClick: () -> Unit) {
    val scale = 1f + level * 0.25f
    Box(
        modifier = Modifier
            .size((88 * scale).dp)
            .background(Color(0xFF544171), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Mic, contentDescription = "Tap to speak", modifier = Modifier.size(40.dp), tint = Color.White)
    }
}

@Composable
fun SpotterLogScreen(
    records: List<SpotterSetRecord>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Today's log", style = MaterialTheme.typography.displaySmall, color = colors.onSurface)
            }
            Text("${records.size} sets · ${records.sumOf { it.actualReps }} reps", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            if (records.isEmpty()) {
                Text("No sets recorded today.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(records) { r ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceContainerLow, RoundedCornerShape(12.dp))
                                .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    r.exercise.replace('-', ' ').replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                )
                                Text(
                                    "Set ${r.setIndex}/${r.totalSets}" +
                                        (r.weightKg?.let { " · ${it.toInt()} kg" } ?: "") +
                                        if (r.completedEarly) " · stopped early" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Text("${r.actualReps} reps", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                        }
                    }
                }
            }
        }
    }
}
