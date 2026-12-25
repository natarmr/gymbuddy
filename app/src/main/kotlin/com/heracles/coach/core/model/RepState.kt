package com.heracles.coach.core.model

/** Public phase shown in the HUD. */
enum class RepPhase(val wire: String) {
    STANDING("standing"),
    DESCENDING("descending"),
    BOTTOM("bottom"),
    ASCENDING("ascending"),
    HOLD("hold"),
    PAUSED("paused");

    companion object {
        fun fromWire(value: String): RepPhase =
            entries.firstOrNull { it.wire == value }
                ?: throw IllegalArgumentException("phase must be one of ${entries.map { it.wire }}")
    }
}

/** Rep counter and phase snapshot. */
data class RepState(
    val count: Int = 0,
    val phase: RepPhase = RepPhase.STANDING,
    val last: LastRep? = null,
) {
    init {
        require(count >= 0) { "count must be a non-negative int, got $count" }
    }
}
