package com.heracles.coach.data.workout

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.data.pose.PoseFrame
import com.heracles.coach.data.pose.ReplayPoseSource
import com.heracles.coach.data.pose.SyntheticPoseFactory
import com.heracles.coach.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStreamReader
import java.nio.ByteBuffer

/** Phase 3 acceptance: deterministic per-rep verdicts and one cue per faulty rep. */
class Phase3GradingTest {
    @Test
    fun heraclesVideo1FixtureGradesWithoutFalseLowConfidence() {
        val text = requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/video1_knees.json"))
            .use { InputStreamReader(it, Charsets.UTF_8).readText() }
        val source = ReplayPoseSource.fromKneeJson(text)
        var nowMs = 0L
        val cancels = mutableListOf<Boolean>()
        val engine = WorkoutEngine(AppSettings(), source = "file", clockMs = { nowMs }) {
            cancels.add(true)
        }
        val verdicts = ArrayList<FormVerdict>()
        val cues = ArrayList<CueId>()
        for (i in 0 until source.frameCount) {
            val frame = source.estimatePose(ByteBuffer.allocate(0), 640, 480, 0, nowMs)
            val tick = engine.onPoseFrame(frame)
            if (tick.verdict != null) verdicts.add(tick.verdict!!)
            if (tick.cueRequest != null) cues.add(tick.cueRequest!!.cue)
            assertFalse("Low confidence replay frame must not emit a Wrong verdict", tick.verdict is FormVerdict.LowConfidence)
            nowMs += 1000L / 30
        }
        assertEquals("verdicts=$verdicts", 3, verdicts.size)
        assertTrue("video1 good reps must grade Correct", verdicts.all { it is FormVerdict.Correct })
        // Good reps speak every 3rd rep; missing detections produce a NO_PERSON cue.
        assertEquals("cues=$cues", listOf(CueId.CORRECT, CueId.NO_PERSON), cues)
        assertTrue("new descent must cancel stale audio", cancels.isNotEmpty())
    }

    @Test
    fun faultyRepGetsExactlyOneCorrectionAndNextRepCancelsIt() {
        var nowMs = 0L
        var cancelCount = 0
        val engine = WorkoutEngine(AppSettings(), source = "mock", clockMs = { nowMs }) {
            cancelCount++
        }
        val verdicts = ArrayList<FormVerdict>()
        val cues = ArrayList<CueId>()
        fun feed(angle: Double, lean: Double, frames: Int, dtMs: Long = 100L) {
            repeat(frames) {
                val tick = engine.onPoseFrame(PoseFrame(SyntheticPoseFactory.landmarks(angle, lean), 0.95f, nowMs))
                if (tick.verdict != null) verdicts.add(tick.verdict!!)
                if (tick.cueRequest != null) cues.add(tick.cueRequest!!.cue)
                nowMs += dtMs
            }
        }
        // Two faulty reps in a row, each tilted forward for >=4 frames.
        repeat(2) {
            feed(178.0, 2.0, 12)
            feed(95.0, 55.0, 10)
            feed(178.0, 2.0, 7)
        }
        assertEquals(2, verdicts.size)
        assertEquals(2, cues.size)
        assertEquals(listOf(CueId.WRONG_FORWARD_LEAN, CueId.WRONG_FORWARD_LEAN), cues)
        assertTrue("new descent must cancel in-flight audio", cancelCount >= 1)
        assertTrue("generation must advance on new rep start", engine.cueGeneration >= 2)
    }
}
