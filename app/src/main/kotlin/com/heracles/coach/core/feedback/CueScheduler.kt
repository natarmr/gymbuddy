package com.heracles.coach.core.feedback

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict

data class CueRequest(
    val cue: CueId,
    val text: String,
    val repIndex: Int,
    val generation: Long,
)

/**
 * Rep-boundary cue scheduling with generation-based cancellation.
 * Enforces at most one cue per rep and invalidates any late audio from a
 * previous rep before the next rep's cue can play.
 */
class CueScheduler(
    private val policy: CuePolicy,
    private val language: String = "en-IN",
) {
    data class Decision(val request: CueRequest?, val cancelPending: Boolean)

    private var generation = 0L
    private var lastCueAtMs: Long? = null
    private var cuesThisRep = 0

    /** Called when a new rep starts; invalidates all in-flight audio from earlier reps. */
    fun beginRep(): Decision {
        generation++
        cuesThisRep = 0
        return Decision(null, true)
    }

    fun onRepCompleted(
        verdict: FormVerdict,
        repIndex: Int,
        nowMs: Long,
        noPerson: Boolean = false,
    ): CueRequest? {
        if (cuesThisRep >= 1) return null
        val decision = policy.shouldCue(verdict, repIndex, nowMs, lastCueAtMs, noPerson)
        val cue = decision.cue ?: return null
        lastCueAtMs = nowMs
        cuesThisRep++
        return CueRequest(cue, CueCatalog.text(cue, language), repIndex, generation)
    }

    /** Camera/tracking cues are gated by cooldown only, not by the per-rep cue budget. */
    fun onLowConfidence(repIndex: Int, nowMs: Long, noPerson: Boolean): CueRequest? {
        val decision = policy.shouldCue(FormVerdict.LowConfidence, repIndex, nowMs, lastCueAtMs, noPerson)
        val cue = decision.cue ?: return null
        lastCueAtMs = nowMs
        return CueRequest(cue, CueCatalog.text(cue, language), repIndex, generation)
    }

    fun isCurrent(request: CueRequest): Boolean = request.generation == generation

    fun currentGeneration(): Long = generation

    fun reset() {
        generation++
        lastCueAtMs = null
        cuesThisRep = 0
    }
}
