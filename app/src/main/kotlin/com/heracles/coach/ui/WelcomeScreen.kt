package com.heracles.coach.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.heracles.coach.R

@Composable
fun WelcomeScreen(onTrainer: () -> Unit, onSpotter: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    SoftLightSurface(modifier) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val heroHeight = (maxHeight * .47f).coerceIn(240.dp, 370.dp)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ascend_logo), "Ascend logo", Modifier.size(44.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Ascend", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onSettings) { Icon(Icons.Outlined.Tune, "Language and voice settings") }
                }
                Column(Modifier.fillMaxWidth().heightIn(min = heroHeight).padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Image(painterResource(R.drawable.ascend_logo), null, Modifier.size(124.dp))
                    Spacer(Modifier.height(20.dp))
                    Text("A LITTLE STRONGER, EVERY SESSION", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text("Find your rhythm.", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text("Two ways to train.\nOne space to make progress.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                HomeEntry("Trainer", "Form coaching with camera and video", Icons.Outlined.PhotoCamera, onTrainer)
                HomeEntry("Spotter", "Voice-led rep counting", Icons.Outlined.GraphicEq, onSpotter)
                Text("Choose your coach. Bring your own pace.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HomeEntry(title: String, description: String, icon: ImageVector, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = .8f)), border = BorderStroke(1.dp, Color.White)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 92.dp).padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = c.secondaryContainer) {
                Icon(icon, null, Modifier.padding(12.dp).size(22.dp), tint = c.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(description, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = c.primary)
        }
    }
}

@Composable
internal fun TrainingAction(title: String, eyebrow: String, description: String, icon: ImageVector, prominent: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = if (prominent) c.primary else Color.White.copy(alpha = .8f))) {
        val ink = if (prominent) c.onPrimary else c.onSurface
        Row(Modifier.fillMaxWidth().padding(22.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(28.dp), tint = ink)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(eyebrow, style = MaterialTheme.typography.labelSmall, color = ink)
                Text(title, style = MaterialTheme.typography.titleLarge, color = ink)
                Text(description, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = .85f))
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = ink)
        }
    }
}
