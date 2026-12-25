package com.heracles.coach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.heracles.coach.R
import com.heracles.coach.core.exercises.Strictness

/**
 * First functional Phase 2 screen: camera preview + OpenGL skeleton + compact
 * HUD. Visual styling will be aligned with the reference images next.
 */
@Composable
fun CameraScreen(
    snapshot: UiSnapshot,
    strictness: Strictness,
    previewView: PreviewView,
    overlayView: SkeletonOverlayView,
    onRecalibrate: () -> Unit,
    onModeChange: (WorkoutMode) -> Unit,
    onStrictnessChange: (Strictness) -> Unit,
    onDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Heracles Form Coach", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${snapshot.mode} · ${snapshot.delegate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF101418), RoundedCornerShape(16.dp)),
            ) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                AndroidView(factory = { overlayView }, modifier = Modifier.fillMaxSize())
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .background(Color(0x99000000), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Reps: ${snapshot.repCount}", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    Text("Phase: ${snapshot.phase.wire}", color = Color(0xFFC8E6C9), style = MaterialTheme.typography.bodyMedium)
                    Text("Verdict: ${snapshot.verdictText}", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Confidence: ${"%.2f".format(snapshot.confidence)} · ${snapshot.poseP95Ms.toInt()} ms p95",
                        color = Color(0xFFB0BEC5),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (snapshot.cueText.isNotBlank()) {
                    Text(
                        snapshot.cueText,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(12.dp)
                            .background(Color(0xCC1B5E20), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (snapshot.statusMessage.isNotBlank()) {
                Text(snapshot.statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Text(stringResource(R.string.privacy_notice), style = MaterialTheme.typography.labelSmall)
            Text(stringResource(R.string.general_guidance_notice), style = MaterialTheme.typography.labelSmall)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onRecalibrate, modifier = Modifier.weight(1f)) { Text("Recalibrate") }
                Button(onClick = { onModeChange(WorkoutMode.CAMERA) }, modifier = Modifier.weight(0.7f)) { Text("Camera") }
                Button(onClick = { onModeChange(WorkoutMode.REPLAY) }, modifier = Modifier.weight(0.7f)) { Text("Replay") }
                Button(onClick = { onModeChange(WorkoutMode.MOCK) }, modifier = Modifier.weight(0.7f)) { Text("Mock") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Strictness:", style = MaterialTheme.typography.labelMedium)
                for (level in Strictness.entries) {
                    FilterChip(
                        selected = level == strictness,
                        onClick = { onStrictnessChange(level) },
                        label = { Text(level.wire) },
                    )
                }
                Button(onClick = onDiagnostics) { Text("Diagnostics") }
            }
        }
    }
}
