package com.heracles.coach.data.spotter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

class SpotterLogicTest {
    @Test
    fun parsesExerciseRepsSetsAndWeight() {
        val config = SpotterCommandParser.parseConfig("squat 12 reps 3 sets 40 kg")!!
        assertEquals("squat", config.exercise)
        assertEquals(12, config.reps)
        assertEquals(3, config.sets)
        assertEquals(40f, config.weightKg)
    }

    @Test
    fun parsesNewSetupOrderWithWeight() {
        val config = SpotterCommandParser.parseConfig("squats, 2 sets, 30 reps, 25kg")!!
        assertEquals("squat", config.exercise)
        assertEquals(2, config.sets)
        assertEquals(30, config.reps)
        assertEquals(25f, config.weightKg)
    }

    @Test
    fun pushesUpAsksForCountsInsteadOfUsingDefaults() {
        val parsed = SpotterCommandParser.parseConfigResult("push ups")
        assertNull(parsed.config)
        assertEquals(setOf("sets", "reps"), parsed.missing)
    }

    @Test
    fun wordNumbersAndAliases() {
        val config = SpotterCommandParser.parseConfig("bicep curls ten reps two sets")!!
        assertEquals("bicep-curl", config.exercise)
        assertEquals(10, config.reps)
        assertEquals(2, config.sets)
        assertNull(SpotterCommandParser.parseConfig("do a backflip"))
    }

    @Test
    fun parsesGoAndStopCommands() {
        assertEquals(SpotterVoiceCommand.GO, SpotterCommandParser.parseCommand("Go!"))
        assertEquals(SpotterVoiceCommand.GO, SpotterCommandParser.parseCommand("okay start"))
        assertEquals(SpotterVoiceCommand.STOP, SpotterCommandParser.parseCommand("stop"))
        assertEquals(SpotterVoiceCommand.STOP, SpotterCommandParser.parseCommand("that's it, done"))
        assertEquals(SpotterVoiceCommand.GO, SpotterCommandParser.parseCommand("जाओ", "hi-IN"))
        assertEquals(SpotterVoiceCommand.STOP, SpotterCommandParser.parseCommand("रुको", "hi-IN"))
        assertEquals(SpotterVoiceCommand.UNKNOWN, SpotterCommandParser.parseCommand("hmm"))
    }

    @Test
    fun dailyLogPersistsAndSummarizes() {
        val dir = Files.createTempDirectory("spotter-test").toFile()
        try {
            val store = SpotterStore(dir)
            val day = LocalDate.of(2026, 12, 26)
            store.append(SpotterSetRecord("squat", 1, 3, 12, 12, 28.0, false, 40f, 1000L, day.toString()))
            store.append(SpotterSetRecord("squat", 2, 3, 12, 8, 19.0, true, 40f, 2000L, day.toString()))
            store.append(SpotterSetRecord("push-up", 1, 3, 15, 15, 30.0, false, null, 3000L, day.toString()))
            val summary = store.summaryForDate(day)
            assertEquals(3, summary.totalSets)
            assertEquals(35, summary.totalReps)
            assertEquals(2 to 20, summary.byExercise["squat"])
            assertEquals(1 to 15, summary.byExercise["push-up"])
            assertTrue(store.readForDate(LocalDate.of(2026, 12, 25)).isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
    @Test
    fun missingCountsAreReportedInsteadOfDefaulted() {
        val missingBoth = SpotterCommandParser.parseConfigResult("squat")
        assertNull(missingBoth.config)
        assertEquals(setOf("sets", "reps"), missingBoth.missing)

        val missingReps = SpotterCommandParser.parseConfigResult("squat, 3 sets")
        assertNull(missingReps.config)
        assertEquals(setOf("reps"), missingReps.missing)

        val missingSets = SpotterCommandParser.parseConfigResult("squat, 12 reps")
        assertNull(missingSets.config)
        assertEquals(setOf("sets"), missingSets.missing)
    }

}
