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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.heracles.coach.R
import com.heracles.coach.core.exercises.Strictness
import com.heracles.coach.core.model.RepPhase

/** Camera session screen matching the reference mockup (Main@2x.png). */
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
    onExerciseChange: (String) -> Unit,
    onDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxSize(), color = colors.surface) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            // Header: back, title, fps + diagnostics pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(
                    "Record form",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .clickable(onClick = onDiagnostics)
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(999.dp))
                        .background(colors.surface, RoundedCornerShape(999.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        "${snapshot.fps.toInt()} fps · Diagnostics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Segmented mode control
            ModeSegmented(
                modes = listOf(
                    "Camera" to (snapshot.mode == "camera"),
                    "Video" to (snapshot.mode == "video"),
                    "Replay" to (snapshot.mode == "replay"),
                    "Mock" to (snapshot.mode == "mock"),
                ),
                onSelect = { label ->
                    onModeChange(
                        when (label) {
                            "Camera" -> WorkoutMode.CAMERA
                            "Video" -> WorkoutMode.VIDEO
                            "Replay" -> WorkoutMode.REPLAY
                            else -> WorkoutMode.MOCK
                        }
                    )
                },
            )

            Spacer(Modifier.height(16.dp))

            // Dark preview card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1D1B2E)),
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
                        "Camera preview",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (snapshot.phase == RepPhase.PAUSED) "Paused" else "Live",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            if (snapshot.isFrontCamera) "Front" else "Back",
                            color = Color(0xFFB3A8E0),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clickable(onClick = onFlipCamera),
                        )
                    }
                }

                // Dashed body guide (hidden while showing a decoded video frame)
                if (snapshot.mode != "video" || snapshot.videoFrame == null) {
                    val guideColor = if (snapshot.fullBodyInView) Color(0xFF4CAF50) else Color(0xFFB3A8E0)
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
                        "Stand side-on,\nfull body in frame",
                        color = Color(0xFFE8E0EB),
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
                            .background(Color(0xCC1D1B2E), RoundedCornerShape(12.dp))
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
                            .background(Color.White, RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (bannerTitle != null) {
                            Text(bannerTitle, style = MaterialTheme.typography.titleMedium, color = Color(0xFF1D1B1E))
                        }
                        if (bannerBody != null) {
                            Text(bannerBody, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4A454E))
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Form status card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerLow, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${snapshot.repCount}", style = MaterialTheme.typography.displayLarge)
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
                        "Form: $formLabel",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                    )
                    Text(formSub, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Exercise selector (all basic workouts; validated vs experimental shown)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val exercises = listOf("squat", "bicep-curl", "push-up", "overhead-press", "plank")
                exercises.forEach { name ->
                    val selected = name == snapshot.exercise
                    val short = when (name) {
                        "bicep-curl" -> "Curl"
                        "push-up" -> "Push-up"
                        "overhead-press" -> "Press"
                        else -> name.replaceFirstChar { it.uppercase() }
                    }
                    Text(
                        short,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                        modifier = Modifier
                            .then(
                                if (selected) Modifier.background(colors.primary, RoundedCornerShape(999.dp))
                                else Modifier
                                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(999.dp))
                                    .background(colors.surface, RoundedCornerShape(999.dp)),
                            )
                            .clickable { onExerciseChange(name) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Strictness pills
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Strictness", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                for (level in Strictness.entries) {
                    val selected = level == strictness
                    Row(
                        modifier = Modifier
                            .clickable { onStrictnessChange(level) }
                            .then(
                                if (selected) Modifier.background(colors.primary, RoundedCornerShape(999.dp))
                                else Modifier
                                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(999.dp))
                                    .background(colors.surface, RoundedCornerShape(999.dp)),
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            level.wire.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (selected) colors.onPrimary else colors.onSurface,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "Recalibrate",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    modifier = Modifier.clickable(onClick = onRecalibrate),
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.privacy_notice) + "\n" +
                    stringResource(R.string.general_guidance_notice),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formStatus(snapshot: UiSnapshot): Pair<String, String> = when {
    snapshot.verdictText == "Correct" -> "Correct" to "Depth and tempo in range."
    snapshot.verdictText == "Wrong" -> "Wrong" to (snapshot.cueText.ifBlank { "Check your form." })
    !snapshot.fullBodyInView -> "waiting" to "Confidence too low to judge"
    else -> "waiting" to "Confidence too low to judge"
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
            .background(colors.surfaceContainer, RoundedCornerShape(999.dp))
            .padding(4.dp),
    ) {
        modes.forEach { (label, selected) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (selected) Modifier.background(Color.White, RoundedCornerShape(999.dp))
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
