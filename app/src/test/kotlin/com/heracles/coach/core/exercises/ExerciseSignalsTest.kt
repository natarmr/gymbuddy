package com.heracles.coach.core.exercises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseSignalsTest {
    private val angleMap = mapOf(
        "knee" to 95.0, "hip" to 80.0, "elbow" to 88.0,
        "left_elbow" to 90.0, "right_elbow" to 86.0,
        "torso_lean_deg" to 12.0, "body_line" to 176.0,
        "shoulder_y" to 0.30, "hip_y" to 0.60, "nose_y" to 0.22,
        "elbow_x" to 0.51, "shoulder_x" to 0.50,
    )

    @Test
    fun pushUpGetsElbowHeadAndFloorDistanceOnly() {
        val signals = ExerciseSignals.signalsOnly("push-up", angleMap, 88f, 1.4f)
        assertTrue(signals.containsKey("elbow_angle"))
        assertTrue(signals.containsKey("head_y"))
        assertTrue(signals.containsKey("shoulder_y"))
        assertTrue(signals.containsKey("body_line"))
        assertFalse(signals.containsKey("knee_angle"))
        assertFalse(signals.containsKey("torso_lean_deg"))
    }

    @Test
    fun squatGetsKneeHipLeanAndNotPushUpFields() {
        val signals = ExerciseSignals.signalsOnly("squat", angleMap, 83f, 1.4f)
        assertTrue(signals.containsKey("knee_angle"))
        assertTrue(signals.containsKey("hip_angle"))
        assertTrue(signals.containsKey("torso_lean_deg"))
        assertFalse(signals.containsKey("head_y"))
        assertFalse(signals.containsKey("elbow_angle"))
    }

    @Test
    fun everyExerciseHasItsOwnSignalFieldSet() {
        for (def in defaultRegistry.list()) {
            assertTrue("Missing signal fields for ${def.name}", ExerciseSignals.fieldsFor(def.name).isNotEmpty())
            val signals = ExerciseSignals.signalsOnly(def.name, angleMap, 83f, 1.4f)
            assertTrue("No signals for ${def.name}", signals.isNotEmpty())
        }
    }
}
