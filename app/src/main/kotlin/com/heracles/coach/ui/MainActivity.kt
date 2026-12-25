package com.heracles.coach.ui

import android.Manifest
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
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
import com.heracles.coach.data.settings.EncryptedPrefsStore
import com.heracles.coach.data.settings.SettingsRepository

/** ApexForm-styled Trainer Home + camera workout flow. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApexFormTheme {
                CoachApp()
            }
        }
    }

    @Composable
    private fun CoachApp() {
        val context = LocalContext.current
        val settingsRepository = remember(context) {
            SettingsRepository(EncryptedPrefsStore(context))
        }
        var settings by remember { mutableStateOf(settingsRepository.load()) }
        var snapshot by remember { mutableStateOf(UiSnapshot()) }
        var inSettings by remember { mutableStateOf(false) }
        var cameraGranted by remember { mutableStateOf(false) }
        var activeTab by remember { mutableStateOf(HomeTab.TRAINER) }
        var inWorkout by remember { mutableStateOf(false) }
        var statusText by remember { mutableStateOf<String?>(null) }
        var selectedVideoName by remember { mutableStateOf<String?>(null) }
        var diagnosticsText by remember { mutableStateOf<String?>(null) }
        var coordinator by remember { mutableStateOf<WorkoutCoordinator?>(null) }

        val previewView = remember { PreviewView(context) }
        val overlayView = remember { SkeletonOverlayView(context) }
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            cameraGranted = granted
            if (granted) inWorkout = true
            else statusText = "Camera permission denied — using local replay."
        }
        val pickVideoLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            if (uri != null) {
                selectedVideoName = runCatching {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val idx = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
                        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else "Selected video"
                    }
                }.getOrNull() ?: "Selected video"
                inWorkout = true
                statusText = "Selected: $selectedVideoName — analyzing on-device."
                coordinator?.startVideo(uri, overlayView)
            }
        }

        fun replayJson(): String = context.assets.open("fixtures/video1_knees.json")
            .bufferedReader().use { it.readText() }

        DisposableEffect(settings) {
            val c = WorkoutCoordinator(context, settings) { snapshot = it }
            coordinator = c
            onDispose {
                c.close()
                coordinator = null
            }
        }

        LaunchedEffect(coordinator, inWorkout, cameraGranted) {
            val c = coordinator ?: return@LaunchedEffect
            if (inWorkout) {
                if (cameraGranted) {
                    c.startCamera(this@MainActivity, previewView, overlayView)
                } else {
                    c.startOffline(ReplayPoseSource.fromKneeJson(replayJson()), WorkoutMode.REPLAY, overlayView)
                }
            } else {
                c.stop()
            }
        }

        if (inWorkout) {
            CameraScreen(
                snapshot = snapshot,
                strictness = settings.strictness,
                previewView = previewView,
                overlayView = overlayView,
                onBack = { inWorkout = false },
                onFlipCamera = { coordinator?.flipCamera() },
                onRecalibrate = { coordinator?.recalibrate() },
                onModeChange = { mode ->
                    when (mode) {
                        WorkoutMode.CAMERA -> if (cameraGranted) {
                            coordinator?.startCamera(this@MainActivity, previewView, overlayView)
                        } else {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                        WorkoutMode.VIDEO -> pickVideoLauncher.launch("video/*")
                        WorkoutMode.REPLAY -> coordinator?.startOffline(
                            ReplayPoseSource.fromKneeJson(replayJson()), WorkoutMode.REPLAY, overlayView,
                        )
                        WorkoutMode.MOCK -> coordinator?.startOffline(MockPoseSource(), WorkoutMode.MOCK, overlayView)
                    }
                },
                onStrictnessChange = { level -> settings = settings.copy(strictness = level) },
                onDiagnostics = { diagnosticsText = coordinator?.diagnosticJson() ?: "No diagnostics yet" },
                modifier = Modifier.fillMaxSize(),
            )
        } else if (inSettings) {
            SettingsScreen(
                repository = settingsRepository,
                onBack = {
                    inSettings = false
                    settings = settingsRepository.load()
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            when (activeTab) {
                HomeTab.TRAINER -> TrainerHomeScreen(
                    activeTab = activeTab,
                    statusText = statusText,
                    onTabChange = { activeTab = it },
                    onUploadTap = { pickVideoLauncher.launch("video/*") },
                    onRecordTap = {
                        if (cameraGranted) inWorkout = true
                        else permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onClearStatus = { statusText = null; selectedVideoName = null },
                    modifier = Modifier.fillMaxSize(),
                )
                HomeTab.PROGRESS -> ProgressScreen(
                    snapshot = snapshot,
                    onTabChange = { activeTab = it },
                    onDiagnostics = { diagnosticsText = coordinator?.diagnosticJson() ?: "No diagnostics yet" },
                    onOpenSettings = { inSettings = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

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
