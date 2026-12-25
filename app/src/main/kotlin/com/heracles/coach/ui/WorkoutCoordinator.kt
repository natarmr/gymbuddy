package com.heracles.coach.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.RepPhase
import com.heracles.coach.data.camera.CameraXSource
import com.heracles.coach.data.camera.UploadedVideoAnalyzer
import com.heracles.coach.data.cloud.SarvamCloudVerifier
import com.heracles.coach.data.cloud.VerificationRequest
import com.heracles.coach.data.cloud.VerificationResult
import com.heracles.coach.data.pose.Framing
import com.heracles.coach.data.pose.FramingChecker
import com.heracles.coach.data.pose.MediaPipePoseSource
import com.heracles.coach.data.pose.MockPoseSource
import com.heracles.coach.data.pose.ModelAssetManager
import com.heracles.coach.data.pose.PoseFrame
import com.heracles.coach.data.pose.PoseSource
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.settings.SarvamMode
import com.heracles.coach.data.voice.CachedVoiceSpeaker
import com.heracles.coach.data.voice.SarvamTtsClient
import com.heracles.coach.data.voice.SpeakerId
import com.heracles.coach.data.voice.VoiceSpeaker
import com.heracles.coach.data.workout.WorkoutEngine
import com.heracles.coach.data.workout.WorkoutTick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Executors

/** Compact HUD state: Compose only recomposes when one of these values changes. */
data class UiSnapshot(
    val mode: String = "camera",
    val repCount: Int = 0,
    val phase: RepPhase = RepPhase.STANDING,
    val verdictText: String = "Low confidence",
    val cueText: String = "",
    val confidence: Float = 0f,
    val delegate: String = "unknown",
    val resolution: String = "640x480",
    val poseP95Ms: Double = 0.0,
    val fps: Double = 0.0,
    val droppedFrames: Long = 0L,
    val modelMissing: Boolean = false,
    val statusMessage: String = "",
    val diagnostics: String = "",
    val isFrontCamera: Boolean = false,
    val framingText: String = "",
    val fullBodyInView: Boolean = false,
    val videoFrame: Bitmap? = null,
    /** 0..1 while a local video is being analyzed; null when idle. */
    val analysisProgress: Float? = null,
    val analysisComplete: Boolean = false,
    val exercise: String = "squat",
    val exerciseStatus: String = "VALIDATED",
)

enum class WorkoutMode { CAMERA, VIDEO, REPLAY, MOCK }

/**
 * Owns the camera, pose session, and grading engine on Android. Keeps Compose
 * updates coarse (rep count, phase, verdict, cue, diagnostics) while the GL
 * overlay is updated directly on each pose frame.
 */
class WorkoutCoordinator(
    private val context: Context,
    private val settings: AppSettings,
    private val onUi: (UiSnapshot) -> Unit,
    private val onAnalysisState: (Boolean) -> Unit = {},
) {
    val engine = WorkoutEngine(settings, source = "camera")
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var camera: CameraXSource? = null
    private var replayJob: Job? = null
    private var overlay: SkeletonOverlayView? = null
    private var lastUi: UiSnapshot? = null
    private var slowFrames = 0
    private var degraded = false
    private var modelInfo: String = ""
    private val voiceExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "voice-cue") }
    private val voiceSpeaker: CachedVoiceSpeaker = CachedVoiceSpeaker(context, settings) { ms, source ->
        engine.recordVoiceStartMs(ms, source)
    }
    private val cloudVerifier = SarvamCloudVerifier(settings)
    private val sarvamTts = SarvamTtsClient(settings)
    private var lastVerification: VerificationResult? = null
    private var verifiedCueText: String? = null
    private var videoAnalyzer: UploadedVideoAnalyzer? = null
    private var videoFrame: Bitmap? = null
    private var analysisProgress: Float? = null
    private var analysisComplete = false

    @Volatile
    var mode: WorkoutMode = WorkoutMode.CAMERA
        private set

    @Volatile
    var statusMessage: String = ""
        private set

    @Volatile
    var modelMissing: Boolean = false
        private set

    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        skeletonOverlay: SkeletonOverlayView,
    ) {
        stop()
        mode = WorkoutMode.CAMERA
        overlay = skeletonOverlay
        val prepared = try {
            ModelAssetManager.prepareModel(context)
        } catch (e: Exception) {
            statusMessage = "Model check failed: ${e.message}"
            null
        }
        modelMissing = prepared == null
        val poseSource: PoseSource = if (prepared != null) {
            val (file, info) = prepared
            modelInfo = "${info.filename} · ${info.bytes} bytes · ${info.sha256.take(12)}…"
            try {
                MediaPipePoseSource(context, file, settings) { engine.delegateUsed = it }
            } catch (e: Exception) {
                statusMessage = "Pose init failed: ${e.message}"
                modelMissing = true
                MockPoseSource()
            }
        } else {
            statusMessage = "Pose model missing. Add assets/pose/pose_landmarker_lite.task (see tools/fetch_pose_model.py) or use Replay."
            MockPoseSource()
        }
        poseSource.warmUp()

        val cameraSource = CameraXSource(context, onFrame = { frame ->
            val started = System.currentTimeMillis()
            val poseFrame = poseSource.estimatePose(
                frame.buffer,
                frame.width,
                frame.height,
                frame.rotationDegrees,
                frame.timestampMs,
            )
            val latencyMs = (System.currentTimeMillis() - started).toDouble()
            val enriched = poseFrame.copy(
                latencyMs = latencyMs,
                frameAgeMs = (System.currentTimeMillis() - frame.capturedAtMs).coerceAtLeast(0L),
            )
            handleTick(engine.onPoseFrame(enriched), enriched)
            maybeDegradeResolution()
        }, onError = { message ->
            statusMessage = message
            publishUi()
        })
        camera = cameraSource
        cameraSource.start(lifecycleOwner, previewView)
        publishUi()
    }

    /** Analyzes a user-picked local video entirely on-device. */
    fun startVideo(uri: Uri, skeletonOverlay: SkeletonOverlayView) {
        stop()
        mode = WorkoutMode.VIDEO
        overlay = skeletonOverlay
        engine.delegateUsed = "ON-DEVICE"
        statusMessage = "Analyzing local video on-device…"
        analysisProgress = 0f
        analysisComplete = false
        onAnalysisState(true)
        poseSourceFactory()?.let { source ->
            val analyzer = UploadedVideoAnalyzer(context, engine, source, settings)
            videoAnalyzer = analyzer
            analyzer.analyze(
                uri = uri,
                onProgress = { progress ->
                    analysisProgress = progress
                    publishUi()
                },
                onFrame = { bitmap, poseFrame, tick ->
                    videoFrame = bitmap
                    overlay?.setLandmarks(poseFrame.landmarks)
                    handleTick(tick, poseFrame)
                },
                onComplete = { frames ->
                    analysisProgress = 1f
                    analysisComplete = true
                    onAnalysisState(false)
                    statusMessage = "Video analysis complete — $frames frames, ${engine.latencyStats.reps} reps."
                    publishUi()
                },
                onError = { message ->
                    analysisProgress = null
                    onAnalysisState(false)
                    statusMessage = message
                    publishUi()
                },
            )
        } ?: run {
            analysisProgress = null
            onAnalysisState(false)
            statusMessage = "Pose model unavailable — cannot analyze video."
            publishUi()
        }
        publishUi()
    }

    private fun poseSourceFactory(): PoseSource? {
        val prepared = try { ModelAssetManager.prepareModel(context) } catch (_: Exception) { null }
        return prepared?.let { (file, _) ->
            try { MediaPipePoseSource(context, file, settings) { engine.delegateUsed = it } }
            catch (_: Exception) { null }
        }
    }

    /** Runs an offline pose source at 30 fps for UI development / fixture replay. */
    fun startOffline(
        source: PoseSource,
        replayMode: WorkoutMode,
        skeletonOverlay: SkeletonOverlayView? = null,
    ) {
        stop()
        mode = replayMode
        overlay = skeletonOverlay
        engine.delegateUsed = "REPLAY"
        source.warmUp()
        replayJob = scope.launch {
            var frameIndex = 0L
            while (true) {
                val now = System.currentTimeMillis()
                val poseFrame = source.estimatePose(ByteBuffer.allocate(0), 640, 480, 0, now)
                val tick = engine.onPoseFrame(poseFrame)
                handleTick(tick, poseFrame)
                frameIndex++
                delay(33L)
            }
        }
        publishUi()
    }

    private fun handleTick(tick: WorkoutTick, poseFrame: PoseFrame) {
        overlay?.setLandmarks(poseFrame.landmarks)
        // Do NOT stop in-flight audio on new descent — let the current cue finish.
        // Generation checks cancel queued-but-not-started requests only.
        if (tick.cancelPendingCue) {
            verifiedCueText = null
        }
        tick.cueRequest?.let { request ->
            // Voice tone/tag depends on the local verdict (success vs correction).
            val isSuccess = request.cue == CueId.CORRECT
            val tag = if (isSuccess) settings.successVoiceTag else settings.correctionVoiceTag
            val speaker = SpeakerId(tag.ifBlank { settings.sarvamVoice })
            // During offline video analysis, camera/no-person cues are HUD-only:
            // hearing "No person detected" over a silent clip is confusing.
            val suppressVoice = mode == WorkoutMode.VIDEO &&
                (request.cue == CueId.NO_PERSON || request.cue == CueId.WRONG_CAMERA)
            if (!suppressVoice) voiceExecutor.execute {
                if (!engine.isCueCurrent(request)) return@execute
                // Speak deterministic local cue immediately (cache-first), never block
                // on cloud network so TTS starts with zero stutter.
                voiceSpeaker.speak(request.cue, settings.language, speaker)
            }
            // Background verification sends ALL locally computed angles for this
            // exercise to the cloud model; it populates HUD/cache for later cues.
            val features = engine.latestRepFeatures
            if (settings.cloudVerificationEnabled && features != null) {
                val angleSnapshot = engine.latestAngles
                val tracked = engine.trackedAngle
                val status = engine.exerciseStatus
                val verdict = engine.currentVerdict
                voiceExecutor.execute {
                    val verification = cloudVerifier.verify(
                        VerificationRequest.from(features, verdict, angleSnapshot, tracked, status),
                    ) ?: return@execute
                    lastVerification = verification
                    verifiedCueText = verification.correction
                    val correctionSuccess = verification.verdictLabel.equals("Correct", ignoreCase = true)
                    val correctionTag = if (correctionSuccess) settings.successVoiceTag else settings.correctionVoiceTag
                    val correctionSpeaker = SpeakerId(correctionTag.ifBlank { settings.sarvamVoice })
                    val key = sarvamTts.cacheKey(verification.correction)
                    val cacheFile = File(context.filesDir, "voice-cache/${key.hashCode()}.wav")
                    if (!cacheFile.exists() && settings.sarvamMode == SarvamMode.LIVE_FALLBACK) {
                        sarvamTts.synthesize(verification.correction, settings.language, correctionSpeaker, cacheFile)
                    }
                    publishUi()
                }
            }
        }
        publishUi()
    }

    private fun maybeDegradeResolution() {
        if (degraded || mode != WorkoutMode.CAMERA) return
        val stats = engine.latencyStats.poseStats()
        if (stats.count >= 30 && stats.p95 > 33.0) {
            slowFrames++
            if (slowFrames >= 30) {
                camera?.setAnalysisResolution(480, 360)
                engine.analysisResolution = "480x360"
                degraded = true
                statusMessage = "Pose p95 > 33 ms — analysis reduced to 480x360"
                publishUi()
            }
        } else {
            slowFrames = 0
        }
    }

    fun recalibrate() = engine.recalibrate()

    fun flipCamera() {
        camera?.flipCamera()
        overlay?.setMirrored(camera?.isFrontCamera ?: false)
        publishUi()
    }

    fun diagnosticJson(): String {
        lastVerification?.let { v ->
            engine.diagnosticLog.logEvent(
                "cloud_verification",
                mapOf(
                    "verdict" to v.verdictLabel,
                    "whats_right" to v.whatsRight,
                    "whats_wrong" to v.whatsWrong,
                    "correction" to v.correction,
                ),
            )
        }
        engine.diagnosticLog.logEvent(
            "model_queries",
            mapOf(
                "verifier_queries" to cloudVerifier.queryCount,
                "tts_queries" to sarvamTts.queryCount,
                "pose_frames" to engine.latencyStats.poseStats().count,
            ),
        )
        engine.diagnosticLog.logSnapshot(engine.diagnosticSnapshot(android.os.Build.MODEL, android.os.Build.VERSION.RELEASE))
        return engine.diagnosticLog.toJsonL()
    }

    fun publishUi() {
        val stats = engine.latencyStats
        val verdictText = when (engine.currentVerdict) {
            FormVerdict.Correct -> "Correct"
            is FormVerdict.Wrong -> "Wrong"
            FormVerdict.LowConfidence -> "Low confidence"
        }
        val snapshot = UiSnapshot(
            mode = mode.name.lowercase(),
            repCount = stats.reps,
            phase = engine.phase,
            verdictText = verdictText,
            cueText = verifiedCueText ?: engine.latestCueText,
            confidence = engine.latestConfidence,
            delegate = engine.delegateUsed,
            resolution = engine.analysisResolution,
            poseP95Ms = stats.poseP95Ms,
            fps = camera?.fps ?: 30.0,
            isFrontCamera = camera?.isFrontCamera ?: false,
            framingText = FramingChecker.guidance(engine.latestFraming, settings.exercise),
            fullBodyInView = engine.latestFraming == Framing.FULL_BODY,
            videoFrame = videoFrame,
            analysisProgress = analysisProgress,
            analysisComplete = analysisComplete,
            exercise = settings.exercise,
            exerciseStatus = com.heracles.coach.core.exercises.defaultRegistry.select(settings.exercise).status.wire,
            droppedFrames = stats.droppedFrames + (camera?.droppedFrames?.get() ?: 0L),
            modelMissing = modelMissing,
            statusMessage = statusMessage,
            diagnostics = modelInfo,
        )
        if (snapshot != lastUi) {
            lastUi = snapshot
            onUi(snapshot)
        }
    }

    fun stop() {
        replayJob?.cancel()
        replayJob = null
        videoAnalyzer?.cancel()
        videoAnalyzer = null
        videoFrame = null
        analysisProgress = null
        analysisComplete = false
        onAnalysisState(false)
        camera?.stop()
        camera = null
        overlay?.clear()
        overlay = null
        slowFrames = 0
    }

    fun close() {
        stop()
        voiceExecutor.execute { voiceSpeaker.close() }
        voiceExecutor.shutdown()
        scope.cancel()
    }
}
