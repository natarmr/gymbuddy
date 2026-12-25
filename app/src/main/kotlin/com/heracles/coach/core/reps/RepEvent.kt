package com.heracles.coach.core.reps

/** One completed repetition, emitted once per cycle. */
data class RepEvent(
    val repIndex: Int,
    val bottomAngleDeg: Double,
    val standAngleDeg: Double,
    val depthDeg: Double,
    val tempoS: Double,
    val driftDeg: Double? = null,
    val valid: Boolean = true,
    val angles: Map<String, Double> = emptyMap(),
) {
    /** Log-friendly map: no secrets, no objects. */
    fun asMap(): Map<String, Any?> = mapOf(
        "rep_index" to repIndex,
        "bottom_angle_deg" to round2(bottomAngleDeg),
        "stand_angle_deg" to round2(standAngleDeg),
        "depth_deg" to round2(depthDeg),
        "tempo_s" to round3(tempoS),
        "drift_deg" to driftDeg?.let { round2(it) },
        "valid" to valid,
        "angles" to angles.mapValues { round2(it.value) },
    )

    private fun round2(v: Double) = kotlin.math.round(v * 100) / 100
    private fun round3(v: Double) = kotlin.math.round(v * 1000) / 1000
}
