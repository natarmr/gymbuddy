package com.heracles.coach.data.pose

import java.nio.ByteBuffer
import kotlin.math.cos

/** Continuous synthetic squat for offline development without a camera or model. */
class MockPoseSource(
    /** Full squat cycle (down + up). 5s default so Sarvam/cloud cues finish before the next rep. */
    private val cyclePeriodMs: Long = 5000L,
    private val standingAngleDeg: Double = 178.0,
    private val bottomAngleDeg: Double = 90.0,
    private val leanDeg: Double = 4.0,
) : PoseSource {
    override fun estimatePose(
        rgba: ByteBuffer,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        timestampMs: Long,
    ): PoseFrame {
        val phase = ((timestampMs % cyclePeriodMs).toDouble() / cyclePeriodMs) * 2 * Math.PI
        val depth = (1 - cos(phase)) / 2 // 0 standing -> 1 bottom -> 0 standing
        val angle = standingAngleDeg - depth * (standingAngleDeg - bottomAngleDeg)
        return PoseFrame(
            landmarks = SyntheticPoseFactory.landmarks(angle, leanDeg),
            confidence = 0.95f,
            timestampMs = timestampMs,
        )
    }

    override fun warmUp() = Unit
    override fun close() = Unit
}
