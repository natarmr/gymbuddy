package com.heracles.coach.core.reps

import com.heracles.coach.core.angles.AngleWindow
import com.heracles.coach.core.exercises.ExerciseDefinition
import com.heracles.coach.core.exercises.SQUAT
import com.heracles.coach.core.exercises.Strictness
import com.heracles.coach.core.feedback.FormRules
import com.heracles.coach.core.model.RepPhase

data class FrameAssessment(
    val phase: RepPhase,
    val cycleState: String,
    val leanBaselineDeg: Double?,
    val leanConsecutiveFrames: Int,
    val lowConfidenceFrames: Int,
    val repEvent: RepEvent? = null,
    /** Peak torso lean observed during the just-completed rep (not the final standing frame). */
    val repPeakLeanDeg: Double? = null,
    /** Longest consecutive over-threshold lean streak during the just-completed rep. */
    val repMaxLeanConsecutiveFrames: Int = 0,
)

/**
 * Wraps [RepCounter] with HUD phases, first-second standing lean baseline,
 * consecutive lean support, and low-confidence pausing.
 *
 * Baseline recalibration is explicit only: call [recalibrate] when the user
 * taps "Recalibrate" — aborted attempts never overwrite it.
 */
class PhaseMachine(
    definition: ExerciseDefinition = SQUAT,
    strictness: Strictness = Strictness.NORMAL,
    private val minConfidence: Float = FormRules.MIN_CONFIDENCE,
    private val lowConfidenceFramesToPause: Int = FormRules.LOW_CONFIDENCE_FRAMES,
    private val standingBaselineWindowS: Double = 1.0,
    alpha: Double? = null,
    private val clock: () -> Double = { System.nanoTime() / 1_000_000_000.0 },
) {
    private val thresholds = definition.thresholds(strictness)
    val downDeg: Double = thresholds.getValue("down_deg")
    val upDeg: Double = thresholds.getValue("up_deg")
    private val minDepthDeg: Double = definition.faultRules["shallow_depth"]?.get("min_depth_deg")
        ?: FormRules.DEPTH_MIN_DEG

    private val counter = RepCounter(
        downDeg = downDeg,
        upDeg = upDeg,
        minDwell = definition.minDwell,
        alpha = alpha ?: definition.smoothing,
        minDepthDeg = minDepthDeg,
        clock = clock,
    )
    private val leanWindow = AngleWindow(size = 30)

    var phase: RepPhase = RepPhase.STANDING
        private set
    var leanBaselineDeg: Double? = null
        private set
    var leanConsecutiveFrames: Int = 0
        private set
    var lowConfidenceFrames: Int = 0
        private set

    val count: Int get() = counter.count

    private var baselineCalibrated = false
    private var standingSinceS: Double? = null
    private var bottomSinceS: Double? = null
    private var lastAngle: Double? = null
    private var peakLeanDeg: Double? = null
    private var maxLeanConsecutive = 0

    fun update(
        trackedAngleDeg: Double,
        torsoLeanDeg: Double?,
        confidence: Float,
        nowS: Double? = null,
        angles: Map<String, Double>? = null,
    ): FrameAssessment {
        val now = nowS ?: clock()

        if (confidence < minConfidence) {
            lowConfidenceFrames++
            leanConsecutiveFrames = 0
            phase = RepPhase.PAUSED
            return FrameAssessment(phase, counter.state, leanBaselineDeg, 0, lowConfidenceFrames)
        }
        lowConfidenceFrames = 0

        val event = counter.update(trackedAngleDeg, now, angles)

        if (!baselineCalibrated && counter.state == "up") {
            val started = standingSinceS ?: now.also { standingSinceS = it }
            if (torsoLeanDeg != null) leanWindow.append(torsoLeanDeg)
            if (now - started >= standingBaselineWindowS && leanWindow.size() >= 5) {
                leanBaselineDeg = leanWindow.median()
                baselineCalibrated = true
                standingSinceS = null
            }
        } else if (counter.state == "down") {
            standingSinceS = null
        }

        phase = when {
            event != null -> {
                bottomSinceS = null
                RepPhase.STANDING
            }
            counter.state == "up" -> {
                bottomSinceS = null
                if (trackedAngleDeg <= downDeg) RepPhase.DESCENDING else RepPhase.STANDING
            }
            trackedAngleDeg <= downDeg -> {
                val started = bottomSinceS ?: now.also { bottomSinceS = it }
                if (now - started >= 0.6) RepPhase.HOLD else RepPhase.BOTTOM
            }
            lastAngle != null && trackedAngleDeg > lastAngle!! -> {
                bottomSinceS = null
                RepPhase.ASCENDING
            }
            else -> RepPhase.DESCENDING
        }

        val threshold = FormRules.leanThreshold(leanBaselineDeg)
        val leaningInRep = phase == RepPhase.DESCENDING ||
            phase == RepPhase.BOTTOM ||
            phase == RepPhase.HOLD
        leanConsecutiveFrames = if (torsoLeanDeg != null && torsoLeanDeg > threshold && leaningInRep) {
            leanConsecutiveFrames + 1
        } else {
            0
        }
        if (leaningInRep && torsoLeanDeg != null) {
            peakLeanDeg = maxOf(peakLeanDeg ?: Double.NEGATIVE_INFINITY, torsoLeanDeg)
            maxLeanConsecutive = maxOf(maxLeanConsecutive, leanConsecutiveFrames)
        }
        lastAngle = trackedAngleDeg

        val repPeakLean = peakLeanDeg
        val repMaxLeanStreak = maxLeanConsecutive
        if (event != null) {
            peakLeanDeg = null
            maxLeanConsecutive = 0
        }

        return FrameAssessment(
            phase = phase,
            cycleState = counter.state,
            leanBaselineDeg = leanBaselineDeg,
            leanConsecutiveFrames = leanConsecutiveFrames,
            lowConfidenceFrames = 0,
            repEvent = event,
            repPeakLeanDeg = repPeakLean,
            repMaxLeanConsecutiveFrames = repMaxLeanStreak,
        )
    }

    /** Explicit user-triggered recalibration only. */
    fun recalibrate() {
        leanWindow.clear()
        leanBaselineDeg = null
        baselineCalibrated = false
        standingSinceS = null
        leanConsecutiveFrames = 0
    }

    fun reset() {
        counter.reset()
        phase = RepPhase.STANDING
        lowConfidenceFrames = 0
        bottomSinceS = null
        lastAngle = null
        peakLeanDeg = null
        maxLeanConsecutive = 0
        recalibrate()
    }
}
