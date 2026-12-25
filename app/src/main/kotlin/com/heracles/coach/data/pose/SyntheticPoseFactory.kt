package com.heracles.coach.data.pose

import com.heracles.coach.core.model.Landmark
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Builds a 33-landmark side-view squat pose whose average knee angle and torso
 * lean match the requested values exactly. Used by offline replay, mock camera,
 * and deterministic pipeline tests (no camera or MediaPipe needed).
 */
object SyntheticPoseFactory {
    private const val HIP_X = 0.45
    private const val HIP_Y = 0.55
    private const val HIP_ANKLE_DY = 0.34
    private const val TORSO_LENGTH = 0.30
    private const val SIDE_OFFSET = 0.012

    fun landmarks(kneeAngleDeg: Double, torsoLeanDeg: Double = 3.0, confidence: Float = 0.95f): List<Landmark> {
        val clampedKnee = kneeAngleDeg.coerceIn(40.0, 179.0)
        val leanRad = Math.toRadians(torsoLeanDeg.coerceIn(0.0, 80.0))
        val halfBase = HIP_ANKLE_DY / 2
        val kneeForward = halfBase / tan(Math.toRadians(clampedKnee) / 2)
        val kneeX = HIP_X + kneeForward
        val kneeY = HIP_Y + halfBase
        val ankleY = HIP_Y + HIP_ANKLE_DY
        val shoulderX = HIP_X + TORSO_LENGTH * sin(leanRad)
        val shoulderY = HIP_Y - TORSO_LENGTH * cos(leanRad)
        val headX = shoulderX + 0.04 * sin(leanRad)
        val headY = shoulderY - 0.09 * cos(leanRad)

        val points = MutableList(33) { Landmark(0.5f, 0.5f, confidence) }
        fun set(index: Int, x: Double, y: Double, z: Double = 0.0) {
            points[index] = Landmark(
                x.coerceIn(0.0, 1.0).toFloat(),
                y.coerceIn(0.0, 1.0).toFloat(),
                confidence,
                z.toFloat(),
            )
        }

        // Nose + eyes + ears (0-7)
        for (i in 0..7) set(i, headX + (i - 3) * 0.004, headY + (i % 2) * 0.008)
        set(9, shoulderX - 0.01, shoulderY + 0.02)
        set(10, shoulderX + 0.01, shoulderY + 0.02)

        // Shoulders (11, 12), elbows (13, 14), wrists (15, 16)
        for (side in 0..1) {
            val off = if (side == 0) -SIDE_OFFSET else SIDE_OFFSET
            val shoulder = 11 + side
            val elbow = 13 + side
            val wrist = 15 + side
            set(shoulder, shoulderX + off, shoulderY)
            set(elbow, shoulderX + off + 0.08, shoulderY + 0.12)
            set(wrist, shoulderX + off + 0.10, shoulderY + 0.24)
            for (i in 17 + side * 5..21 + side * 5) set(i, shoulderX + off + 0.11, shoulderY + 0.28)
        }

        // Hips (23, 24), knees (25, 26), ankles (27, 28), heels/feet (29-32)
        for (side in 0..1) {
            val off = if (side == 0) -SIDE_OFFSET else SIDE_OFFSET
            set(23 + side, HIP_X + off, HIP_Y)
            set(25 + side, kneeX + off, kneeY)
            set(27 + side, HIP_X + off, ankleY)
            set(29 + side, HIP_X + off - 0.04, ankleY + 0.02)
            set(31 + side, HIP_X + off + 0.05, ankleY + 0.02)
        }
        return points
    }
}
