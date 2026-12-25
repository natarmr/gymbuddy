package com.heracles.coach.core.angles

import com.heracles.coach.core.model.Landmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private fun pt(x: Number, y: Number, z: Number = 0.0) =
    Point3(x.toDouble(), y.toDouble(), z.toDouble())
private fun lm(x: Float, y: Float, z: Float = 0f) = Landmark(x, y, 1f, z)

class AngleMathTest {
    private fun assertAngle(expected: Double, actual: Double, delta: Double = 1e-6) =
        assertEquals(expected, actual, delta)

    @Test
    fun angleDegreesRightAngle() {
        assertAngle(90.0, angleDegrees(pt(0, 0), pt(1, 0), pt(1, 1)))
    }

    @Test
    fun angleDegreesStraightLine() {
        assertAngle(180.0, angleDegrees(pt(0, 0), pt(1, 0), pt(2, 0)))
    }

    @Test
    fun angleDegreesDegenerateIsZero() {
        assertAngle(0.0, angleDegrees(pt(1, 1), pt(1, 1), pt(2, 2)))
    }

    @Test
    fun jointAnglesUsesMediapipeIndices() {
        val points = MutableList(33) { pt(0, 0) }
        points[23] = pt(0, 1)   // left hip
        points[25] = pt(0, 0)   // left knee
        points[27] = pt(1, 0)   // left ankle
        points[24] = pt(0, 1)   // right hip
        points[26] = pt(0, 0)   // right knee
        points[28] = pt(-1, 0)  // right ankle

        val result = jointAngles(points)
        assertAngle(90.0, result.getValue("left_knee"))
        assertAngle(90.0, result.getValue("right_knee"))
        assertAngle(90.0, result.getValue("knee"))
        assertTrue(result.containsKey("left_hip") && result.containsKey("right_hip"))

        val landmarks = MutableList(33) { lm(0f, 0f) }
        landmarks[23] = lm(0f, 1f)
        landmarks[25] = lm(0f, 0f)
        landmarks[27] = lm(1f, 0f)
        landmarks[24] = lm(0f, 1f)
        landmarks[26] = lm(0f, 0f)
        landmarks[28] = lm(0.5f, 0f)
        assertAngle(90.0, jointAngles(landmarks).getValue("knee"))
    }

    @Test
    fun jointAnglesShortLandmarkListReturnsEmpty() {
        assertTrue(jointAngles(List(10) { lm(0f, 0f) }).isEmpty())
    }

    @Test
    fun torsoLeanFromVertical() {
        val landmarks = MutableList(33) { lm(0.5f, 0.5f) }
        // Shoulders centered at (0.5, 0.3), hips at (0.5, 0.6) -> upright (0 deg lean)
        for (i in listOf(11, 12)) landmarks[i] = lm(0.5f, 0.3f)
        for (i in listOf(23, 24)) landmarks[i] = lm(0.5f, 0.6f)
        assertAngle(0.0, torsoLeanDeg(landmarks)!!)
        // Shift hips right by 0.3 while dy=0.3 -> 45 deg lean
        for (i in listOf(23, 24)) landmarks[i] = lm(0.8f, 0.6f)
        assertAngle(45.0, torsoLeanDeg(landmarks)!!)
    }

    @Test
    fun angleSmootherEmaAndReset() {
        val smoother = AngleSmoother(alpha = 0.5)
        assertEquals(100.0, smoother.update("knee", 100.0), 1e-6)
        assertEquals(150.0, smoother.update("knee", 200.0), 1e-6)
        assertEquals(150.0, smoother.get("knee")!!, 1e-6)
        assertNull(smoother.get("unknown"))
        smoother.reset()
        assertNull(smoother.get("knee"))
    }

    @Test
    fun angleSmootherRejectsBadAlpha() {
        assertThrows(IllegalArgumentException::class.java) { AngleSmoother(alpha = 0.0) }
        assertThrows(IllegalArgumentException::class.java) { AngleSmoother(alpha = 1.1) }
    }

    @Test
    fun angleWindowMedian() {
        val window = AngleWindow(size = 4)
        assertNull(window.median())
        for (value in listOf(170.0, 175.0, 180.0, 172.0)) window.append(value)
        assertEquals(173.5, window.median()!!, 1e-6)
        window.append(160.0)
        assertEquals(173.5, window.median()!!, 1e-6)
    }

    @Test
    fun oneEuroFilterTracksConstantSignal() {
        val filter = OneEuroFilter()
        var value = 0.0
        for (i in 0 until 20) value = filter.filter(90.0, 1.0 / 30.0)
        assertEquals(90.0, value, 0.5)
        filter.reset()
        assertEquals(42.0, filter.filter(42.0, 1.0 / 30.0), 1e-6)
    }
}
