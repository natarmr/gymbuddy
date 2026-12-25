package com.heracles.coach.data.pose

/** Camera-framing state derived from landmark visibility. */
enum class Framing { FULL_BODY, PARTIAL_BODY, NO_PERSON }

object FramingChecker {
    const val SHOULDER_VISIBILITY_MIN = 0.35f
    const val HIP_VISIBILITY_MIN = 0.4f
    const val KNEE_VISIBILITY_MIN = 0.3f

    /** Legs visible but shoulders/torso not — the "only my legs in view" case. */
    fun check(frame: PoseFrame): Framing {
        if (!frame.hasPerson) return Framing.NO_PERSON
        val lm = frame.landmarks
        val shoulderVis = (lm[11].visibility + lm[12].visibility) / 2f
        val hipVis = (lm[23].visibility + lm[24].visibility) / 2f
        val kneeVis = (lm[25].visibility + lm[26].visibility) / 2f
        val legsVisible = hipVis >= HIP_VISIBILITY_MIN && kneeVis >= KNEE_VISIBILITY_MIN
        if (shoulderVis >= SHOULDER_VISIBILITY_MIN) return Framing.FULL_BODY
        if (legsVisible) return Framing.PARTIAL_BODY
        return Framing.NO_PERSON
    }

    /** HUD guidance per framing state (prefer "step back" over a false "no person"). */
    fun guidance(framing: Framing): String = when (framing) {
        Framing.FULL_BODY -> "Full body in view — ready."
        Framing.PARTIAL_BODY -> "Upper body not visible. Step back so shoulders and hips fit."
        Framing.NO_PERSON -> "No person detected. Face the camera."
    }
}
