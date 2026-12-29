package com.heracles.coach.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.heracles.coach.core.exercises.Strictness
import com.heracles.coach.core.model.RepPhase

/** Focused coaching view with secondary controls in a session settings sheet. */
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
    var showControls by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    SoftLightSurface(modifier) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            // Session header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (snapshot.mode == "video") "Video review" else "Live trainer",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                    )
                    Text(
                        snapshot.exercise.replace('-', ' ').replaceFirstChar { it.uppercase() }
                            + " · " + snapshot.exerciseStatus.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { showControls = true }) {
                    Icon(Icons.Outlined.Tune, contentDescription = "Session settings")
                }
            }
            Spacer(Modifier.height(16.dp))

            // Dark preview card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1B2721)),
            ) {
                if (snapshot.mode == "video") {
                    AndroidView(
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.CENTER_CROP
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                        },
                        update = { view -> snapshot.videoFrame?.let(view::setImageBitmap) },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                }
                AndroidView(factory = { overlayView }, modifier = Modifier.fillMaxSize())

                // Top labels inside preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        when (snapshot.mode) { "video" -> "Video review"; "camera" -> "Camera"; else -> "Demo · ${snapshot.mode}" },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (snapshot.phase == RepPhase.PAUSED) "Paused" else if (snapshot.mode == "camera") "Live" else "Review",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (snapshot.mode == "camera") {
                            IconButton(onClick = onFlipCamera) {
                                Icon(Icons.Outlined.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                            }
                        }
                    }
                }

                // Dashed body guide (hidden while showing a decoded video frame)
                if (snapshot.mode == "camera" && !snapshot.fullBodyInView) {
                    val guideColor = Color(0xFFB4C8BB)
                    Canvas(modifier = Modifier.size(220.dp, 320.dp).align(Alignment.Center)) {
                        val rect = Size(size.width, size.height)
                        drawRoundRect(
                            color = guideColor,
                            topLeft = Offset.Zero,
                            size = rect,
                            cornerRadius = CornerRadius(size.width / 2, size.width / 2),
                            style = Stroke(width = 2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                        )
                    }
                    Text(
                        "Step back until your\nwhole body is visible",
                        color = Color(0xFFF1F5EF),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                // Video analysis progress bar
                snapshot.analysisProgress?.let { progress ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(top = 52.dp, start = 16.dp, end = 16.dp)
                            .background(Color(0xDD202923), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            "Analyzing video… ${(progress * 100).toInt()}%",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.primary,
                            trackColor = colors.outlineVariant,
                        )
                    }
                }

                // Bottom status banner (no-person / framing / spoken cue)
                var bannerTitle: String? = null
                var bannerBody: String? = null
                if (snapshot.mode == "video") {
                    if (snapshot.analysisComplete) {
                        bannerTitle = "Analysis complete"
                        bannerBody = snapshot.statusMessage
                    } else if (snapshot.cueText.isNotBlank() && !snapshot.cueText.contains("No person", ignoreCase = true)) {
                        bannerBody = snapshot.cueText
                    }
                } else if (snapshot.framingText.contains("No person", ignoreCase = true)) {
                    bannerTitle = "No person detected"
                    bannerBody = "Turn sideways to the camera and step back."
                } else if (snapshot.cueText.isNotBlank() && !snapshot.fullBodyInView) {
                    bannerBody = snapshot.cueText
                } else if (snapshot.statusMessage.isNotBlank()) {
                    bannerBody = snapshot.statusMessage
                }
                if (bannerTitle == null && snapshot.mode == "video" && snapshot.analysisComplete) {
                    bannerTitle = "Analysis complete"
                    bannerBody = snapshot.statusMessage.ifBlank { "Review your reps above." }
                }
                if (bannerTitle != null || bannerBody != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .background(colors.surfaceContainerLowest, RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (bannerTitle != null) {
                            Text(bannerTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        }
                        if (bannerBody != null) {
                            Text(bannerBody, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Form status card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerLowest, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(4.dp, 32.dp).background(colors.primary, RoundedCornerShape(2.dp)))
                Spacer(Modifier.size(12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (snapshot.holdSeconds > 0) "${snapshot.holdSeconds.toInt()}s" else "${snapshot.repCount}",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text("reps", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .size(1.dp, 32.dp)
                        .background(colors.outlineVariant),
                )
                Column(modifier = Modifier.weight(1f)) {
                    val (formLabel, formSub) = formStatus(snapshot)
                    Text(
                        formLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                    )
                    Text(formSub, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onRecalibrate) { Text("Reset calibration") }
                TextButton(onClick = onBack) { Text("Back to trainer") }
            }

        }
    }
    if (showControls) {
        AlertDialog(
            onDismissRequest = { showControls = false },
            title = { Text("Session settings") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Coaching strictness", style = MaterialTheme.typography.titleMedium)
                    Strictness.entries.forEach { level ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onStrictnessChange(level) }) {
                            RadioButton(selected = level == strictness, onClick = { onStrictnessChange(level) })
                            Text(level.wire.replaceFirstChar { it.uppercase() })
                        }
                    }
                    Text("Input source", style = MaterialTheme.typography.titleMedium)
                    ModeSegmented(listOf("Camera" to (snapshot.mode == "camera"), "Video" to (snapshot.mode == "video")), { label ->
                        showControls = false
                        onModeChange(if (label == "Camera") WorkoutMode.CAMERA else WorkoutMode.VIDEO)
                    })
                    Text("Developer tools", style = MaterialTheme.typography.titleMedium)
                    Text("${snapshot.fps.toInt()} fps", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { showControls = false; onDiagnostics() }) { Text("View diagnostics") }
                    Row {
                        TextButton(onClick = { showControls = false; onModeChange(WorkoutMode.REPLAY) }) { Text("Replay demo") }
                        TextButton(onClick = { showControls = false; onModeChange(WorkoutMode.MOCK) }) { Text("Mock demo") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showControls = false }) { Text("Done") } },
        )
    }

}

private fun formStatus(snapshot: UiSnapshot): Pair<String, String> = when {
    snapshot.verdictText == "Correct" -> "Looking good" to "Keep your movement controlled."
    snapshot.verdictText == "Wrong" -> "Adjust your form" to (snapshot.cueText.ifBlank { "Check your form." })
    !snapshot.fullBodyInView -> "Get into position" to "Keep your whole body in view"
    else -> "Watching your movement" to "Feedback appears when tracking is confident"
}

@Composable
private fun ModeSegmented(
    modes: List<Pair<String, Boolean>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceContainer, RoundedCornerShape(10.dp))
            .padding(4.dp),
    ) {
        modes.forEach { (label, selected) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (selected) Modifier.background(colors.surfaceContainerLowest, RoundedCornerShape(8.dp))
                        else Modifier,
                    )
                    .clickable { onSelect(label) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = colors.onSurface,
                )
            }
        }
    }
}
