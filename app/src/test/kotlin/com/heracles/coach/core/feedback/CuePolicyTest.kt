package com.heracles.coach.core.feedback

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CuePolicyTest {
    private val policy = CuePolicy(cooldownMs = 1500L, goodRepInterval = 3)

    @Test
    fun faultyRepsSpeakImmediately() {
        val decision = policy.shouldCue(FormVerdict.Wrong(CueId.WRONG_DEPTH), repIndex = 1, nowMs = 10_000)
        assertEquals(CueId.WRONG_DEPTH, decision.cue)
        assertEquals("fault", decision.reason)
    }

    @Test
    fun goodRepsSpeakEveryThirdRep() {
        assertEquals(CueId.CORRECT, policy.shouldCue(FormVerdict.Correct, 1, 10_000).cue)
        assertNull(policy.shouldCue(FormVerdict.Correct, 2, 20_000).cue)
        assertNull(policy.shouldCue(FormVerdict.Correct, 3, 30_000).cue)
        assertEquals(CueId.CORRECT, policy.shouldCue(FormVerdict.Correct, 4, 40_000).cue)
    }

    @Test
    fun cooldownSuppressesNextCue() {
        assertEquals(
            CueId.WRONG_DEPTH,
            policy.shouldCue(FormVerdict.Wrong(CueId.WRONG_DEPTH), 1, 10_000, lastCueAtMs = 8_500).cue,
        )
        val suppressed = policy.shouldCue(FormVerdict.Wrong(CueId.WRONG_TEMPO), 2, 10_500, lastCueAtMs = 10_000)
        assertNull(suppressed.cue)
        assertEquals("cooldown", suppressed.reason)
    }

    @Test
    fun lowConfidenceSelectsCameraOrNoPersonCue() {
        assertEquals(
            CueId.WRONG_CAMERA,
            policy.shouldCue(FormVerdict.LowConfidence, 1, 10_000).cue,
        )
        assertEquals(
            CueId.NO_PERSON,
            policy.shouldCue(FormVerdict.LowConfidence, 1, 10_000, noPerson = true).cue,
        )
    }

    @Test
    fun catalogueCuesAreAtMostTenWords() {
        for (language in CueCatalog.SUPPORTED_LANGUAGES) {
            for (cue in CueId.entries) {
                val text = CueCatalog.text(cue, language)
                assertTrue(text.isNotBlank())
                assertTrue(text.split(Regex("\\s+")).size <= CueCatalog.MAX_WORDS)
            }
        }
    }
}
