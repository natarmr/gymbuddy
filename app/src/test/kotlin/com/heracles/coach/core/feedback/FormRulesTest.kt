package com.heracles.coach.core.feedback

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.RepFeatures
import com.heracles.coach.core.reps.RepEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormRulesTest {
    private fun features(
        depthDeg: Float = 83f,
        tempoSec: Float = 1.4f,
        torsoLeanDeg: Float = 12f,
        kneeDriftDeg: Float? = 2f,
        valid: Boolean = true,
        confidence: Float = 0.95f,
    ) = RepFeatures("squat", 1, depthDeg, tempoSec, torsoLeanDeg, kneeDriftDeg, valid, confidence)

    @Test
    fun leanThresholdUsesBaselineDeltaClampedToAbsolute() {
        assertEquals(38.0, FormRules.leanThreshold(1.7), 1e-6)
        assertEquals(38.0, FormRules.leanThreshold(null), 1e-6)
        assertTrue(!(35.0 > FormRules.leanThreshold(1.7)))
        assertTrue(!(37.0 > FormRules.leanThreshold(1.7)))
        assertTrue(55.0 > FormRules.leanThreshold(1.7))
        assertEquals(40.0, FormRules.leanThreshold(5.0), 1e-6)
    }

    @Test
    fun localFaultsMatchHeraclesSemantics() {
        val event = RepEvent(1, 95.0, 178.0, 83.0, 0.4, valid = true)
        val faults = FormRules.localFaults(
            angles = mapOf("torso_lean_deg" to 55.0),
            event = event,
            baselineLeanDeg = 1.7,
        )
        assertEquals(2, faults.size)
        assertTrue(faults[0].startsWith("forward lean 55"))
        assertTrue(faults[1].startsWith("fast tempo 0.4"))
    }

    @Test
    fun goodRepIsCorrect() {
        assertEquals(FormVerdict.Correct, FormRules.evaluate(features()))
    }

    @Test
    fun priorityStartsWithCameraConfidence() {
        val bad = features(depthDeg = 20f, tempoSec = 0.2f, torsoLeanDeg = 60f, confidence = 0.2f)
        assertEquals(FormVerdict.LowConfidence, FormRules.evaluate(bad, lowConfidenceFrames = 0))
        assertEquals(FormVerdict.LowConfidence, FormRules.evaluate(features(), lowConfidenceFrames = 3))
    }

    @Test
    fun priorityOrderDepthLeanDriftTempo() {
        val allBad = features(depthDeg = 30f, torsoLeanDeg = 60f, kneeDriftDeg = 12f, tempoSec = 0.4f)
        assertEquals(FormVerdict.Wrong(CueId.WRONG_DEPTH), FormRules.evaluate(allBad, leanConsecutiveFrames = 4))

        val leaning = features(torsoLeanDeg = 55f, kneeDriftDeg = 12f, tempoSec = 0.4f)
        assertEquals(FormVerdict.Wrong(CueId.WRONG_FORWARD_LEAN), FormRules.evaluate(leaning, 1.7, 4))

        // Jitter: 3 consecutive lean frames must not fire a lean fault.
        assertEquals(FormVerdict.Wrong(CueId.WRONG_KNEE_DRIFT), FormRules.evaluate(leaning, 1.7, 3))

        val fast = features(tempoSec = 0.5f)
        assertEquals(FormVerdict.Wrong(CueId.WRONG_TEMPO), FormRules.evaluate(fast))
    }

    @Test
    fun driftUsesAbsoluteValue() {
        assertEquals(
            FormVerdict.Wrong(CueId.WRONG_KNEE_DRIFT),
            FormRules.evaluate(features(kneeDriftDeg = -9f)),
        )
        assertEquals(FormVerdict.Correct, FormRules.evaluate(features(kneeDriftDeg = 7.9f)))
    }

    @Test
    fun invalidRepIsShallowDepth() {
        assertEquals(
            FormVerdict.Wrong(CueId.WRONG_DEPTH),
            FormRules.evaluate(features(valid = false)),
        )
    }
}
