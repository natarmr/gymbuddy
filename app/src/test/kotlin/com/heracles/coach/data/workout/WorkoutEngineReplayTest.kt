package com.heracles.coach.data.workout

import com.heracles.coach.core.model.CueId
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.data.pose.PoseFrame
import com.heracles.coach.data.pose.ReplayPoseSource
import com.heracles.coach.data.pose.SyntheticPoseFactory
import com.heracles.coach.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.InputStreamReader
import java.nio.ByteBuffer

class WorkoutEngineReplayTest {
    @Test
    fun video1ReplayProducesThreeCompletedReps() {
        val text = requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/video1_knees.json"))
            .use { InputStreamReader(it, Charsets.UTF_8).readText() }
        val source = ReplayPoseSource.fromKneeJson(text)
        var nowMs = 0L
        val engine = WorkoutEngine(AppSettings(), source = "file", clockMs = { nowMs })
        var reps = 0
        var cues = 0
        for (i in 0 until source.frameCount) {
            val frame = source.estimatePose(ByteBuffer.allocate(0), 640, 480, 0, nowMs)
            val tick = engine.onPoseFrame(frame)
            if (tick.repCompleted) reps++
            if (tick.cue?.cue != null) cues++
            nowMs += 1000L / 30
        }
        assertEquals(3, reps)
        assertEquals(3, engine.latencyStats.reps)
        assertTrue("cue policy must suppress chatter", cues <= reps)
        assertEquals(3, engine.diagnosticSnapshot("test", "test").reps)
    }

    @Test
    fun lowConfidenceFramesNeverGradeAsWrong() {
        var nowMs = 0L
        val engine = WorkoutEngine(AppSettings(), source = "camera", clockMs = { nowMs })
        repeat(6) { i ->
            val tick = engine.onPoseFrame(PoseFrame.empty(nowMs))
            assertEquals(0, tick.hud.rep.count)
            assertTrue(tick.verdict == null)
            // No-person latch: first empty frame speaks, subsequent frames stay silent until a person returns.
            if (i == 0) assertEquals(CueId.NO_PERSON, tick.cue?.cue)
            else assertTrue("latch must suppress repeat no-person cue", tick.cue?.cue == null)
            nowMs += 2000L
        }
    }

    @Test
    fun syntheticGoodAndBadRepsProduceDeterministicVerdicts() {
        var nowMs = 0L
        val engine = WorkoutEngine(AppSettings(), source = "mock", clockMs = { nowMs })
        val verdicts = ArrayList<FormVerdict>()
        val cues = ArrayList<CueId?>()
        fun feed(angle: Double, lean: Double, frames: Int, dtMs: Long = 100L) {
            repeat(frames) {
                val landmarks = SyntheticPoseFactory.landmarks(angle, lean)
                val tick = engine.onPoseFrame(PoseFrame(landmarks, 0.95f, nowMs))
                if (tick.verdict != null) {
                    verdicts.add(tick.verdict!!)
                    cues.add(tick.cue?.cue)
                }
                nowMs += dtMs
            }
        }
        // Good rep: 1.3s down/up with upright torso
        feed(178.0, 2.0, 12)
        feed(95.0, 8.0, 7)
        feed(178.0, 2.0, 7)
        // Bad rep: forward lean 55° for >=4 frames
        feed(178.0, 2.0, 12)
        feed(95.0, 55.0, 10)
        feed(178.0, 2.0, 7)

        assertEquals(2, verdicts.size)
        assertEquals(FormVerdict.Correct, verdicts[0])
        assertEquals(FormVerdict.Wrong(CueId.WRONG_FORWARD_LEAN), verdicts[1])
        assertEquals(CueId.CORRECT, cues[0])
        assertEquals(CueId.WRONG_FORWARD_LEAN, cues[1])
    }
}
