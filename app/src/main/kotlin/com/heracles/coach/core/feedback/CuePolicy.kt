package com.heracles.coach.core.feedback

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict

data class CueDecision(
    val cue: CueId? = null,
    val reason: String = "suppressed",
)

/**
 * At most one cue per completed rep. Faulty reps speak immediately (subject to
 * cooldown); good reps speak every 3rd rep to reduce chatter. Cooldown and
 * cancellation of stale audio keep cues from overlapping the next rep.
 */
class CuePolicy(
    val cooldownMs: Long = 1500L,
    val goodRepInterval: Int = 3,
) {
    init {
        require(cooldownMs >= 1000L) { "cooldownMs must be >= 1000" }
        require(goodRepInterval >= 1) { "goodRepInterval must be >= 1" }
    }

    fun shouldCue(
        verdict: FormVerdict,
        repIndex: Int,
        nowMs: Long,
        lastCueAtMs: Long? = null,
        noPerson: Boolean = false,
    ): CueDecision {
        if (lastCueAtMs != null && nowMs - lastCueAtMs < cooldownMs) {
            return CueDecision(null, "cooldown")
        }
        return when (verdict) {
            is FormVerdict.Wrong -> CueDecision(verdict.cue, "fault")
            FormVerdict.LowConfidence -> CueDecision(
                if (noPerson) CueId.NO_PERSON else CueId.WRONG_CAMERA,
                "low_confidence",
            )
            FormVerdict.Correct ->
                if (repIndex % goodRepInterval == 1) CueDecision(CueId.CORRECT, "encouragement")
                else CueDecision(null, "good_rep_throttled")
        }
    }
}
