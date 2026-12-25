package com.heracles.coach.core.reps

import com.heracles.coach.core.model.RepPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PhaseMachineTest {
    private fun machine(alpha: Double? = null) = PhaseMachine(alpha = alpha, clock = { 0.0 })

    @Test
    fun capturesStandingLeanBaselineAfterFirstSecondAndRecalibratesOnlyExplicitly() {
        val c = machine()
        for (i in 0 until 35) {
            c.update(178.0, torsoLeanDeg = 2.0, confidence = 0.9f, nowS = i / 30.0)
        }
        assertEquals(2.0, c.leanBaselineDeg!!, 1e-6)
        for (i in 35 until 65) {
            c.update(178.0, torsoLeanDeg = 20.0, confidence = 0.9f, nowS = i / 30.0)
        }
        assertEquals(2.0, c.leanBaselineDeg!!, 1e-6)
        c.recalibrate()
        assertNull(c.leanBaselineDeg)
        for (i in 65 until 100) {
            c.update(178.0, torsoLeanDeg = 10.0, confidence = 0.9f, nowS = i / 30.0)
        }
        assertEquals(10.0, c.leanBaselineDeg!!, 1e-6)
    }

    @Test
    fun tracksPhasesAndLeanConsecutiveFramesAcrossRep() {
        val c = machine(alpha = 1.0)
        var now = 0.0
        fun step(angle: Double, lean: Double): FrameAssessment {
            val result = c.update(angle, lean, 0.9f, nowS = now)
            now += 0.1
            return result
        }
        repeat(12) { step(178.0, 2.0) }
        val descent = step(115.0, 55.0)
        assertEquals(RepPhase.DESCENDING, descent.phase)
        assertEquals(1, descent.leanConsecutiveFrames)
        step(90.0, 55.0)
        assertEquals(2, c.leanConsecutiveFrames)
        val bottom = step(95.0, 55.0) // min dwell 3 commits "down"
        assertEquals(RepPhase.BOTTOM, bottom.phase)
        assertEquals(3, bottom.leanConsecutiveFrames)
        val fourth = step(95.0, 55.0)
        assertEquals(4, fourth.leanConsecutiveFrames)
        val up1 = step(165.0, 10.0)
        assertEquals(RepPhase.ASCENDING, up1.phase)
        assertEquals(0, up1.leanConsecutiveFrames)
        step(178.0, 2.0)
        val up3 = step(178.0, 2.0)
        assertEquals(RepPhase.STANDING, up3.phase)
        assertNotNull(up3.repEvent)
        assertEquals(1, c.count)
    }

    @Test
    fun lowConfidencePausesWithoutFeedingCounter() {
        val c = machine()
        repeat(12) { c.update(178.0, 2.0, 0.9f, nowS = it * 0.1) }
        repeat(4) { c.update(90.0, 55.0, 0.2f, nowS = 2.0 + it * 0.1) }
        assertEquals(RepPhase.PAUSED, c.phase)
        assertEquals(0, c.count)
        val resumed = c.update(178.0, 2.0, 0.9f, nowS = 3.0)
        assertEquals(RepPhase.STANDING, resumed.phase)
        assertEquals(0, resumed.lowConfidenceFrames)
    }

    @Test
    fun holdPhaseAppearsOnLongBottomPause() {
        val c = machine()
        var now = 0.0
        repeat(12) { c.update(178.0, 2.0, 0.9f, nowS = now.also { now += 0.1 }) }
        repeat(3) { c.update(90.0, 10.0, 0.9f, nowS = now.also { now += 0.1 }) }
        repeat(8) { c.update(90.0, 10.0, 0.9f, nowS = now.also { now += 0.1 }) }
        assertEquals(RepPhase.HOLD, c.phase)
    }
}
