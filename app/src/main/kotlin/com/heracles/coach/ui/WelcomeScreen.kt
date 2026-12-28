package com.heracles.coach.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import com.heracles.coach.R
import androidx.compose.ui.unit.dp

@Composable
fun WelcomeScreen(onTrainer: () -> Unit, onSpotter: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize()) {
        WelcomeGradientBackground()
        Column(Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ascend_logo),
                    contentDescription = "Ascend logo",
                    modifier = Modifier.size(44.dp),
                )
                Text("Ascend", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, "Language settings") }
            }
            Spacer(Modifier.height(16.dp))
            Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d")), style = MaterialTheme.typography.labelLarge, color = colors.primary)
            Spacer(Modifier.height(12.dp))
            Text("A little stronger.\nEvery session.", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(12.dp))
            Text("Choose how you want to train today.", style = MaterialTheme.typography.bodyLarge, color = Color(0xFF2E3245))
            Spacer(Modifier.height(20.dp))
            TrainingAction("Trainer", "Move with confidence", "Use your camera or a video to get feedback on your form.", Icons.Outlined.FitnessCenter, true, onTrainer)
            Spacer(Modifier.height(16.dp))
            TrainingAction("Spotter", "Find your rhythm", "Hands-free rep counting, guided by your voice.", Icons.Outlined.GraphicEq, false, onSpotter)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Shield, null, Modifier.size(18.dp), tint = Color(0xFFC7D2FA))
                Text(androidx.compose.ui.res.stringResource(com.heracles.coach.R.string.privacy_notice), style = MaterialTheme.typography.bodySmall, color = Color(0xFFD8DCEB))
            }
            Spacer(Modifier.height(12.dp))
            Text(androidx.compose.ui.res.stringResource(com.heracles.coach.R.string.general_guidance_notice), style = MaterialTheme.typography.bodySmall, color = Color(0xFFB4BACF))
        }
    }
}

/** Soft white -> blue -> dark navy wave gradient matching the Welcome reference. */
@Composable
private fun WelcomeGradientBackground() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color(0xFFFAFBFF),
                0.16f to Color(0xFFE2EAFC),
                0.30f to Color(0xFF9FB7EC),
                0.46f to Color(0xFF242634),
                1.00f to Color(0xFF1A1C2A),
            ),
        )
        // Dark curved wave rising on the right, dipping on the left.
        val wave = Path().apply {
            moveTo(0f, h * 0.60f)
            cubicTo(w * 0.25f, h * 0.54f, w * 0.62f, h * 0.40f, w, h * 0.34f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = wave,
            brush = Brush.verticalGradient(
                0.0f to Color(0xFF2B2D3E),
                0.45f to Color(0xFF1E202D),
                1.0f to Color(0xFF191B27),
            ),
        )
        // Soft blue haze where the wave meets the light sky.
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFB9CBF7).copy(alpha = 0.45f),
                1.0f to Color(0xFFB9CBF7).copy(alpha = 0f),
            ),
            radius = w * 0.85f,
            center = androidx.compose.ui.geometry.Offset(w * 0.22f, h * 0.28f),
        )
        // Subtle diagonal lighter sheen near the bottom-right.
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFF4C4F6B).copy(alpha = 0.35f),
                1.0f to Color(0xFF4C4F6B).copy(alpha = 0f),
            ),
            radius = w * 0.75f,
            center = androidx.compose.ui.geometry.Offset(w * 0.95f, h * 0.92f),
        )
    }
}

@Composable
internal fun TrainingAction(title: String, eyebrow: String, description: String, icon: ImageVector, prominent: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val foreground = if (prominent) c.onPrimary else c.onSurface
    Card(onClick = onClick, shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = if (prominent) c.primary else c.surfaceContainerLowest)) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = if (prominent) c.onPrimary.copy(alpha = .14f) else c.secondaryContainer) {
                    Icon(icon, null, Modifier.padding(12.dp).size(26.dp), tint = foreground)
                }
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = foreground)
            }
            Spacer(Modifier.height(12.dp))
            Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = foreground.copy(alpha = .8f))
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = foreground)
            Spacer(Modifier.height(8.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = foreground.copy(alpha = .85f))
        }
    }
}
