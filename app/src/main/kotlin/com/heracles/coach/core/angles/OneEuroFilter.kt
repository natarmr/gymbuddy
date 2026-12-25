package com.heracles.coach.core.angles

import kotlin.math.exp
import kotlin.math.max

/**
 * 1€ filter for low-latency jitter reduction (optional upgrade path from the
 * 0.4 EMA in [AngleSmoother] if benchmarks show angle jitter).
 * Casiez et al., CHI 2012.
 */
class OneEuroFilter(
    private val minCutoff: Double = 1.0,
    private val beta: Double = 0.007,
    private val dCutoff: Double = 1.0,
) {
    private var lastRaw: Double? = null
    private var lastFiltered: Double? = null
    private var lastDerivative: Double = 0.0

    init {
        require(minCutoff > 0.0 && beta >= 0.0 && dCutoff > 0.0)
    }

    fun filter(value: Double, dtSec: Double): Double {
        require(dtSec > 0.0) { "dtSec must be > 0" }
        val derivative = lastRaw?.let { (value - it) / dtSec } ?: 0.0
        val ed = alpha(dCutoff, dtSec)
        val filteredDerivative = ed * derivative + (1 - ed) * lastDerivative
        val cutoff = minCutoff + beta * kotlin.math.abs(filteredDerivative)
        val filtered = alpha(cutoff, dtSec)
        val result = lastFiltered?.let { filtered * value + (1 - filtered) * it } ?: value
        lastRaw = value
        lastFiltered = result
        lastDerivative = filteredDerivative
        return result
    }

    fun reset() {
        lastRaw = null
        lastFiltered = null
        lastDerivative = 0.0
    }

    private fun alpha(cutoff: Double, dtSec: Double): Double {
        val tau = 1.0 / (2 * Math.PI * cutoff)
        return 1.0 / (1.0 + max(0.0, exp(-dtSec / tau)))
    }
}
