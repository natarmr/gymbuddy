package com.heracles.coach.core.exercises

/** Visibility of validation status in every surface that shows an exercise. */
enum class ExerciseStatus(val wire: String) {
    VALIDATED("VALIDATED"),
    EXPERIMENTAL("EXPERIMENTAL"),
}

enum class Strictness(val wire: String) {
    EASY("easy"),
    NORMAL("normal"),
    STRICT("strict");

    companion object {
        fun fromWire(value: String): Strictness =
            entries.firstOrNull { it.wire == value.lowercase() }
                ?: throw IllegalArgumentException("strictness must be one of ${entries.map { it.wire }}")
    }
}

/** Exercise thresholds and metadata; ported from Heracles `repcoach/exercises.py`. */
data class ExerciseDefinition(
    val name: String,
    val trackedLandmarks: List<String>,
    val trackedAngle: String,
    val downDeg: Double,
    val upDeg: Double,
    val hysteresisDeg: Double,
    val minDwell: Int,
    val smoothing: Double,
    val faultRules: Map<String, Map<String, Double>> = emptyMap(),
    val perStrictnessOverrides: Map<String, Map<String, Double>> = emptyMap(),
    val cueWordingHints: List<String> = emptyList(),
    val cameraViewRequired: String = "side",
    val status: ExerciseStatus = ExerciseStatus.EXPERIMENTAL,
    val aliases: List<String> = emptyList(),
    val countsReps: Boolean = true,
) {
    /** Effective phase thresholds for a strictness level. */
    fun thresholds(strictness: Strictness = Strictness.NORMAL): Map<String, Double> {
        val overrides = perStrictnessOverrides[strictness.wire]
            ?: throw IllegalArgumentException(
                "strictness must be one of: ${perStrictnessOverrides.keys.joinToString(", ")}"
            )
        val base = mapOf("down_deg" to downDeg, "up_deg" to upDeg).toMutableMap()
        base.putAll(overrides)
        return base
    }

    /** Public surface: status is always included so non-squat modes cannot be mistaken for validated. */
    fun publicMap(): Map<String, Any> = mapOf(
        "name" to name,
        "status" to status.wire,
        "camera_view_required" to cameraViewRequired,
        "aliases" to aliases,
        "counts_reps" to countsReps,
    )
}

class UnknownExercise(name: String, supported: List<ExerciseDefinition>) :
    IllegalArgumentException(
        "Unknown exercise '$name'. Supported: " +
            supported.joinToString(", ") { "${it.name} (${it.status.wire})" }
    )

private fun strictness(down: Double, up: Double): Map<String, Map<String, Double>> = mapOf(
    Strictness.EASY.wire to mapOf("down_deg" to down + 5, "up_deg" to up - 5),
    Strictness.NORMAL.wire to emptyMap(),
    Strictness.STRICT.wire to mapOf("down_deg" to down - 5, "up_deg" to up + 5),
)

val SQUAT = ExerciseDefinition(
    name = "squat",
    trackedLandmarks = listOf("shoulder", "hip", "knee", "ankle"),
    trackedAngle = "knee",
    downDeg = 125.0,
    upDeg = 160.0,
    hysteresisDeg = 35.0,
    minDwell = 3,
    smoothing = 0.4,
    faultRules = mapOf(
        "forward_lean" to mapOf(
            "threshold_deg" to 38.0,
            "baseline_delta_deg" to 35.0,
            "consecutive_frames" to 4.0,
        ),
        "shallow_depth" to mapOf("min_depth_deg" to 45.0),
        "fast_tempo" to mapOf("min_s" to 0.8),
    ),
    perStrictnessOverrides = strictness(125.0, 160.0),
    cueWordingHints = listOf("keep your chest tall", "control the bottom", "drive through your heels"),
    cameraViewRequired = "side",
    status = ExerciseStatus.VALIDATED,
)

val DEFAULT_EXERCISES = listOf(
    SQUAT,
    ExerciseDefinition(
        name = "bicep-curl",
        aliases = listOf("curl", "curls", "bicep curl", "bicep curls"),
        trackedLandmarks = listOf("shoulder", "elbow", "wrist", "hip"),
        trackedAngle = "elbow",
        downDeg = 50.0,
        upDeg = 160.0,
        hysteresisDeg = 110.0,
        minDwell = 3,
        smoothing = 0.4,
        faultRules = mapOf(
            "torso_swing" to mapOf("threshold" to 0.035),
            "elbow_drift" to mapOf("threshold" to 0.04),
            "partial_range" to mapOf("target_deg" to 50.0),
        ),
        perStrictnessOverrides = strictness(50.0, 160.0),
        cueWordingHints = listOf("keep your torso still", "keep your elbow anchored", "reach full curl"),
        cameraViewRequired = "side",
        status = ExerciseStatus.EXPERIMENTAL,
    ),
    ExerciseDefinition(
        name = "push-up",
        aliases = listOf("pushup", "pushups", "push up", "push-ups"),
        trackedLandmarks = listOf("shoulder", "elbow", "wrist", "hip", "ankle"),
        trackedAngle = "elbow",
        downDeg = 90.0,
        upDeg = 160.0,
        hysteresisDeg = 70.0,
        minDwell = 3,
        smoothing = 0.4,
        faultRules = mapOf(
            "body_line_deviation" to mapOf("threshold_deg" to 12.0),
            "partial_depth" to mapOf("target_deg" to 90.0),
        ),
        perStrictnessOverrides = strictness(90.0, 160.0),
        cueWordingHints = listOf("keep shoulders hips ankles aligned", "lower to full depth"),
        cameraViewRequired = "side, level floor",
        status = ExerciseStatus.EXPERIMENTAL,
    ),
    ExerciseDefinition(
        name = "overhead-press",
        aliases = listOf("press", "shoulder-press", "shoulder press", "overhead press"),
        trackedLandmarks = listOf("shoulder", "elbow", "wrist", "hip"),
        trackedAngle = "elbow",
        downDeg = 90.0,
        upDeg = 170.0,
        hysteresisDeg = 80.0,
        minDwell = 3,
        smoothing = 0.4,
        faultRules = mapOf(
            "lean_back" to mapOf("threshold_deg" to 15.0),
            "lockout" to mapOf("target_deg" to 170.0),
        ),
        perStrictnessOverrides = strictness(90.0, 170.0),
        cueWordingHints = listOf("keep your torso upright", "finish the lockout"),
        cameraViewRequired = "side",
        status = ExerciseStatus.EXPERIMENTAL,
    ),
    ExerciseDefinition(
        name = "plank",
        aliases = listOf("planks"),
        trackedLandmarks = listOf("shoulder", "hip", "ankle"),
        trackedAngle = "body_line",
        downDeg = 168.0,
        upDeg = 180.0,
        hysteresisDeg = 12.0,
        minDwell = 4,
        smoothing = 0.4,
        faultRules = mapOf("body_line_deviation" to mapOf("threshold_deg" to 12.0)),
        perStrictnessOverrides = mapOf(
            Strictness.EASY.wire to mapOf("body_line_deviation_deg" to 16.0),
            Strictness.NORMAL.wire to emptyMap(),
            Strictness.STRICT.wire to mapOf("body_line_deviation_deg" to 8.0),
        ),
        cueWordingHints = listOf("keep shoulders hips ankles aligned"),
        cameraViewRequired = "side, level floor",
        status = ExerciseStatus.EXPERIMENTAL,
        countsReps = false,
    ),
)
