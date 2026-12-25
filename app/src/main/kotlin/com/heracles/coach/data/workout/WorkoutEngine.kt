package com.heracles.coach.data.workout

import com.heracles.coach.core.angles.jointAngles
import com.heracles.coach.core.exercises.defaultRegistry
import com.heracles.coach.core.feedback.CueCatalog
import com.heracles.coach.core.feedback.CueDecision
import com.heracles.coach.core.feedback.CuePolicy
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
import com.heracles.coach.data.pose.PoseFrame
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.voice.VoiceSource
import kotlin.math.max

data class WorkoutTick(
    val hud: HudState,
    val cue: CueDecision?,
    val repCompleted: Boolean,
    val verdict: FormVerdict? = null,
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
) {
    private val definition = defaultRegistry.select(settings.exercise)
    private val phaseMachine = PhaseMachine(
        definition = definition,
        strictness = settings.strictness,
    )
    private val cuePolicy = CuePolicy(
        cooldownMs = settings.cueCooldownMs,
        goodRepInterval = settings.goodRepCueInterval,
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

    private val session = SessionInfo("local", definition.name, source)
    private var frameIdx = 0L
    private var lastCueAtMs: Long? = null
    private var lastCueText = ""
    private var lastCueShownAtMs = 0L
    private var lastVerdict: FormVerdict = FormVerdict.LowConfidence
    private var lastLastRep: LastRep? = null
    private var lastFaults: List<String> = emptyList()

    fun onPoseFrame(frame: PoseFrame): WorkoutTick {
        frameIdx++
        latencyStats.recordPoseMs(frame.latencyMs)
        latencyStats.recordFrameAgeMs(frame.frameAgeMs)
        val now = clockMs()
        val noPerson = !frame.hasPerson
        val confidence = if (noPerson) 0f else frame.confidence
        latestConfidence = confidence
        val angles = if (noPerson) emptyMap() else jointAngles(frame.landmarks)
        val knee = angles["knee"]
        val lean = angles["torso_lean_deg"]

        val assessment = if (knee == null) {
            phaseMachine.update(178.0, lean, 0f, now / 1000.0)
        } else {
            phaseMachine.update(knee, lean, confidence, now / 1000.0, angles)
        }
        phase = assessment.phase

        var repCompleted = false
        var verdict: FormVerdict? = null
        var cueDecision: CueDecision? = null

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
            repCompleted = true
            lastFaults = FormRules.localFaults(
                angles,
                assessment.repPeakLeanDeg,
                event,
                assessment.leanBaselineDeg,
            )
            latencyStats.recordRep(verdict is FormVerdict.Wrong)
            diagnosticLog.logRep(event.asMap() + mapOf("verdict" to verdictName(verdict)))
            cueDecision = cuePolicy.shouldCue(
                verdict = verdict,
                repIndex = event.repIndex,
                nowMs = now,
                lastCueAtMs = lastCueAtMs,
                noPerson = noPerson,
            )
            if (cueDecision.cue != null) lastCueAtMs = now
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
            // they never produce a Wrong verdict or increment the rep count.
            cueDecision = cuePolicy.shouldCue(
                verdict = FormVerdict.LowConfidence,
                repIndex = phaseMachine.count,
                nowMs = now,
                lastCueAtMs = lastCueAtMs,
                noPerson = noPerson,
            )
            if (cueDecision.cue != null) lastCueAtMs = now
        }

        val cueJustIssued = cueDecision?.cue != null
        if (cueJustIssued) {
            lastCueText = CueCatalog.text(cueDecision.cue!!, settings.language)
            lastCueShownAtMs = now
        }
        val cueVisible = now - lastCueShownAtMs <= 2500L
        val cueState = if (cueJustIssued) "final" else "idle"
        val cueText = if (cueVisible) lastCueText else ""
        latestCueText = cueText

        val poseStats = latencyStats.poseStats()
        val hud = HudState(
            t = now / 1000.0,
            frameIdx = frameIdx,
            fps = 0.0, // supplied by camera source
            session = session,
            landmarks = frame.landmarks,
            joints = Joints(knee, angles["hip"], lean),
            rep = RepState(phaseMachine.count, assessment.phase, lastLastRep),
            cue = CueState(cueText, cueState, now - lastCueShownAtMs),
            latency = LatencyState(
                mode = "live",
                poseP95Ms = poseStats.p95,
                worstPoseMs = poseStats.max,
                audioStartMs = latencyStats.audioStats().p95,
                frameAgeMs = frame.frameAgeMs,
            ),
        )
        return WorkoutTick(hud, cueDecision, repCompleted, verdict)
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
        lastCueAtMs = null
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
