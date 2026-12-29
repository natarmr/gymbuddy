package com.heracles.coach.core.exercises

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseRegistryTest {
    @Test
    fun calibratedExercisesAreValidatedAndOthersExperimental() {
        val registry = defaultRegistry
        val validated = setOf("squat", "bicep-curl", "push-up", "plank", "side-plank")
        registry.list().forEach {
            val expected = if (it.name in validated) ExerciseStatus.VALIDATED else ExerciseStatus.EXPERIMENTAL
            assertEquals("${it.name} status", expected, it.status)
        }
        assertTrue(registry.select("squat").countsReps)
        assertTrue(registry.select("bicep-curl").countsReps)
        assertTrue(registry.select("push-up").countsReps)
        assertFalse(registry.select("plank").countsReps)
        assertFalse(registry.select("side-plank").countsReps)
    }

    @Test
    fun aliasesAndNormalizationWork() {
        val registry = defaultRegistry
        assertEquals("bicep-curl", registry.select("BICEP_CURLS").name)
        assertEquals("bicep-curl", registry.select("bicep_curls").name)
        assertEquals("push-up", registry.select("pushups").name)
        assertEquals("overhead-press", registry.select("overhead press").name)
        assertEquals("shoulder-press", registry.select("shoulder press").name)
        assertEquals(16, defaultRegistry.list().size)
        assertEquals(16, defaultRegistry.list().map { it.displayCode() }.toSet().size)
        assertEquals("plank", registry.select("planks").name)
    }

    @Test
    fun unknownExerciseErrorListsSupportedStatuses() {
        val error = assertThrows(UnknownExercise::class.java) { defaultRegistry.select("burpee") }
        assertTrue(error.message!!.contains("squat (VALIDATED)"))
        assertTrue(error.message!!.contains("EXPERIMENTAL"))
    }

    @Test
    fun strictnessOverridesApplyToPhaseThresholds() {
        val squat = defaultRegistry.select("squat")
        assertEquals(130.0, squat.thresholds(Strictness.EASY)["down_deg"])
        assertEquals(155.0, squat.thresholds(Strictness.EASY)["up_deg"])
        assertEquals(125.0, squat.thresholds(Strictness.NORMAL)["down_deg"])
        assertEquals(160.0, squat.thresholds(Strictness.NORMAL)["up_deg"])
        assertEquals(120.0, squat.thresholds(Strictness.STRICT)["down_deg"])
        assertEquals(165.0, squat.thresholds(Strictness.STRICT)["up_deg"])
    }

    @Test
    fun plankDoesNotCountReps() {
        assertFalse(defaultRegistry.select("plank").countsReps)
        assertEquals(16.0, defaultRegistry.select("plank")
            .thresholds(Strictness.EASY)["body_line_deviation_deg"])
    }

    @Test
    fun duplicateRegistrationIsRejected() {
        val registry = ExerciseRegistry(listOf(SQUAT))
        assertThrows(IllegalArgumentException::class.java) {
            registry.register(SQUAT.copy(aliases = listOf("air-squat")))
        }
    }

    @Test
    fun supportedPublicSurfaceAlwaysIncludesStatus() {
        assertTrue(defaultRegistry.supported().all { it.containsKey("status") })
    }
}
