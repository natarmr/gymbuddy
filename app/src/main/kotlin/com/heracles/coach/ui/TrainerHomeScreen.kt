package com.heracles.coach.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ShowChart

enum class HomeTab { TRAINER, PROGRESS }

@Composable
fun TrainerHomeScreen(activeTab: HomeTab, statusText: String?, exerciseName: String? = null, onChangeWorkout: () -> Unit = {}, onTabChange: (HomeTab) -> Unit, onUploadTap: () -> Unit, onRecordTap: () -> Unit, onClearStatus: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    SoftLightSurface(modifier) {
    Scaffold(containerColor = Color.Transparent, bottomBar = { BottomNavBar(activeTab, onTabChange) }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onChangeWorkout) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Choose workout") }
                Text("Trainer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
            Text("Train your form", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(20.dp))
            Surface(shape = RoundedCornerShape(16.dp), color = c.surfaceContainerLowest, border = BorderStroke(1.dp, c.outlineVariant)) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                        Text("Current workout", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                        Text(exerciseName ?: "Choose a workout", style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(onClick = onChangeWorkout) { Text("Change") }
                }
            }
            Spacer(Modifier.height(24.dp))
            TrainingAction("Start camera", "Live coaching", "Keep your full body in view for feedback on each rep", Icons.Outlined.PhotoCamera, true, onRecordTap)
            Spacer(Modifier.height(12.dp))
            OutlinedCard(onClick = onUploadTap, shape = RoundedCornerShape(16.dp), colors = CardDefaults.outlinedCardColors(containerColor = c.surfaceContainerLowest)) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Icon(Icons.Outlined.Upload, null, tint = c.onSurfaceVariant)
                    Column(Modifier.weight(1f)) {
                        Text("Use a recorded video", style = MaterialTheme.typography.titleMedium)
                        Text("Choose a video from your device", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
                }
            }
            if (statusText != null) {
                Spacer(Modifier.height(16.dp))
                Surface(shape = RoundedCornerShape(16.dp), color = c.surfaceContainerLowest, border = BorderStroke(1.dp, c.outlineVariant)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(statusText, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onClearStatus) { Text("Dismiss") }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Set up your camera", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("Place your phone on a steady surface, step back, and make sure your whole body is visible.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
    }
}

}

@Composable
fun BottomNavBar(activeTab: HomeTab, onTabChange: (HomeTab) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier, containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 0.dp) {
        NavigationBarItem(selected = activeTab == HomeTab.TRAINER, onClick = { onTabChange(HomeTab.TRAINER) }, icon = { Icon(Icons.Outlined.FitnessCenter, null) }, label = { Text("Trainer") })
        NavigationBarItem(selected = activeTab == HomeTab.PROGRESS, onClick = { onTabChange(HomeTab.PROGRESS) }, icon = { Icon(Icons.AutoMirrored.Outlined.ShowChart, null) }, label = { Text("Progress") })
    }
}
