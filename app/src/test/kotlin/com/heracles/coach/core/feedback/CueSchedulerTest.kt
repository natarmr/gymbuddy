package com.heracles.coach.core.feedback

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CueSchedulerTest {
    private fun scheduler() = CueScheduler(CuePolicy(cooldownMs = 1500L, goodRepInterval = 3))

    @Test
    fun faultyRepNeverProducesTwoCorrections() {
        val s = scheduler()
        val first = s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_DEPTH), 1, 10_000)
        assertEquals(CueId.WRONG_DEPTH, first?.cue)
        assertNull(s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_DEPTH), 1, 11_000))
        assertNull(s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_TEMPO), 1, 12_000))
    }

    @Test
    fun newRepInvalidatesLateAudioFromPreviousRep() {
        val s = scheduler()
        val cueForRep1 = s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_DEPTH), 1, 10_000)!!
        assertTrue(s.isCurrent(cueForRep1))
        val started = s.beginRep()
        assertTrue(started.cancelPending)
        assertFalse(s.isCurrent(cueForRep1))
        val cueForRep2 = s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_TEMPO), 2, 20_000)!!
        assertTrue(s.isCurrent(cueForRep2))
        assertFalse(s.isCurrent(cueForRep1))
    }

    @Test
    fun cooldownStillSuppressesBackToBackCues() {
        val s = scheduler()
        assertEquals(
            CueId.WRONG_DEPTH,
            s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_DEPTH), 1, 10_000)?.cue,
        )
        s.beginRep()
        assertNull(s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_TEMPO), 2, 10_500))
    }

    @Test
    fun cueTextComesFromStaticCatalog() {
        val s = scheduler()
        val request = s.onRepCompleted(FormVerdict.Wrong(CueId.WRONG_DEPTH), 1, 10_000)!!
        assertEquals("Depth short. Bend your knees lower.", request.text)
        assertTrue(request.text.split(Regex("\\s+")).size <= CueCatalog.MAX_WORDS)
    }
}
