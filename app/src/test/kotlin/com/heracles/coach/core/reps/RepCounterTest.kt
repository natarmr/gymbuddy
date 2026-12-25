package com.heracles.coach.core.reps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val STAND = 178.0
private val SQUAT = listOf(
    STAND, STAND, STAND, STAND, STAND,
    124.0, 110.0, 95.0, 95.0, 95.0,
    130.0, 165.0, STAND, STAND, STAND,
)

private fun counter(vararg pairs: Pair<String, Any>): RepCounter {
    val kwargs = mapOf(*pairs)
    return RepCounter(
        downDeg = (kwargs["down_deg"] as? Double) ?: 125.0,
        upDeg = (kwargs["up_deg"] as? Double) ?: 160.0,
        minDwell = (kwargs["min_dwell"] as? Int) ?: 3,
        alpha = (kwargs["alpha"] as? Double) ?: 1.0,
        minDepthDeg = (kwargs["min_depth_deg"] as? Double) ?: 45.0,
        clock = { 0.0 },
    )
}

private fun feed(c: RepCounter, values: List<Double>, dt: Double = 0.1): List<RepEvent> {
    val events = ArrayList<RepEvent>()
    values.forEachIndexed { index, value ->
        c.update(value, nowS = index * dt)?.let(events::add)
    }
    return events
}

class RepCounterTest {
    @Test
    fun fullSquatCountsExactlyOneRep() {
        val c = counter()
        val events = feed(c, SQUAT)
        assertEquals(1, c.count)
        assertEquals(1, events.size)
        val event = events[0]
        assertTrue(event.valid)
        assertEquals(95.0, event.bottomAngleDeg, 1e-6)
        assertEquals(83.0, event.depthDeg, 1e-6)
        assertEquals(0.6, event.tempoS, 1e-6) // down at 0.7s, up at 1.3s
    }

    @Test
    fun partialSquatDoesNotCount() {
        val c = counter()
        feed(c, List(5) { STAND } + listOf(140.0, 130.0, 138.0, 132.0) + List(5) { STAND })
        assertEquals(0, c.count)
    }

    @Test
    fun jitterBelowThresholdDoesNotEnterDownPhase() {
        val c = counter()
        feed(c, List(5) { STAND } + listOf(124.0, 130.0, 124.0, 130.0, 124.0) + List(5) { STAND })
        assertEquals(0, c.count)
    }

    @Test
    fun hysteresisGapPreventsExtraRepNearUpThreshold() {
        val c = counter()
        val events = feed(c, SQUAT + listOf(155.0, 158.0, 156.0, 159.0, 155.0))
        assertEquals(1, events.size)
    }

    @Test
    fun secondRepDriftComparesToPriorDepth() {
        val c = counter()
        val shallow = List(5) { STAND } + listOf(124.0, 115.0, 110.0, 110.0, 110.0) +
            listOf(130.0, 165.0, STAND, STAND, STAND)
        val events = feed(c, SQUAT + shallow)
        assertEquals(2, events.size)
        assertNull(events[0].driftDeg)
        assertNotNull(events[1].driftDeg)
        assertTrue(events[1].driftDeg!! < 0)
    }

    @Test
    fun shallowRepIsFlaggedInvalid() {
        val c = counter("min_depth_deg" to 100.0)
        val events = feed(c, SQUAT)
        assertEquals(1, events.size)
        assertFalse(events[0].valid)
    }

    @Test
    fun resetClearsState() {
        val c = counter()
        feed(c, SQUAT)
        assertEquals(1, c.count)
        c.reset()
        assertEquals(0, c.count)
        assertEquals("up", c.state)
    }

    @Test
    fun downMustBeLowerThanUp() {
        assertThrows(IllegalArgumentException::class.java) {
            counter("down_deg" to 170.0, "up_deg" to 160.0)
        }
    }

    @Test
    fun abortedDescentDoesNotReplaceFrozenStandingBaseline() {
        val c = counter()
        feed(c, List(5) { STAND } + listOf(124.0, 130.0) + List(5) { STAND })
        val shallow = listOf(124.0, 110.0, 110.0, 110.0, 110.0, 130.0, 165.0, STAND, STAND, STAND)
        val events = feed(c, shallow, dt = 0.1)
        assertEquals(1, events.size)
        assertEquals(STAND, events[0].standAngleDeg, 1e-6)
        assertEquals(68.0, events[0].depthDeg, 1e-6)
    }
}
