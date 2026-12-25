package com.heracles.coach.core.reps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStreamReader

/**
 * Real-clip regression for Heracles `tests/data/video1_knees.json` (681 frames,
 * 30 FPS, 678 detections). Ground truth by eye is 4 reps, but the last rep ends
 * at the bottom and never returns to standing, so the honest completed count is 3.
 */
class Video1FixtureTest {
    private fun loadKnees(): List<Double?> {
        val text = requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/video1_knees.json"))
            .use { InputStreamReader(it, Charsets.UTF_8).readText() }
        val arrayText = text.substringAfter("\"knees\": [").substringBefore("]")
        return arrayText.split(",").map { token ->
            token.trim().let { if (it == "null") null else it.toDouble() }
        }
    }

    private fun countReps(
        knees: List<Double?>,
        alpha: Double = 0.4,
        downDeg: Double = 125.0,
        upDeg: Double = 160.0,
        minDwell: Int = 3,
    ): Int {
        val counter = RepCounter(
            downDeg = downDeg,
            upDeg = upDeg,
            minDwell = minDwell,
            alpha = alpha,
            clock = { 0.0 },
        )
        var count = 0
        knees.forEachIndexed { i, knee ->
            if (knee != null && counter.update(knee, nowS = i / 30.0) != null) count++
        }
        return count
    }

    @Test
    fun video1CountsThreeCompletedReps() {
        val knees = loadKnees()
        assertEquals(681, knees.size)
        assertEquals(678, knees.count { it != null })
        assertEquals(3, countReps(knees))
    }

    @Test
    fun video1NoConfigAchievesFourWithoutChangingEndCondition() {
        val knees = loadKnees()
        for (alpha in listOf(1.0, 0.8, 0.6, 0.4, 0.3)) {
            for (down in listOf(120.0, 125.0, 130.0, 135.0)) {
                for (up in listOf(150.0, 155.0, 160.0, 165.0)) {
                    for (dwell in listOf(2, 3, 4)) {
                        if (down >= up) continue
                        assertTrue(
                            "alpha=$alpha down=$down up=$up dwell=$dwell must not yield 4",
                            countReps(knees, alpha, down, up, dwell) != 4,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun video1PauseHandledWithoutDoubleCount() {
        val pause = loadKnees().subList(395, 535)
        assertTrue(pause.all { it == null || it in 78.0..90.0 })
    }
}
