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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heracles.coach.R

@Composable
fun ProgressScreen(
    snapshot: UiSnapshot,
    onTabChange: (HomeTab) -> Unit,
    onDiagnostics: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDetails by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.fillMaxSize().background(colors.surface)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = 96.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 24.dp),
        ) {
            Text("Progress", style = MaterialTheme.typography.displaySmall, color = colors.onSurface)
            Text(
                "Your latest Trainer session",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            Column(
                Modifier.fillMaxWidth().background(colors.surfaceContainerLow, RoundedCornerShape(16.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Reps completed", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Text("${snapshot.repCount}", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 48.sp, lineHeight = 52.sp, fontFeatureSettings = "tnum"), color = colors.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { showDetails = !showDetails }) {
                Text(if (showDetails) "Hide session details" else "Show session details")
            }
            AnimatedVisibility(visible = showDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Current phase", snapshot.phase.wire)
                    StatCard("Pose latency p95", "${snapshot.poseP95Ms.toInt()} ms")
                    StatCard("Dropped frames", "${snapshot.droppedFrames}")
                    StatCard("Delegate / resolution", "${snapshot.delegate} · ${snapshot.resolution}")
                    TextButton(onClick = onDiagnostics) { Text("View diagnostics") }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                Text("Coaching settings")
            }
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.privacy_notice) + "\n" +
                    stringResource(R.string.general_guidance_notice),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        BottomNavBar(
            activeTab = HomeTab.PROGRESS,
            onTabChange = onTabChange,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }
}

@Composable
private fun StatCard(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
    }
}
