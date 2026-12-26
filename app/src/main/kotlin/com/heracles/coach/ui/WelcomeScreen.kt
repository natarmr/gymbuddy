package com.heracles.coach.ui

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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@Composable
fun WelcomeScreen(onTrainer: () -> Unit, onSpotter: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.fillMaxSize(), color = colors.surface) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp)) // Reserved for the future app logo.
                Text("Ascend", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, "Language settings") }
            }
            Spacer(Modifier.height(40.dp))
            Text(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d")), style = MaterialTheme.typography.labelLarge, color = colors.primary)
            Spacer(Modifier.height(12.dp))
            Text("A little stronger.\nEvery session.", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(12.dp))
            Text("Choose how you want to train today.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(32.dp))
            TrainingAction("Trainer", "Move with confidence", "Use your camera or a video to get feedback on your form.", Icons.Outlined.FitnessCenter, true, onTrainer)
            Spacer(Modifier.height(16.dp))
            TrainingAction("Spotter", "Find your rhythm", "Hands-free rep counting, guided by your voice.", Icons.Outlined.GraphicEq, false, onSpotter)
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Shield, null, Modifier.size(18.dp), tint = colors.primary)
                Text(androidx.compose.ui.res.stringResource(com.heracles.coach.R.string.privacy_notice), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            Text(androidx.compose.ui.res.stringResource(com.heracles.coach.R.string.general_guidance_notice), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun TrainingAction(title: String, eyebrow: String, description: String, icon: ImageVector, prominent: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val foreground = if (prominent) c.onPrimary else c.onSurface
    Card(onClick = onClick, shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = if (prominent) c.primary else c.surfaceContainerLowest)) {
        Column(Modifier.fillMaxWidth().padding(24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = if (prominent) c.onPrimary.copy(alpha = .14f) else c.secondaryContainer) {
                    Icon(icon, null, Modifier.padding(12.dp).size(26.dp), tint = foreground)
                }
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = foreground)
            }
            Spacer(Modifier.height(24.dp))
            Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = foreground.copy(alpha = .8f))
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = foreground)
            Spacer(Modifier.height(8.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = foreground.copy(alpha = .85f))
        }
    }
}
