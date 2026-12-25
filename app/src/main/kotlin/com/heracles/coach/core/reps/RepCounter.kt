package com.heracles.coach.core.reps

import com.heracles.coach.core.angles.AngleSmoother
import com.heracles.coach.core.angles.AngleWindow

private fun medianOf(values: List<Double>): Double? {
    if (values.isEmpty()) return null
    val ordered = values.sorted()
    val mid = ordered.size / 2
    return if (ordered.size % 2 == 1) ordered[mid] else (ordered[mid - 1] + ordered[mid]) / 2
}

/**
 * Count squats from a stream of knee angles with hysteresis and min dwell.
 * Faithful port of Heracles `repcoach/reps.py::RepCounter`.
 *
 * `downDeg` (default 125) is deliberately lower than `upDeg` (160) to prevent
 * noisy double-counts. A fake clock can be injected for deterministic tests.
 */
class RepCounter(
    val downDeg: Double = 125.0,
    val upDeg: Double = 160.0,
    val minDwell: Int = 3,
    alpha: Double = 0.4,
    val minDepthDeg: Double = 45.0,
    historySize: Int = 10,
    private val clock: () -> Double = { System.nanoTime() / 1_000_000_000.0 },
) {
    init {
        require(downDeg < upDeg) { "down_deg must be lower than up_deg (hysteresis)" }
        require(minDwell >= 1) { "min_dwell must be >= 1" }
        require(historySize >= 0) { "history_size must be >= 0" }
    }

    val smoother = AngleSmoother(alpha = alpha)
    val standing = AngleWindow(size = 30)
    private val history = ArrayDeque<Double>()
    private val historyLimit = historySize

    /** "up" (standing / seeking descent) or "down" (inside an attempt). */
    var state: String = "up"
        private set

    private var below = 0
    private var above = 0
    private var phaseStartS = 0.0
    private var standBaseline: Double? = null
    private var bottom = 0.0
    private var countValue = 0

    val count: Int get() = countValue

    fun reset() {
        smoother.reset()
        standing.clear()
        history.clear()
        state = "up"
        below = 0
        above = 0
        standBaseline = null
        bottom = 0.0
        countValue = 0
    }

    /** Feed one knee-angle sample; return an event only when a rep completes. */
    fun update(
        rawAngle: Double,
        nowS: Double? = null,
        angles: Map<String, Double>? = null,
    ): RepEvent? {
        val now = nowS ?: clock()
        val angle = smoother.update("knee", rawAngle)

        if (state == "up") {
            if (angle <= downDeg) {
                if (below == 0) {
                    // Freeze the pre-descent baseline; aborted attempts must not
                    // contaminate the baseline for a later valid repetition.
                    standBaseline = standing.median()
                }
                below++
                if (below >= minDwell) {
                    state = "down"
                    phaseStartS = now
                    bottom = angle
                    above = 0
                }
            } else {
                standing.append(angle)
                below = 0
            }
            return null
        }

        bottom = minOf(bottom, angle)
        if (angle >= upDeg) {
            above++
            if (above < minDwell) return null
            return complete(now, angles)
        }
        above = 0
        return null
    }

    private fun complete(now: Double, angles: Map<String, Double>?): RepEvent {
        val baseline = standBaseline ?: standing.median() ?: 175.0
        val depth = maxOf(0.0, baseline - bottom)
        val tempo = maxOf(0.0, now - phaseStartS)
        val drift = if (history.isNotEmpty()) depth - medianOf(history.toList())!! else null
        if (history.size == historyLimit) history.removeFirst()
        history.addLast(depth)

        countValue++
        val event = RepEvent(
            repIndex = countValue,
            bottomAngleDeg = bottom,
            standAngleDeg = baseline,
            depthDeg = depth,
            tempoS = tempo,
            driftDeg = drift,
            valid = depth >= minDepthDeg,
            angles = angles ?: emptyMap(),
        )

        state = "up"
        below = 0
        above = 0
        standing.append(smoother.get("knee") ?: baseline)
        return event
    }
}
