package com.heracles.coach.data.pose

import com.heracles.coach.core.model.Landmark
import java.nio.ByteBuffer

/** One pose inference result: 33 normalized landmarks or empty when no person is detected. */
data class PoseFrame(
    val landmarks: List<Landmark>,
    val confidence: Float,
    val timestampMs: Long,
    val latencyMs: Double = 0.0,
    val frameAgeMs: Long = 0L,
) {
    val hasPerson: Boolean get() = landmarks.size == 33

    companion object {
        fun empty(timestampMs: Long): PoseFrame = PoseFrame(emptyList(), 0f, timestampMs)
    }
}

/**
 * Pose detector boundary. Pure Kotlin signature so the full grading pipeline
 * runs in JVM tests with [MockPoseSource]/[ReplayPoseSource] and on device with
 * [MediaPipePoseSource].
 */
interface PoseSource {
    fun estimatePose(
        rgba: ByteBuffer,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        timestampMs: Long,
    ): PoseFrame

    fun warmUp()

    fun close()
}
