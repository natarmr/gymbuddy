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
    /** Two-letter code used for the Trainer workout grid buttons (no logos). */
    val code: String = "",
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
        if (perStrictnessOverrides.isEmpty()) {
            return mapOf("down_deg" to downDeg, "up_deg" to upDeg)
        }
        val overrides = perStrictnessOverrides[strictness.wire]
            ?: throw IllegalArgumentException(
                "strictness must be one of: ${perStrictnessOverrides.keys.joinToString(", ")}"
            )
        val base = mapOf("down_deg" to downDeg, "up_deg" to upDeg).toMutableMap()
        base.putAll(overrides)
        return base
    }

    fun displayName(): String = name.split('-').joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }

    fun displayCode(): String = code.ifBlank { name.take(2).uppercase() }

    /** Public surface: status is always included so non-squat modes cannot be mistaken for validated. */
    fun publicMap(): Map<String, Any> = mapOf(
        "name" to name,
        "code" to displayCode(),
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
    code = "SQ",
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
        "knee_drift" to mapOf("max_abs_deg" to 8.0),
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
        code = "BC",
        aliases = listOf("curl", "curls", "bicep curl", "bicep curls"),
        trackedLandmarks = listOf("shoulder", "elbow", "wrist", "hip"),
        trackedAngle = "elbow",
        downDeg = 85.0,
        upDeg = 125.0,
        hysteresisDeg = 40.0,
        minDwell = 3,
        smoothing = 0.4,
        faultRules = mapOf(
            "fast_tempo" to mapOf("min_s" to 0.8),
            "torso_swing" to mapOf("threshold" to 0.035),
            "elbow_drift" to mapOf("threshold" to 0.04),
        ),
        perStrictnessOverrides = strictness(85.0, 125.0),
        cueWordingHints = listOf("keep your torso still", "keep your elbow anchored", "reach full curl"),
        cameraViewRequired = "side",
        status = ExerciseStatus.VALIDATED,
    ),
    ExerciseDefinition(
        name = "push-up",
        code = "PU",
        aliases = listOf("pushup", "pushups", "push up", "push-ups"),
        trackedLandmarks = listOf("shoulder", "elbow", "wrist", "hip", "ankle"),
        trackedAngle = "elbow",
        downDeg = 90.0,
        upDeg = 160.0,
        hysteresisDeg = 70.0,
        minDwell = 3,
        smoothing = 0.4,
        faultRules = mapOf(
            "fast_tempo" to mapOf("min_s" to 0.8),
            "body_line_deviation" to mapOf("threshold_deg" to 12.0),
        ),
        perStrictnessOverrides = strictness(90.0, 160.0),
        cueWordingHints = listOf("keep shoulders hips ankles aligned", "lower to full depth"),
        cameraViewRequired = "side, level floor",
        status = ExerciseStatus.VALIDATED,
    ),
    ExerciseDefinition(
        name = "overhead-press",
        code = "OP",
        aliases = listOf("press", "overhead press", "ohp"),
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
        code = "PL",
        aliases = listOf("planks"),
        trackedLandmarks = listOf("shoulder", "hip", "ankle"),
        trackedAngle = "body_line",
        downDeg = 140.0,
        upDeg = 170.0,
        hysteresisDeg = 30.0,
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
        status = ExerciseStatus.VALIDATED,
        countsReps = false,
    ),
    // 11 additional basic workouts (defaults — user can refine later)
    ExerciseDefinition("lunge", "LN", listOf("hip", "knee", "ankle"), "knee", 130.0, 165.0, 35.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("deadlift", "DL", listOf("hip", "knee", "shoulder"), "hip", 100.0, 165.0, 65.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("hip-thrust", "HT", listOf("shoulder", "hip", "knee"), "hip", 120.0, 175.0, 55.0, 3, 0.4,
        cameraViewRequired = "side, level floor", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("calf-raise", "CR", listOf("knee", "ankle", "hip"), "body_line", 168.0, 180.0, 12.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL, countsReps = false),
    ExerciseDefinition("pull-up", "CH", listOf("shoulder", "elbow", "wrist"), "elbow", 50.0, 160.0, 110.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("tricep-dip", "TD", listOf("shoulder", "elbow", "wrist"), "elbow", 90.0, 160.0, 70.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("bent-over-row", "BO", listOf("shoulder", "elbow", "hip"), "elbow", 70.0, 160.0, 90.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("side-plank", "SP", listOf("shoulder", "hip", "ankle"), "body_line", 140.0, 178.0, 38.0, 4, 0.4,
        faultRules = mapOf("body_line_deviation" to mapOf("threshold_deg" to 12.0)),
        cameraViewRequired = "side, level floor", status = ExerciseStatus.VALIDATED, countsReps = false),
    ExerciseDefinition("sit-up", "SU", listOf("shoulder", "hip", "knee"), "hip", 70.0, 150.0, 80.0, 3, 0.4,
        cameraViewRequired = "side, level floor", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("shoulder-press", "SH", listOf("shoulder", "elbow", "wrist"), "elbow", 90.0, 170.0, 80.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL),
    ExerciseDefinition("front-raise", "FR", listOf("shoulder", "elbow", "wrist"), "elbow", 120.0, 175.0, 55.0, 3, 0.4,
        cameraViewRequired = "side", status = ExerciseStatus.EXPERIMENTAL),
)
