package com.heracles.coach.data.pose

/** Camera-framing state derived from landmark visibility. */
enum class Framing { FULL_BODY, PARTIAL_BODY, NO_PERSON }

object FramingChecker {
    const val SHOULDER_VISIBILITY_MIN = 0.35f
    const val HIP_VISIBILITY_MIN = 0.4f
    const val KNEE_VISIBILITY_MIN = 0.3f
    const val ANKLE_VISIBILITY_MIN = 0.3f

    /** Floor/lying exercises: head may be out of frame; hips + far joint suffice. */
    val FLOOR_EXERCISES = setOf(
        "push-up", "plank", "side-plank", "hip-thrust", "sit-up",
        "bicep-curl", "overhead-press", "shoulder-press",
    )

    /**
     * Exercise-aware framing check.
     * - Squat/standing: needs shoulders + hips + knees (full vertical body).
     * - Floor (push-up/plank): shoulders may be partially out; hips + ankles (body line) suffice.
     * - Curl/press: shoulders + hips needed; legs optional.
     */
    fun check(frame: PoseFrame, exercise: String = "squat"): Framing {
        if (!frame.hasPerson) return Framing.NO_PERSON
        val lm = frame.landmarks
        val shoulderVis = (lm[11].visibility + lm[12].visibility) / 2f
        val hipVis = (lm[23].visibility + lm[24].visibility) / 2f
        val kneeVis = (lm[25].visibility + lm[26].visibility) / 2f
        val ankleVis = (lm[27].visibility + lm[28].visibility) / 2f

        val normalized = exercise.lowercase().replace('_', '-')
        if (normalized in FLOOR_EXERCISES) {
            // Floor exercise: full body = hips + one far joint (ankle for plank/push-up, knee for curl/press)
            val hipsOk = hipVis >= HIP_VISIBILITY_MIN
            val farOk = ankleVis >= ANKLE_VISIBILITY_MIN || kneeVis >= KNEE_VISIBILITY_MIN
            val shouldersOk = shoulderVis >= SHOULDER_VISIBILITY_MIN
            return when {
                hipsOk && farOk -> Framing.FULL_BODY
                hipsOk || farOk || shouldersOk -> Framing.PARTIAL_BODY
                else -> Framing.NO_PERSON
            }
        }

        val legsVisible = hipVis >= HIP_VISIBILITY_MIN && kneeVis >= KNEE_VISIBILITY_MIN
        if (shoulderVis >= SHOULDER_VISIBILITY_MIN && hipVis >= HIP_VISIBILITY_MIN) return Framing.FULL_BODY
        if (legsVisible) return Framing.PARTIAL_BODY
        return Framing.NO_PERSON
    }

    /** HUD guidance per framing state (prefer "step back" over a false "no person"). */
    fun guidance(framing: Framing, exercise: String = "squat"): String {
        val normalized = exercise.lowercase().replace('_', '-')
        return when (framing) {
            Framing.FULL_BODY -> "Framed — ready."
            Framing.PARTIAL_BODY ->
                if (normalized in FLOOR_EXERCISES) "Body partially out — move camera to fit shoulders to heels."
                else "Upper body not visible. Step back so shoulders and hips fit."
            Framing.NO_PERSON -> "No person detected. Face the camera."
        }
    }
}
