package com.heracles.coach.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Full structural redesign:
 *  - Top app bar with leaf logo + Wordmark + Settings pill
 *  - Hero centered (kicker + headline 48sp + subtitle)
 *  - TWO-COLUMN mode cards (side-by-side athletic blocks) instead of stacked list
 *  - Bottom micro-footer (privacy + guidance)
 *  Keeps only layout/structure changes — no logic touched.
 */
@Composable
fun WelcomeScreen(onTrainer: () -> Unit, onSpotter: () -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        // Athletic blocks are structural; gradient is now a light dome behind hero">
        WelcomeGradientBackground()
        Column(Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp)) {
            // Top bar: logo + wordmark + settings
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(Color(0xFF121E2A), RoundedCornerShape(14.dp)).clickable(onClick = {}), contentAlignment = Alignment.Center) {
                    Text("A", style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("ASCEND", style = MaterialTheme.typography.labelMedium, color = Color(0xFF0F172A))
                    Text("TRAIN DIFFERENT", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                }
                Surface(shape = RoundedCornerShape(999.dp), color = Color.White.copy(alpha = .7f)) {
                    IconButton(onClick = onSettings, modifier = Modifier.size(44.dp)) { Icon(Icons.Outlined.Settings, "Language settings", tint = Color(0xFF0F172A)) }
                }
            }

            Spacer(Modifier.height(28.dp))
            Text("A LITTLE STRONGER, EVERY SESSION", style = MaterialTheme.typography.labelMedium, color = Color(0xFFE85D04))
            Spacer(Modifier.height(8.dp))
            Text("Bring your\nown pace.", style = MaterialTheme.typography.headlineMedium.copy(fontSize = androidx.compose.ui.unit.TextUnit(48f, androidx.compose.ui.unit.TextUnitType.Sp), lineHeight = androidx.compose.ui.unit.TextUnit(52f, androidx.compose.ui.unit.TextUnitType.Sp)), color = Color(0xFF0F172A))
            Spacer(Modifier.height(8.dp))
            Text("Two ways to train. One space to make progress.", style = MaterialTheme.typography.bodyLarge, color = Color(0xFF334155))

            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                ModeCard(
                    title = "Trainer", kicker = "FORM COACH", desc = "Camera + video feedback", icon = Icons.Outlined.FitnessCenter,
                    background = Color(0xFFE85D04), textColor = Color.White, modifier = Modifier.weight(1f), onClick = onTrainer
                )
                ModeCard(
                    title = "Spotter", kicker = "VOICE COUNT", desc = "Hands-free reps", icon = Icons.Outlined.GraphicEq,
                    background = Color(0xFF0F172A), textColor = Color.White, modifier = Modifier.weight(1f), onClick = onSpotter
                )
            }

            Spacer(Modifier.height(24.dp))
            // micro footer
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Shield, null, Modifier.size(16.dp), tint = Color.White)
                    Text(androidx.compose.ui.res.stringResource(com.heracles.coach.R.string.privacy_notice), style = MaterialTheme.typography.bodySmall, color = Color.White)
                }
                Spacer(Modifier.height(6.dp))
                Text(androidx.compose.ui.res.stringResource(com.heracles.coach.R.string.general_guidance_notice), style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun TrainingAction(title: String, eyebrow: String, description: String, icon: ImageVector, prominent: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = if (prominent) c.primary else Color.White.copy(alpha = .92f))) {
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

@Composable
private fun ModeCard(title: String, kicker: String, desc: String, icon: ImageVector, background: Color, textColor: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .height(220.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(20.dp),
    ) {
        Surface(shape = CircleShape, color = Color.White.copy(alpha = .2f)) {
            Icon(icon, null, Modifier.padding(10.dp).size(24.dp), tint = textColor)
        }
        Spacer(Modifier.weight(1f))
        Text(kicker, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = .75f))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = textColor)
        Text(desc, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = .88f))
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("START", style = MaterialTheme.typography.labelMedium, color = textColor)
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = textColor)
        }
    }
}

@Composable
private fun WelcomeGradientBackground() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color(0xFFFFFCF7),
                0.18f to Color(0xFFFFE8D9),
                0.38f to Color(0xFFFB923C),
                0.62f to Color(0xFF7C2D12),
                1.00f to Color(0xFF1A1005),
            ),
        )
        val wave = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(w * 0.22f, h * 0.57f, w * 0.60f, h * 0.44f, w, h * 0.40f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = wave,
            brush = Brush.verticalGradient(
                0.0f to Color(0xFF9A3412),
                0.45f to Color(0xFF431407),
                1.0f to Color(0xFF140806),
            ),
        )
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFED7AA).copy(alpha = 0.55f),
                1.0f to Color(0xFFFED7AA).copy(alpha = 0f),
            ),
            radius = w * 0.85f,
            center = androidx.compose.ui.geometry.Offset(w * 0.2f, h * 0.30f),
        )
    }
}
