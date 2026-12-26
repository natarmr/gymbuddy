package com.heracles.coach.ui

import android.Manifest
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import com.heracles.coach.core.exercises.defaultRegistry
import com.heracles.coach.core.exercises.Strictness
import com.heracles.coach.data.pose.MockPoseSource
import com.heracles.coach.data.pose.ReplayPoseSource
import com.heracles.coach.data.settings.EncryptedPrefsStore
import com.heracles.coach.data.settings.SettingsRepository
import com.heracles.coach.data.spotter.SpotterCoordinator
import com.heracles.coach.data.spotter.SpotterSnapshot
import com.heracles.coach.data.spotter.SpotterStore
import java.io.File

private sealed interface AppScreen {
    data object Welcome : AppScreen
    data object Spotter : AppScreen
    data object SpotterLog : AppScreen
    data object ExerciseGrid : AppScreen
    data object WorkoutOptions : AppScreen
    data object Camera : AppScreen
    data object Progress : AppScreen
    data object Settings : AppScreen
    data object LanguageSettings : AppScreen
}

private sealed interface ActiveWorkout {
    data object None : ActiveWorkout
    data object Camera : ActiveWorkout
    data class Video(val uri: Uri) : ActiveWorkout
    data object Replay : ActiveWorkout
    data object Mock : ActiveWorkout
}

/** Ascend — Welcome → Trainer (16 workouts → Record/Camera) or Spotter. */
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
        var screen by remember { mutableStateOf<AppScreen>(AppScreen.Welcome) }
        var snapshot by remember { mutableStateOf(UiSnapshot()) }
        var cameraGranted by remember { mutableStateOf(false) }
        var micGranted by remember { mutableStateOf(false) }
        var activeWorkout by remember { mutableStateOf<ActiveWorkout>(ActiveWorkout.None) }
        var analysisInProgress by remember { mutableStateOf(false) }
        var confirmExit by remember { mutableStateOf(false) }
        var statusText by remember { mutableStateOf<String?>(null) }
        var diagnosticsText by remember { mutableStateOf<String?>(null) }
        var coordinator by remember { mutableStateOf<WorkoutCoordinator?>(null) }
        var spotterSnapshot by remember { mutableStateOf(SpotterSnapshot()) }
        var spotterCoordinator by remember { mutableStateOf<SpotterCoordinator?>(null) }

        DisposableEffect(settings) {
            val sc = SpotterCoordinator(context, settings) { spotterSnapshot = it }
            spotterCoordinator = sc
            onDispose {
                sc.close()
                spotterCoordinator = null
            }
        }
        DisposableEffect(screen, spotterCoordinator) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (screen == AppScreen.Spotter) {
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) spotterCoordinator?.pause()
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_START && micGranted) spotterCoordinator?.resume()
                }
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
        val micPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            micGranted = granted
            if (granted) spotterCoordinator?.start()
            else statusText = "Microphone permission needed for Spotter voice commands."
        }

        val previewView = remember { PreviewView(context) }
        val overlayView = remember { SkeletonOverlayView(context) }

        // System back gesture walks the app's screen stack instead of exiting.
        DisposableEffect(screen, analysisInProgress, activeWorkout, diagnosticsText, confirmExit) {
            val callback = object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        confirmExit -> confirmExit = false
                        diagnosticsText != null -> diagnosticsText = null
                        screen == AppScreen.SpotterLog -> {
                            if (micGranted) spotterCoordinator?.resume()
                            screen = AppScreen.Spotter
                        }
                        screen == AppScreen.LanguageSettings -> {
                            settings = settingsRepository.load()
                            screen = AppScreen.Welcome
                        }
                        analysisInProgress && activeWorkout is ActiveWorkout.Video -> confirmExit = true
                        screen != AppScreen.Welcome -> {
                            activeWorkout = ActiveWorkout.None
                            if (screen == AppScreen.Spotter) spotterCoordinator?.pause()
                            screen = when (screen) {
                                AppScreen.Spotter, AppScreen.ExerciseGrid -> AppScreen.Welcome
                                AppScreen.WorkoutOptions, AppScreen.Progress, AppScreen.Settings -> AppScreen.ExerciseGrid
                                AppScreen.Camera -> AppScreen.WorkoutOptions
                                AppScreen.SpotterLog -> AppScreen.Spotter
                                AppScreen.LanguageSettings -> AppScreen.Welcome
                                AppScreen.Welcome -> AppScreen.Welcome
                            }
                        }
                        else -> {
                            // At Welcome, let the system exit the activity.
                            isEnabled = false
                            this@MainActivity.onBackPressedDispatcher.onBackPressed()
                        }
                    }
                }
            }
            this@MainActivity.onBackPressedDispatcher.addCallback(callback)
            onDispose { callback.remove() }
        }
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            cameraGranted = granted
            if (granted) {
                screen = AppScreen.Camera
                activeWorkout = ActiveWorkout.Camera
            } else {
                statusText = "Camera permission denied — use a recorded video."
            }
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
                screen = AppScreen.Camera
                activeWorkout = ActiveWorkout.Video(uri)
            }
        }

        fun replayJson(): String = context.assets.open("fixtures/video1_knees.json")
            .bufferedReader().use { it.readText() }

        fun leaveWorkout(destination: AppScreen) {
            activeWorkout = ActiveWorkout.None
            screen = destination
        }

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

        Crossfade(targetState = screen, animationSpec = tween(220), label = "screen") { destination ->
            when (destination) {
                AppScreen.Welcome -> WelcomeScreen(
                    onTrainer = { screen = AppScreen.ExerciseGrid },
                    onSpotter = {
                        screen = AppScreen.Spotter
                        if (micGranted) spotterCoordinator?.resume()
                    },
                    onSettings = { screen = AppScreen.LanguageSettings },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.LanguageSettings -> LanguageSettingsScreen(
                    repository = settingsRepository,
                    onBack = {
                        settings = settingsRepository.load()
                        screen = AppScreen.Welcome
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.Spotter -> SpotterScreen(
                    snapshot = spotterSnapshot,
                    onStart = {
                        if (!micGranted) micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        else spotterCoordinator?.start()
                    },
                    onGo = { spotterCoordinator?.startSetManually() },
                    onStop = { spotterCoordinator?.stopSetManually() },
                    onPause = { spotterCoordinator?.pauseSession() },
                    onResume = { spotterCoordinator?.resumeSession() },
                    onFinish = { spotterCoordinator?.finishWorkout() },
                    onShowLog = {
                        spotterCoordinator?.pause()
                        screen = AppScreen.SpotterLog
                    },
                    onBack = {
                        spotterCoordinator?.pause()
                        screen = AppScreen.Welcome
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.SpotterLog -> SpotterLogScreen(
                    records = SpotterStore(File(context.filesDir, "spotter")).readAll(),
                    onBack = {
                        if (micGranted) spotterCoordinator?.resume()
                        screen = AppScreen.Spotter
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.ExerciseGrid -> ExerciseGridScreen(
                    exercises = defaultRegistry.list(),
                    selectedExercise = settings.exercise,
                    onSelect = { name ->
                        settings = settingsRepository.load().copy(exercise = name)
                        settingsRepository.save(settings)
                        screen = AppScreen.WorkoutOptions
                    },
                    onBack = { screen = AppScreen.Welcome },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.WorkoutOptions -> TrainerHomeScreen(
                    activeTab = HomeTab.TRAINER,
                    statusText = statusText,
                    exerciseName = defaultRegistry.select(settings.exercise).displayName(),
                    onChangeWorkout = { screen = AppScreen.ExerciseGrid },
                    onTabChange = { tab ->
                        if (tab == HomeTab.PROGRESS) screen = AppScreen.Progress
                    },
                    onUploadTap = { pickVideoLauncher.launch("video/*") },
                    onRecordTap = {
                        if (cameraGranted) {
                            screen = AppScreen.Camera
                            activeWorkout = ActiveWorkout.Camera
                        } else {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onClearStatus = { statusText = null },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.Camera -> CameraScreen(
                    snapshot = snapshot,
                    strictness = settings.strictness,
                    previewView = previewView,
                    overlayView = overlayView,
                    onBack = {
                        if (analysisInProgress && activeWorkout is ActiveWorkout.Video) {
                            confirmExit = true
                        } else {
                            leaveWorkout(AppScreen.WorkoutOptions)
                        }
                    },
                    onFlipCamera = { coordinator?.flipCamera() },
                    onRecalibrate = { coordinator?.recalibrate() },
                    onModeChange = { mode ->
                        if (analysisInProgress && activeWorkout is ActiveWorkout.Video && mode != WorkoutMode.VIDEO) {
                            confirmExit = true
                        } else {
                            when (mode) {
                                WorkoutMode.CAMERA -> if (cameraGranted) {
                                    activeWorkout = ActiveWorkout.Camera
                                } else {
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                                WorkoutMode.VIDEO -> pickVideoLauncher.launch("video/*")
                                WorkoutMode.REPLAY -> activeWorkout = ActiveWorkout.Replay
                                WorkoutMode.MOCK -> activeWorkout = ActiveWorkout.Mock
                            }
                        }
                    },
                    onStrictnessChange = { level ->
                        settings = settings.copy(strictness = level)
                        settingsRepository.save(settings)
                    },
                    onDiagnostics = { diagnosticsText = coordinator?.diagnosticJson() ?: "No diagnostics yet" },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.Progress -> ProgressScreen(
                    snapshot = snapshot,
                    onTabChange = { tab ->
                        if (tab == HomeTab.TRAINER) screen = AppScreen.WorkoutOptions
                    },
                    onDiagnostics = { diagnosticsText = coordinator?.diagnosticJson() ?: "No diagnostics yet" },
                    onOpenSettings = { screen = AppScreen.Settings },
                    modifier = Modifier.fillMaxSize(),
                )
                AppScreen.Settings -> SettingsScreen(
                    repository = settingsRepository,
                    onBack = {
                        settings = settingsRepository.load()
                        screen = AppScreen.Progress
                    },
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
                        leaveWorkout(AppScreen.WorkoutOptions)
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
