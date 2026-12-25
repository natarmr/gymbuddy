package com.heracles.coach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.heracles.coach.R
import com.heracles.coach.core.exercises.Strictness

/** Live camera + OpenGL skeleton session, themed to match the Trainer Home screen. */
@Composable
fun CameraScreen(
    snapshot: UiSnapshot,
    strictness: Strictness,
    previewView: PreviewView,
    overlayView: SkeletonOverlayView,
    onBack: () -> Unit,
    onFlipCamera: () -> Unit,
    onRecalibrate: () -> Unit,
    onModeChange: (WorkoutMode) -> Unit,
    onStrictnessChange: (Strictness) -> Unit,
    onDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Record form", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(
                        "${snapshot.mode} · ${snapshot.delegate} · ${snapshot.resolution}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    "${snapshot.fps.toInt()} fps",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF101418), RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp)),
            ) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                AndroidView(factory = { overlayView }, modifier = Modifier.fillMaxSize())
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .background(Color(0x99000000), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text("Reps: ${snapshot.repCount}", color = Color.White, style = MaterialTheme.typography.displaySmall)
                    Text("Phase: ${snapshot.phase.wire}", color = Color(0xFFEAD7FF), style = MaterialTheme.typography.bodyMedium)
                    Text("Verdict: ${snapshot.verdictText}", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Confidence: ${"%.2f".format(snapshot.confidence)} · ${snapshot.poseP95Ms.toInt()} ms p95",
                        color = Color(0xFFCBC4CF),
                        style = MaterialTheme.typography.labelMedium,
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
                            .background(Color(0xCC544171), RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (snapshot.statusMessage.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(snapshot.statusMessage, style = MaterialTheme.typography.bodySmall, color = colors.error)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = snapshot.mode == "camera",
                    onClick = { onModeChange(WorkoutMode.CAMERA) },
                    label = { Text("Camera") },
                )
                FilterChip(
                    selected = snapshot.mode == "replay",
                    onClick = { onModeChange(WorkoutMode.REPLAY) },
                    label = { Text("Replay") },
                )
                FilterChip(
                    selected = snapshot.mode == "mock",
                    onClick = { onModeChange(WorkoutMode.MOCK) },
                    label = { Text("Mock") },
                )
                Spacer(Modifier.weight(1f))
                FilterChip(selected = snapshot.isFrontCamera, onClick = onFlipCamera, label = { Text(if (snapshot.isFrontCamera) "Front" else "Back") })
                FilterChip(selected = false, onClick = onRecalibrate, label = { Text("Recalibrate") })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Strictness", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                for (level in Strictness.entries) {
                    FilterChip(
                        selected = level == strictness,
                        onClick = { onStrictnessChange(level) },
                        label = { Text(level.wire) },
                    )
                }
                Spacer(Modifier.weight(1f))
                FilterChip(selected = false, onClick = onDiagnostics, label = { Text("Diagnostics") })
            }
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.privacy_notice) + " · " +
                    stringResource(R.string.general_guidance_notice),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
