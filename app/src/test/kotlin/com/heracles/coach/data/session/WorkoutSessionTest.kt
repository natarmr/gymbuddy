package com.heracles.coach.data.session

import com.heracles.coach.data.spotter.SpotterCommandParser
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files
import java.io.File

class WorkoutSessionTest {
    @Test fun pauseExcludesRestAndResumePreservesTime() {
        var time = 100L
        val clock = ActiveSetClock { time }
        clock.reset()
        time += 2500
        clock.pause()
        clock.pause()
        time += 60000
        assertEquals(2500L, clock.elapsedMs())
        clock.resume()
        clock.resume()
        time += 1500
        assertEquals(4000L, clock.elapsedMs())
        clock.reset()
        assertEquals(0L, clock.elapsedMs())
    }

    @Test fun distinguishesEndingASetFromEndingAWorkout() {
        assertEquals(SessionCommand.STOP, SpotterCommandParser.parseCommand("stop"))
        assertEquals(SessionCommand.FINISH, SpotterCommandParser.parseCommand("finish workout"))
        assertEquals(SessionCommand.PAUSE, SpotterCommandParser.parseCommand("pause"))
        assertEquals(SessionCommand.RESUME, SpotterCommandParser.parseCommand("resume"))
        assertEquals(SessionCommand.NEW, SpotterCommandParser.parseCommand("new workout"))
        assertEquals(SessionCommand.STOP, SpotterCommandParser.parseCommand("go no stop"))
    }

    @Test fun historySurvivesReopeningAndReadsLegacyRecordsAcrossDates() {
        val directory = Files.createTempDirectory("workout-history").toFile()
        try {
            File(directory, "2026-12-25.jsonl").writeText("""{"exercise":"squat","setIndex":1,"totalSets":1,"targetReps":10,"actualReps":8,"durationSec":20.0,"completedEarly":true,"timestampMs":1,"day":"2026-12-25"}
malformed
""")
            WorkoutHistory(directory).append(WorkoutSetRecord("squat", 1, 1, 12, 12, 30.0, false, null, 2, "2026-12-26", "session-1", "trainer"))
            val records = WorkoutHistory(directory).readAll()
            assertEquals(2, records.size)
            assertEquals("", records.first().sessionId)
            assertEquals("spotter", records.first().source)
            assertEquals("trainer", records.last().source)
            assertEquals("session-1", records.last().sessionId)
        } finally { directory.deleteRecursively() }
    }
}
