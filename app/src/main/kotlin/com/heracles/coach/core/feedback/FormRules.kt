package com.heracles.coach.core.feedback

import com.heracles.coach.core.exercises.SQUAT
import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.RepFeatures
import com.heracles.coach.core.reps.RepEvent
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Deterministic Correct / Wrong rule engine. No generative model, no network.
 * Priority order: camera/confidence -> depth -> lean -> drift -> tempo.
 */
object FormRules {
    const val LEAN_DELTA_THRESHOLD_DEG = 35.0
    const val LEAN_ABSOLUTE_THRESHOLD_DEG = 38.0
    const val LEAN_CONSECUTIVE_FRAMES = 4
    const val DEPTH_MIN_DEG = 45.0
    const val FAST_TEMPO_MIN_S = 0.8
    const val DRIFT_MAX_ABS_DEG = 8.0
    const val MIN_CONFIDENCE = 0.5f
    const val LOW_CONFIDENCE_FRAMES = 3

    /** Effective lean threshold given an upright baseline captured during standing. */
    fun leanThreshold(baselineLeanDeg: Double?): Double =
        if (baselineLeanDeg == null) LEAN_ABSOLUTE_THRESHOLD_DEG
        else max(baselineLeanDeg + LEAN_DELTA_THRESHOLD_DEG, LEAN_ABSOLUTE_THRESHOLD_DEG)

    /** Immediate local fault strings for diagnostics/HUD; ported from Heracles `local_faults`. */
    fun localFaults(
        angles: Map<String, Double>?,
        torsoLeanDeg: Double? = null,
        event: RepEvent? = null,
        baselineLeanDeg: Double? = null,
    ): List<String> {
        val faults = ArrayList<String>()
        val threshold = leanThreshold(baselineLeanDeg)
        val lean = torsoLeanDeg ?: angles?.get("torso_lean_deg")
        if (lean != null && lean > threshold) {
            faults.add("forward lean ${lean.toInt()}°")
        }
        if (event != null) {
            if (!event.valid || event.depthDeg < DEPTH_MIN_DEG) {
                faults.add("shallow depth ${event.depthDeg.toInt()}°")
            }
            if (event.tempoS > 0.0 && event.tempoS < FAST_TEMPO_MIN_S) {
                faults.add("fast tempo ${"%.1f".format(Locale.US, event.tempoS)}s")
            }
        }
        return faults
    }

    /** Evaluate one completed rep into exactly one verdict. */
    fun evaluate(
        features: RepFeatures,
        baselineLeanDeg: Double? = null,
        leanConsecutiveFrames: Int = LEAN_CONSECUTIVE_FRAMES,
        lowConfidenceFrames: Int = 0,
        definition: com.heracles.coach.core.exercises.ExerciseDefinition = SQUAT,
    ): FormVerdict {
        val rules = definition.faultRules
        val minDepth = rules["shallow_depth"]?.get("min_depth_deg") ?: DEPTH_MIN_DEG
        val minTempo = rules["fast_tempo"]?.get("min_s") ?: FAST_TEMPO_MIN_S
        val leanRule = rules["forward_lean"]
        val leanFrames = leanRule?.get("consecutive_frames")?.toInt() ?: LEAN_CONSECUTIVE_FRAMES
        val leanAbs = (leanRule?.get("threshold_deg") ?: LEAN_ABSOLUTE_THRESHOLD_DEG).toDouble()
        val leanDelta = (leanRule?.get("baseline_delta_deg") ?: LEAN_DELTA_THRESHOLD_DEG).toDouble()

        // 1. Camera / confidence gate first: never grade a poorly tracked rep.
        if (lowConfidenceFrames >= LOW_CONFIDENCE_FRAMES || features.confidence < MIN_CONFIDENCE) {
            return FormVerdict.LowConfidence
        }
        // 2. Depth / range of motion (only if configured for this exercise).
        if (rules.containsKey("shallow_depth") && (!features.valid || features.depthDeg < minDepth)) {
            return FormVerdict.Wrong(CueId.WRONG_DEPTH)
        }
        // 3. Forward lean / sway (only if configured for this exercise).
        if (leanRule != null && features.torsoLeanDeg.toDouble() > max(
                leanAbs, (baselineLeanDeg ?: 0.0) + leanDelta
            ) && leanConsecutiveFrames >= leanFrames
        ) {
            return FormVerdict.Wrong(CueId.WRONG_FORWARD_LEAN)
        }
        // 4. Knee drift / valgus proxy (only if configured for this exercise).
        val drift = features.kneeDriftDeg
        if (rules.containsKey("knee_drift") && drift != null && abs(drift) >= DRIFT_MAX_ABS_DEG) {
            return FormVerdict.Wrong(CueId.WRONG_KNEE_DRIFT)
        }
        // 5. Tempo.
        if (rules.containsKey("fast_tempo") && features.tempoSec < minTempo) {
            return FormVerdict.Wrong(CueId.WRONG_TEMPO)
        }
        return FormVerdict.Correct
    }
}
