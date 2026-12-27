package com.heracles.coach.data.spotter

import org.junit.Assert.*
import org.junit.Test

class SpotterSetupDialogueTest {
    @Test fun clearFullInstructionWorksBeforeAndAfterIncompleteSetup() {
        val dialogue = SpotterSetupDialogue()
        assertEquals(setOf("sets", "reps"), dialogue.accept("squats").missing)
        val result = dialogue.accept("squats 3 sets and 12 reps").configOrNull()!!
        assertEquals(3, result.sets)
        assertEquals(12, result.reps)
        assertEquals(result.copy(rawTranscript = ""), SpotterCommandParser.parseConfig("squats 3 sets and 12 reps")!!.copy(rawTranscript = ""))
    }
    @Test fun countsCanArriveTogetherOrInSeparateUtterances() {
        val together = SpotterSetupDialogue()
        together.accept("squats")
        assertEquals(12, together.accept("3 sets and 12 reps").configOrNull()!!.reps)
        val separate = SpotterSetupDialogue()
        separate.accept("squats")
        separate.accept("three sets")
        assertEquals(12, separate.accept("twelve reps").configOrNull()!!.reps)
    }
    @Test fun singularMissingCountAcceptsJustTheNumber() {
        val dialogue = SpotterSetupDialogue()
        dialogue.accept("squats three sets")
        assertEquals(12, dialogue.accept("twelve").configOrNull()!!.reps)
    }
    @Test fun speechVariantsAndWeightArePreserved() {
        val dialogue = SpotterSetupDialogue()
        dialogue.accept("squars, three sets, 25 kilos")
        val config = dialogue.accept("twelve reps").configOrNull()!!
        assertEquals("squat", config.exercise)
        assertEquals(25f, config.weightKg!!, 0f)
        assertEquals(21, SpotterCommandParser.parseConfig("squats three sets twenty one reps")!!.reps)
    }
    @Test fun restartAndDifferentExerciseClearOldSetup() {
        val dialogue = SpotterSetupDialogue()
        dialogue.accept("squat three sets")
        assertNull(dialogue.accept("push ups twelve reps").sets)
        dialogue.reset()
        assertEquals(setOf("exercise", "sets"), dialogue.accept("12 reps").missing)
    }
    @Test fun noSilentDefaultsClampsOrAmbiguousCounts() {
        assertNull(SpotterCommandParser.parseConfig("squats"))
        assertNull(SpotterCommandParser.parseConfig("squats 0 sets 12 reps"))
        assertNull(SpotterCommandParser.parseConfig("squats 30 sets 12 reps"))
        assertNull(SpotterCommandParser.parseConfig("squats 3 sets 100 reps"))
        assertNull(SpotterCommandParser.parseConfig("squats sets 12 reps"))
        assertNull(SpotterCommandParser.parseConfig("squats 3 sets 12 reps 14 reps"))
        assertNull(SpotterCommandParser.parseConfig("squats -3 sets 12 reps"))
        assertNull(SpotterCommandParser.parseConfig("squats 1.5 sets 12 reps"))
    }
    @Test fun invalidCorrectionMustNotReuseAnEarlierCount() {
        val dialogue = SpotterSetupDialogue()
        dialogue.accept("squats 3 sets")
        val invalid = dialogue.accept("0 sets and 12 reps")
        assertNull(invalid.configOrNull())
        assertEquals(setOf("sets"), invalid.missing)
        assertEquals(4, dialogue.accept("4 sets and 12 reps").configOrNull()!!.sets)
    }

    @Test fun exerciseCanArriveAfterTheCounts() {
        val dialogue = SpotterSetupDialogue()
        assertEquals(setOf("exercise"), dialogue.accept("3 sets and 12 reps").missing)
        assertEquals(12, dialogue.accept("squats").configOrNull()!!.reps)
    }

}
