package com.heracles.coach.data.pose

import com.heracles.coach.core.model.Landmark
import java.io.InputStreamReader
import java.nio.ByteBuffer

/**
 * Replays a sequence of knee angles (or recorded 33-landmark frames) at a fixed
 * frame interval. Ideal for Heracles `video1_knees.json` regressions and offline
 * UI development.
 */
class ReplayPoseSource(
    private val kneeAngles: List<Double?>,
    private val torsoLeanDeg: Double = 4.0,
    private val loop: Boolean = false,
) : PoseSource {
    private var index = 0

    override fun estimatePose(
        rgba: ByteBuffer,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        timestampMs: Long,
    ): PoseFrame {
        if (kneeAngles.isEmpty()) return PoseFrame.empty(timestampMs)
        val angle = if (index < kneeAngles.size) kneeAngles[index] else null
        index++
        if (index >= kneeAngles.size && loop) index = 0
        return if (angle == null) {
            PoseFrame.empty(timestampMs)
        } else {
            PoseFrame(
                landmarks = SyntheticPoseFactory.landmarks(angle, torsoLeanDeg),
                confidence = 0.95f,
                timestampMs = timestampMs,
            )
        }
    }

    override fun warmUp() {
        index = 0
    }

    override fun close() = Unit

    val frameCount: Int get() = kneeAngles.size

    companion object {
        /** Parse Heracles `{"knees": [..], "fps": 30}` fixture JSON. */
        fun fromKneeJson(text: String): ReplayPoseSource {
            val arrayText = text.substringAfter("\"knees\": [").substringBefore("]")
            val knees = arrayText.split(",").map { token ->
                token.trim().let { if (it == "null") null else it.toDouble() }
            }
            return ReplayPoseSource(knees)
        }
    }
}

/** Replays previously recorded 33-landmark pose frames from JSONL. */
class RecordedPoseSource(
    private val frames: List<List<Landmark>>,
) : PoseSource {
    private var index = 0

    override fun estimatePose(
        rgba: ByteBuffer,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        timestampMs: Long,
    ): PoseFrame {
        val landmarks = if (frames.isEmpty()) {
            emptyList()
        } else {
            frames[minOf(index++, frames.size - 1)]
        }
        return PoseFrame(landmarks, if (landmarks.size == 33) 0.9f else 0f, timestampMs)
    }

    override fun warmUp() {
        index = 0
    }

    override fun close() = Unit

    companion object {
        /**
         * Parse JSONL where each line is
         * `{"landmarks": [[x,y,visibility], ... 33], "confidence": 0.9}`.
         */
        fun fromJsonl(reader: InputStreamReader): RecordedPoseSource {
            val frames = reader.readLines().filter { it.isNotBlank() }.map { line ->
                val arrayText = line.substringAfter("\"landmarks\": [").substringBefore("]")
                val coords = arrayText.split("],").map { triple ->
                    triple.trim().trim('[', ']').split(",").map { it.trim().toFloat() }
                }
                require(coords.size == 33) { "Expected 33 landmarks, got ${coords.size}" }
                coords.map { (x, y, visibility) -> Landmark(x, y, visibility) }
            }
            return RecordedPoseSource(frames)
        }
    }
}
