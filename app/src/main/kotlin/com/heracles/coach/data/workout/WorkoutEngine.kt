package com.heracles.coach.data.workout

import com.heracles.coach.core.angles.jointAngles
import com.heracles.coach.core.exercises.defaultRegistry
import com.heracles.coach.core.feedback.CueDecision
import com.heracles.coach.core.feedback.CuePolicy
import com.heracles.coach.core.feedback.CueRequest
import com.heracles.coach.core.feedback.CueScheduler
import com.heracles.coach.core.feedback.FormRules
import com.heracles.coach.core.model.CueState
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.HudState
import com.heracles.coach.core.model.Joints
import com.heracles.coach.core.model.LastRep
import com.heracles.coach.core.model.LatencyState
import com.heracles.coach.core.model.RepFeatures
import com.heracles.coach.core.model.RepPhase
import com.heracles.coach.core.model.RepState
import com.heracles.coach.core.model.SessionInfo
import com.heracles.coach.core.reps.PhaseMachine
import com.heracles.coach.data.metrics.DiagnosticLog
import com.heracles.coach.data.metrics.DiagnosticSnapshot
import com.heracles.coach.data.metrics.LatencyStats
import com.heracles.coach.data.pose.Framing
import com.heracles.coach.data.pose.FramingChecker
import com.heracles.coach.data.pose.PoseFrame
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.voice.VoiceSource
import kotlin.math.max

data class WorkoutTick(
    val hud: HudState,
    val cue: CueDecision?,
    val repCompleted: Boolean,
    val verdict: FormVerdict? = null,
    val cueRequest: CueRequest? = null,
    val cancelPendingCue: Boolean = false,
)

/**
 * Pure-Kotlin pipeline orchestrator:
 * PoseFrame -> AngleMath + PhaseMachine -> FormRules -> CuePolicy -> HudState.
 *
 * Holds no Android or camera references, so the complete grading path can be
 * replayed in JVM tests and driven by either CameraX or a mock/replay source.
 */
class WorkoutEngine(
    private val settings: AppSettings,
    source: String = "camera",
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val onCancelCue: (() -> Unit)? = null,
) {
    private val definition = defaultRegistry.select(settings.exercise)
    private val phaseMachine = PhaseMachine(
        definition = definition,
        strictness = settings.strictness,
    )
    private val cueScheduler = CueScheduler(
        policy = CuePolicy(
            cooldownMs = settings.cueCooldownMs,
            goodRepInterval = settings.goodRepCueInterval,
        ),
        language = settings.language,
    )

    val latencyStats = LatencyStats()
    val diagnosticLog = DiagnosticLog()

    var delegateUsed: String = "unknown"
    var analysisResolution: String = "${settings.analysisWidth}x${settings.analysisHeight}"
    var voiceSource: VoiceSource = VoiceSource.SILENT_HUD
        private set
    var phase: RepPhase = RepPhase.STANDING
        private set
    var latestCueText: String = ""
        private set
    var latestConfidence: Float = 0f
        private set
    var latestFraming: Framing = Framing.NO_PERSON
        private set
    var latestRepFeatures: RepFeatures? = null
        private set
    /** Elapsed hold seconds for non-rep exercises (plank, side plank, calf raise). */
    var holdSeconds: Double = 0.0
        private set
    private var holdStartMs: Long? = null
    /** Full angle snapshot of the latest frame, forwarded to cloud verification. */
    var latestAngles: Map<String, Double> = emptyMap()
        private set
    val trackedAngle: String get() = definition.trackedAngle
    val exerciseStatus: String get() = definition.status.wire
    val cueGeneration: Long get() = cueScheduler.currentGeneration()

    fun isCueCurrent(request: CueRequest): Boolean = cueScheduler.isCurrent(request)

    private val session = SessionInfo("local", definition.name, source)
    private var frameIdx = 0L
    private var lastCueText = ""
    private var lastCueShownAtMs = 0L
    private var lastVerdict: FormVerdict = FormVerdict.LowConfidence
    private var lastLastRep: LastRep? = null
    private var lastFaults: List<String> = emptyList()
    private var noPersonSpoken = false

    fun onPoseFrame(frame: PoseFrame): WorkoutTick {
        frameIdx++
        latencyStats.recordPoseMs(frame.latencyMs)
        latencyStats.recordFrameAgeMs(frame.frameAgeMs)
        val now = clockMs()
        val framing = FramingChecker.check(frame, definition.name)
        val noPerson = framing == Framing.NO_PERSON
        val partialBody = framing == Framing.PARTIAL_BODY
        latestFraming = framing
        // No-person latch: speak once, then silence until a person is seen again.
        if (!noPerson) noPersonSpoken = false
        val confidence = if (noPerson) 0f else frame.confidence
        latestConfidence = confidence
        val angles = if (noPerson) emptyMap() else jointAngles(frame.landmarks)
        // Use this exercise's tracked angle (knee / elbow / body_line).
        val tracked = angles[definition.trackedAngle]
        val lean = angles["torso_lean_deg"]
        latestAngles = angles

        val assessment = if (tracked == null) {
            phaseMachine.update(178.0, lean, 0f, now / 1000.0)
        } else {
            phaseMachine.update(tracked, lean, confidence, now / 1000.0, angles)
        }
        val previousPhase = phase
        phase = assessment.phase
        if (!definition.countsReps) {
            val holding = !noPerson && !partialBody && phase != RepPhase.PAUSED
            if (holding) {
                val start = holdStartMs ?: now.also { holdStartMs = it }
                holdSeconds = (now - start) / 1000.0
            } else {
                holdStartMs = null
                holdSeconds = 0.0
            }
        }

        // A new descent invalidates any in-flight audio from the previous rep.
        var cancelPendingCue = false
        if (previousPhase != RepPhase.DESCENDING && phase == RepPhase.DESCENDING && assessment.repEvent == null) {
            cueScheduler.beginRep()
            cancelPendingCue = true
            onCancelCue?.invoke()
        }

        var repCompleted = false
        var verdict: FormVerdict? = null
        var cueDecision: CueDecision? = null
        var cueRequest: CueRequest? = null

        val event = assessment.repEvent
        if (event != null) {
            val features = RepFeatures(
                exercise = definition.name,
                repIndex = event.repIndex,
                depthDeg = event.depthDeg.toFloat(),
                tempoSec = event.tempoS.toFloat(),
                torsoLeanDeg = (assessment.repPeakLeanDeg ?: lean ?: 0.0).toFloat(),
                kneeDriftDeg = event.driftDeg?.toFloat(),
                valid = event.valid,
                confidence = confidence,
            )
            verdict = FormRules.evaluate(
                features = features,
                baselineLeanDeg = assessment.leanBaselineDeg,
                leanConsecutiveFrames = assessment.repMaxLeanConsecutiveFrames,
                lowConfidenceFrames = assessment.lowConfidenceFrames,
                definition = definition,
            )
            lastVerdict = verdict
            latestRepFeatures = features
            repCompleted = true
            lastFaults = FormRules.localFaults(
                angles,
                assessment.repPeakLeanDeg,
                event,
                assessment.leanBaselineDeg,
            )
            latencyStats.recordRep(verdict is FormVerdict.Wrong)
            diagnosticLog.logRep(event.asMap() + mapOf("verdict" to verdictName(verdict)))
            // LowConfidence completions update HUD only — never speak "No person"
            // together with a counted rep.
            cueRequest = if (verdict is FormVerdict.LowConfidence) {
                null
            } else {
                cueScheduler.onRepCompleted(
                    verdict = verdict,
                    repIndex = event.repIndex,
                    nowMs = now,
                    noPerson = false,
                )
            }
            cueDecision = cueRequest?.let { CueDecision(it.cue, "scheduled") }
            val heuristicScore = max(0.0, 100.0 - lastFaults.size * 20.0)
            lastLastRep = LastRep(
                index = event.repIndex,
                depthDeg = event.depthDeg,
                tempoS = event.tempoS,
                driftDeg = event.driftDeg,
                formScore = heuristicScore,
            )
        } else if (assessment.phase == RepPhase.PAUSED) {
            // Low-confidence frames show "readjust camera" at most once per cooldown;
            // no-person latch: once spoken, silence until a person is detected again.
            cueRequest = if (noPerson && noPersonSpoken) {
                null
            } else {
                cueScheduler.onLowConfidence(
                    repIndex = phaseMachine.count,
                    nowMs = now,
                    noPerson = noPerson,
                )
            }
            if (cueRequest?.cue == com.heracles.coach.core.model.CueId.NO_PERSON) {
                noPersonSpoken = true
            }
            cueDecision = cueRequest?.let { CueDecision(it.cue, "low_confidence") }
        }

        val cueJustIssued = cueRequest != null && cueRequest!!.cue != com.heracles.coach.core.model.CueId.NO_PERSON
        if (cueRequest != null) {
            lastCueText = cueRequest!!.text
            lastCueShownAtMs = now
        }
        val cueVisible = now - lastCueShownAtMs <= 2500L
        val cueState = if (cueJustIssued) "final" else "idle"
        // Partial body: HUD-only framing guidance, never the contradictory "No person" TTS.
        val cueText = if (partialBody) FramingChecker.guidance(framing, definition.name)
        else if (cueVisible) lastCueText else ""
        latestCueText = cueText

        val poseStats = latencyStats.poseStats()
        val hud = HudState(
            t = now / 1000.0,
            frameIdx = frameIdx,
            fps = 0.0, // supplied by camera source
            session = session,
            landmarks = frame.landmarks,
            joints = Joints(angles["knee"], angles["hip"], lean),
            rep = RepState(phaseMachine.count, assessment.phase, lastLastRep),
            cue = CueState(cueText, cueState, now - lastCueShownAtMs),
            latency = LatencyState(
                mode = "live",
                poseP95Ms = poseStats.p95,
                worstPoseMs = poseStats.max,
                audioStartMs = latencyStats.audioStats().p95,
                frameAgeMs = frame.frameAgeMs,
            ),
            holdS = if (definition.countsReps) null else holdSeconds,
        )
        return WorkoutTick(hud, cueDecision, repCompleted, verdict, cueRequest, cancelPendingCue)
    }

    fun recordVoiceStartMs(ms: Double, source: VoiceSource) {
        voiceSource = source
        latencyStats.recordAudioStartMs(ms)
    }

    fun recalibrate() = phaseMachine.recalibrate()

    fun reset() {
        phaseMachine.reset()
        latencyStats.reset()
        diagnosticLog.clear()
        frameIdx = 0
        cueScheduler.reset()
        lastCueText = ""
        lastLastRep = null
        lastVerdict = FormVerdict.LowConfidence
        lastFaults = emptyList()
    }

    fun diagnosticSnapshot(deviceModel: String, androidVersion: String): DiagnosticSnapshot =
        DiagnosticSnapshot(
            deviceModel = deviceModel,
            androidVersion = androidVersion,
            delegate = delegateUsed,
            poseConfig = mapOf(
                "analysis_resolution" to analysisResolution,
                "min_detection_confidence" to settings.minPoseDetectionConfidence,
                "min_presence_confidence" to settings.minPosePresenceConfidence,
                "min_tracking_confidence" to settings.minTrackingConfidence,
                "exercise" to definition.name,
                "strictness" to settings.strictness.wire,
            ),
            poseP95Ms = latencyStats.poseP95Ms,
            worstPoseMs = latencyStats.worstPoseMs,
            frameAgeMs = latencyStats.frameAgeMs,
            worstFrameAgeMs = latencyStats.worstFrameAgeMs,
            droppedFrames = latencyStats.droppedFrames,
            reps = latencyStats.reps,
            faults = latencyStats.faults,
            audioStartMs = latencyStats.audioStats().p95,
            voiceSource = voiceSource.name,
            lastCue = lastCueText,
            settings = settings.safeMap(),
        )

    val currentFaults: List<String> get() = lastFaults
    val currentVerdict: FormVerdict get() = lastVerdict

    private fun verdictName(verdict: FormVerdict): String = when (verdict) {
        FormVerdict.Correct -> "Correct"
        is FormVerdict.Wrong -> "Wrong:${verdict.cue.name}"
        FormVerdict.LowConfidence -> "LowConfidence"
    }
}
