package com.heracles.coach.data.metrics

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Linear-interpolated percentile; `q` in [0, 1]. Empty -> 0.0. */
fun percentile(values: List<Double>, q: Double): Double {
    if (values.isEmpty()) return 0.0
    val ordered = values.sorted()
    if (ordered.size == 1) return ordered[0]
    val position = (ordered.size - 1) * q.coerceIn(0.0, 1.0)
    val lower = floor(position).toInt()
    val upper = ceil(position).toInt()
    if (lower == upper) return ordered[lower]
    val weight = position - lower
    return ordered[lower] * (1 - weight) + ordered[upper] * weight
}

/** Summary of a numeric sample, including worst-case (not just mean). */
data class Stats(
    val count: Int,
    val median: Double,
    val p95: Double,
    val min: Double,
    val max: Double,
    val mean: Double,
) {
    companion object {
        fun fromValues(values: Iterable<Double>): Stats {
            val items = values.toList()
            return Stats(
                count = items.size,
                median = percentile(items, 0.5),
                p95 = percentile(items, 0.95),
                min = items.minOrNull() ?: 0.0,
                max = items.maxOrNull() ?: 0.0,
                mean = if (items.isEmpty()) 0.0 else items.sum() / items.size,
            )
        }
    }
}

/**
 * Bounded latency and backpressure counters. Pure JVM so it can be unit-tested
 * without an Android device; the pipeline pushes measurements into it.
 */
class LatencyStats(capacity: Int = 240) {
    private val capacity = max(1, capacity)
    private val poseSamples = ArrayDeque<Double>()
    private val audioSamples = ArrayDeque<Double>()

    var droppedFrames: Long = 0L
        private set
    var reps: Int = 0
        private set
    var faults: Int = 0
        private set
    var frameAgeMs: Long = 0L
        private set
    var worstFrameAgeMs: Long = 0L
        private set

    fun recordPoseMs(ms: Double) {
        if (poseSamples.size == capacity) poseSamples.removeFirst()
        poseSamples.addLast(ms)
    }

    fun recordAudioStartMs(ms: Double) {
        if (audioSamples.size == capacity) audioSamples.removeFirst()
        audioSamples.addLast(ms)
    }

    fun recordDroppedFrame() {
        droppedFrames++
    }

    fun recordFrameAgeMs(ageMs: Long) {
        frameAgeMs = ageMs
        worstFrameAgeMs = max(worstFrameAgeMs, ageMs)
    }

    fun recordRep(isFault: Boolean) {
        reps++
        if (isFault) faults++
    }

    fun poseStats(): Stats = Stats.fromValues(poseSamples)

    fun audioStats(): Stats = Stats.fromValues(audioSamples)

    val poseP95Ms: Double get() = poseStats().p95

    val worstPoseMs: Double get() = poseStats().max

    fun reset() {
        poseSamples.clear()
        audioSamples.clear()
        droppedFrames = 0L
        reps = 0
        faults = 0
        frameAgeMs = 0L
        worstFrameAgeMs = 0L
    }
}
