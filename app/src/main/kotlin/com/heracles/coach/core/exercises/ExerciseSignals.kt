package com.heracles.coach.core.exercises

/**
 * Exercise-specific signals sent to the cloud verifier.
 * Only relevant metrics for the chosen exercise are included — e.g. push-up gets
 * elbow angles, body-line/head alignment and distance from ground; squat does not.
 */
object ExerciseSignals {
    data class Field(
        val key: String,
        val source: String,
        val label: String,
    )

    /** Maps each exercise to the exact fields forwarded for grading. */
    val FIELDS: Map<String, List<Field>> = mapOf(
        "squat" to listOf(
            Field("knee_angle", "knee", "Knee flexion"),
            Field("hip_angle", "hip", "Hip hinge"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso lean from vertical"),
            Field("depth_deg", "depth_deg", "Depth achieved"),
            Field("tempo_s", "tempo_s", "Rep duration"),
        ),
        "bicep-curl" to listOf(
            Field("elbow_angle", "elbow", "Elbow flexion"),
            Field("left_elbow", "left_elbow", "Left elbow"),
            Field("right_elbow", "right_elbow", "Right elbow"),
            Field("elbow_x_drift", "elbow_x", "Elbow horizontal drift"),
            Field("shoulder_x", "shoulder_x", "Shoulder x"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso sway"),
            Field("tempo_s", "tempo_s", "Rep duration"),
        ),
        "push-up" to listOf(
            Field("elbow_angle", "elbow", "Elbow flexion"),
            Field("left_elbow", "left_elbow", "Left elbow"),
            Field("right_elbow", "right_elbow", "Right elbow"),
            Field("body_line", "body_line", "Shoulder-hip-ankle alignment"),
            Field("shoulder_y", "shoulder_y", "Shoulder height (distance from floor)"),
            Field("hip_y", "hip_y", "Hip height (distance from floor)"),
            Field("head_y", "nose_y", "Head height relative to shoulders"),
            Field("tempo_s", "tempo_s", "Rep duration"),
        ),
        "overhead-press" to listOf(
            Field("elbow_angle", "elbow", "Elbow flexion"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso lean / back arch"),
            Field("shoulder_y", "shoulder_y", "Shoulder height"),
            Field("elbow_x", "elbow_x", "Elbow drift"),
            Field("tempo_s", "tempo_s", "Rep duration"),
        ),
        "plank" to listOf(
            Field("body_line", "body_line", "Shoulder-hip-ankle line"),
            Field("left_body_line", "left_body_line", "Left body line"),
            Field("right_body_line", "right_body_line", "Right body line"),
            Field("shoulder_y", "shoulder_y", "Shoulder height"),
            Field("hip_y", "hip_y", "Hip height"),
        ),
        // Lower-body / hinge / unilateral patterns
        "lunge" to listOf(
            Field("knee_angle", "knee", "Knee flexion"),
            Field("left_knee", "left_knee", "Left knee"),
            Field("right_knee", "right_knee", "Right knee"),
            Field("hip_angle", "hip", "Hip angle"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso lean"),
            Field("hip_y", "hip_y", "Hip depth"),
        ),
        "deadlift" to listOf(
            Field("knee_angle", "knee", "Knee flexion"),
            Field("hip_angle", "hip", "Hip hinge"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso lean"),
            Field("shoulder_y", "shoulder_y", "Bar/shoulder height"),
            Field("hip_y", "hip_y", "Hip height"),
        ),
        "hip-thrust" to listOf(
            Field("hip_angle", "hip", "Hip extension"),
            Field("shoulder_y", "shoulder_y", "Shoulder height"),
            Field("hip_y", "hip_y", "Hip height"),
            Field("knee_angle", "knee", "Knee angle"),
            Field("body_line", "body_line", "Shoulder-hip-knee line"),
        ),
        "calf-raise" to listOf(
            Field("knee_angle", "knee", "Knee angle"),
            Field("ankle_y", "ankle_y", "Ankle height"),
            Field("hip_y", "hip_y", "Hip height"),
            Field("left_body_line", "left_body_line", "Left ankle alignment"),
            Field("right_body_line", "right_body_line", "Right ankle alignment"),
        ),
        // Upper-body pull / push / core
        "pull-up" to listOf(
            Field("elbow_angle", "elbow", "Elbow flexion"),
            Field("shoulder_y", "shoulder_y", "Shoulder height (chin over bar)"),
            Field("head_y", "nose_y", "Head height relative to hands"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso sway"),
            Field("body_line", "body_line", "Body alignment"),
        ),
        "tricep-dip" to listOf(
            Field("elbow_angle", "elbow", "Elbow flexion"),
            Field("shoulder_y", "shoulder_y", "Shoulder depth"),
            Field("shoulder_x", "shoulder_x", "Shoulder drift"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso lean"),
        ),
        "bent-over-row" to listOf(
            Field("elbow_angle", "elbow", "Elbow flexion"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso hinge angle"),
            Field("hip_angle", "hip", "Hip hinge"),
            Field("shoulder_y", "shoulder_y", "Shoulder height"),
        ),
        "side-plank" to listOf(
            Field("body_line", "body_line", "Body line"),
            Field("left_body_line", "left_body_line", "Left side line"),
            Field("right_body_line", "right_body_line", "Right side line"),
            Field("shoulder_y", "shoulder_y", "Shoulder height"),
            Field("hip_y", "hip_y", "Hip height"),
        ),
        "sit-up" to listOf(
            Field("hip_angle", "hip", "Hip flexion"),
            Field("body_line", "body_line", "Torso-to-leg line"),
            Field("shoulder_y", "shoulder_y", "Shoulder rise"),
            Field("knee_angle", "knee", "Knee angle"),
        ),
        "shoulder-press" to listOf(
            Field("elbow_angle", "elbow", "Elbow flexion"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso lean"),
            Field("shoulder_y", "shoulder_y", "Shoulder height"),
            Field("elbow_x", "elbow_x", "Elbow drift"),
        ),
        "front-raise" to listOf(
            Field("elbow_angle", "elbow", "Elbow angle"),
            Field("shoulder_y", "shoulder_y", "Arm/hand height"),
            Field("torso_lean_deg", "torso_lean_deg", "Torso sway"),
            Field("elbow_x", "elbow_x", "Elbow drift"),
        ),
    )

    fun fieldsFor(exercise: String): List<Field> =
        FIELDS[exercise.lowercase().replace('_', '-')] ?: FIELDS.getValue("squat")

    fun signalsOnly(
        exercise: String,
        angles: Map<String, Double>,
        depthDeg: Float,
        tempoSec: Float,
    ): Map<String, Float> {
        val values = angles.toMutableMap()
        values["depth_deg"] = depthDeg.toDouble()
        values["tempo_s"] = tempoSec.toDouble()
        values["nose_y"] = values["nose_y"] ?: ((values["shoulder_y"] ?: 0.0) - 0.09)
        values["ankle_y"] = values["ankle_y"] ?: ((values["hip_y"] ?: 0.55) + 0.34)
        val selected = LinkedHashMap<String, Float>()
        for (field in fieldsFor(exercise)) {
            values[field.source]?.let { selected[field.key] = it.toFloat() }
        }
        return selected
    }
}
