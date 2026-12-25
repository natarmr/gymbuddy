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

private sealed interface ActiveWorkout {
    data object None : ActiveWorkout
    data object Camera : ActiveWorkout
    data class Video(val uri: Uri) : ActiveWorkout
    data object Replay : ActiveWorkout
    data object Mock : ActiveWorkout
}

/** Ascend — Trainer Home + camera / video / replay / mock workout flow. */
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
        var activeWorkout by remember { mutableStateOf<ActiveWorkout>(ActiveWorkout.None) }
        var analysisInProgress by remember { mutableStateOf(false) }
        var confirmExit by remember { mutableStateOf(false) }
        var statusText by remember { mutableStateOf<String?>(null) }
        var diagnosticsText by remember { mutableStateOf<String?>(null) }
        var coordinator by remember { mutableStateOf<WorkoutCoordinator?>(null) }

        val previewView = remember { PreviewView(context) }
        val overlayView = remember { SkeletonOverlayView(context) }
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            cameraGranted = granted
            if (granted) activeWorkout = ActiveWorkout.Camera
            else statusText = "Camera permission denied — using local replay."
        }
        val pickVideoLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            if (uri != null) {
                val name = runCatching {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val idx = cursor.getColumnIndex(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
                        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else "Selected video"
                    }
                }.getOrNull() ?: "Selected video"
                statusText = "Selected: $name — analyzing on-device."
                activeWorkout = ActiveWorkout.Video(uri)
            }
        }

        fun replayJson(): String = context.assets.open("fixtures/video1_knees.json")
            .bufferedReader().use { it.readText() }

        DisposableEffect(settings) {
            val c = WorkoutCoordinator(
                context = context,
                settings = settings,
                onUi = { snapshot = it },
                onAnalysisState = { analysisInProgress = it },
            )
            coordinator = c
            onDispose {
                c.close()
                coordinator = null
            }
        }

        LaunchedEffect(coordinator, activeWorkout) {
            val c = coordinator ?: return@LaunchedEffect
            when (val source = activeWorkout) {
                ActiveWorkout.None -> c.stop()
                ActiveWorkout.Camera -> c.startCamera(this@MainActivity, previewView, overlayView)
                is ActiveWorkout.Video -> c.startVideo(source.uri, overlayView)
                ActiveWorkout.Replay -> c.startOffline(
                    ReplayPoseSource.fromKneeJson(replayJson()), WorkoutMode.REPLAY, overlayView,
                )
                ActiveWorkout.Mock -> c.startOffline(MockPoseSource(), WorkoutMode.MOCK, overlayView)
            }
        }

        if (activeWorkout != ActiveWorkout.None) {
            CameraScreen(
                snapshot = snapshot,
                strictness = settings.strictness,
                previewView = previewView,
                overlayView = overlayView,
                onBack = {
                    if (analysisInProgress && activeWorkout is ActiveWorkout.Video) {
                        confirmExit = true
                    } else {
                        activeWorkout = ActiveWorkout.None
                    }
                },
                onFlipCamera = { coordinator?.flipCamera() },
                onRecalibrate = { coordinator?.recalibrate() },
                onModeChange = { mode ->
                    if (analysisInProgress && activeWorkout is ActiveWorkout.Video && mode != WorkoutMode.VIDEO) {
                        confirmExit = true
                    } else {
                        activeWorkout = when (mode) {
                            WorkoutMode.CAMERA -> if (cameraGranted) ActiveWorkout.Camera else {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                                ActiveWorkout.None
                            }
                            WorkoutMode.VIDEO -> ActiveWorkout.Replay // placeholder; picker launched below
                            WorkoutMode.REPLAY -> ActiveWorkout.Replay
                            WorkoutMode.MOCK -> ActiveWorkout.Mock
                        }
                        if (mode == WorkoutMode.VIDEO) pickVideoLauncher.launch("video/*")
                    }
                },
                onStrictnessChange = { level -> settings = settings.copy(strictness = level) },
                onExerciseChange = { name -> settings = settings.copy(exercise = name) },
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
                        if (cameraGranted) activeWorkout = ActiveWorkout.Camera
                        else permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onClearStatus = { statusText = null },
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

        if (confirmExit) {
            AlertDialog(
                onDismissRequest = { confirmExit = false },
                title = { Text("Cancel video analysis?") },
                text = { Text("Analysis is in progress. Leaving now will discard this run.") },
                confirmButton = {
                    TextButton(onClick = {
                        confirmExit = false
                        activeWorkout = ActiveWorkout.None
                        statusText = "Video analysis cancelled."
                    }) { Text("Leave") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmExit = false }) { Text("Keep analyzing") }
                },
            )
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
