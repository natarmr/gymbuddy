package com.heracles.coach.ui

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.camera.view.PreviewView
import com.heracles.coach.core.exercises.Strictness
import com.heracles.coach.data.pose.MockPoseSource
import com.heracles.coach.data.pose.ReplayPoseSource
import com.heracles.coach.data.settings.AppSettings

/** Phase 2 camera + pose + OpenGL overlay shell. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                CoachApp()
            }
        }
    }

    @Composable
    private fun CoachApp() {
        val context = LocalContext.current
        var settings by remember { mutableStateOf(AppSettings()) }
        var snapshot by remember { mutableStateOf(UiSnapshot()) }
        var cameraGranted by remember { mutableStateOf(false) }
        var diagnosticsText by remember { mutableStateOf<String?>(null) }
        var coordinator by remember { mutableStateOf<WorkoutCoordinator?>(null) }

        val previewView = remember { PreviewView(context) }
        val overlayView = remember { SkeletonOverlayView(context) }
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted -> cameraGranted = granted }

        LaunchedEffect(Unit) { permissionLauncher.launch(Manifest.permission.CAMERA) }

        DisposableEffect(settings) {
            val c = WorkoutCoordinator(context, settings) { snapshot = it }
            coordinator = c
            onDispose {
                c.close()
                coordinator = null
            }
        }

        LaunchedEffect(coordinator, cameraGranted) {
            val c = coordinator ?: return@LaunchedEffect
            if (cameraGranted) {
                c.startCamera(this@MainActivity, previewView, overlayView)
            } else {
                val replayJson = context.assets.open("fixtures/video1_knees.json")
                    .bufferedReader().use { it.readText() }
                c.startOffline(ReplayPoseSource.fromKneeJson(replayJson), WorkoutMode.REPLAY, overlayView)
            }
        }

        CameraScreen(
            snapshot = snapshot,
            strictness = settings.strictness,
            previewView = previewView,
            overlayView = overlayView,
            onRecalibrate = { coordinator?.recalibrate() },
            onModeChange = { mode ->
                when (mode) {
                    WorkoutMode.CAMERA -> if (cameraGranted) {
                        coordinator?.startCamera(this@MainActivity, previewView, overlayView)
                    }
                    WorkoutMode.REPLAY -> {
                        val replayJson = context.assets.open("fixtures/video1_knees.json")
                            .bufferedReader().use { it.readText() }
                        coordinator?.startOffline(ReplayPoseSource.fromKneeJson(replayJson), WorkoutMode.REPLAY, overlayView)
                    }
                    WorkoutMode.MOCK -> coordinator?.startOffline(MockPoseSource(), WorkoutMode.MOCK, overlayView)
                }
            },
            onStrictnessChange = { level -> settings = settings.copy(strictness = level) },
            onDiagnostics = { diagnosticsText = coordinator?.diagnosticJson() ?: "No diagnostics yet" },
            modifier = Modifier.fillMaxSize(),
        )

        diagnosticsText?.let { text ->
            AlertDialog(
                onDismissRequest = { diagnosticsText = null },
                title = { Text("Diagnostics (redacted)") },
                text = { Text(text) },
                confirmButton = { TextButton(onClick = { diagnosticsText = null }) { Text("Close") } },
            )
        }
    }
}
