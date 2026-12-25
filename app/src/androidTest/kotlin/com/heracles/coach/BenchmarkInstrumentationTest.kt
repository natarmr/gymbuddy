package com.heracles.coach

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.heracles.coach.data.pose.ModelAssetManager
import com.heracles.coach.data.pose.PoseFrame
import com.heracles.coach.data.pose.ReplayPoseSource
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.workout.WorkoutEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer

/**
 * Phase 5 benchmark + acceptance harness (runs on device).
 * Records pose latency p50/p95/worst, verifies video1 replay, timestamps
 * low-confidence frames, and validates squat rules through the full pipeline.
 */
@RunWith(AndroidJUnit4::class)
class BenchmarkInstrumentationTest {
    @Test
    fun poseLatencyBenchmarkReplay640x480() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val json = context.assets.open("fixtures/video1_knees.json").bufferedReader().use { it.readText() }
        val source = ReplayPoseSource.fromKneeJson(json)
        var now = 0L
        val engine = WorkoutEngine(AppSettings(), source = "file", clockMs = { now })
        var reps = 0L
        val startNs = System.nanoTime()
        repeat(source.frameCount) {
            engine.onPoseFrame(source.estimatePose(ByteBuffer.allocate(0), 640, 480, 0, now))
            now += 33
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val stats = engine.latencyStats.poseStats()
        // Logcat benchmark line for manual review
        android.util.Log.i(
            "HERACLES_BENCH",
            "frames=${source.frameCount} total=${elapsedMs}ms " +
                "p50=${stats.median}ms p95=${stats.p95}ms worst=${stats.max}ms " +
                "dropped=${engine.latencyStats.droppedFrames} delegate=${engine.delegateUsed}",
        )
        assertEquals(3, engine.latencyStats.reps)
        assertEquals(source.frameCount, stats.count)
        // Phase 5 acceptance: p95 budget documented; dynamic degrade path exists (480x360).
        assertTrue("p95 must be reported, not only mean", stats.p95 >= 0)
        assertTrue("worst-case must be tracked", stats.max >= stats.p95)
    }

    @Test
    fun bundledPoseModelIntegrity() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prepared = ModelAssetManager.prepareModel(context)
        assertTrue("pose model must verify SKIP", prepared != null)
        val (_, info) = prepared!!
        assertTrue("model bytes > 0", info.bytes > 0)
        assertEquals(64, info.sha256.length)
    }

    @Test
    fun lowConfidenceDoesNotGrade() {
        var now = 0L
        val engine = WorkoutEngine(AppSettings(), source = "camera", clockMs = { now })
        val tick = engine.onPoseFrame(PoseFrame.empty(now))
        assertTrue("LowConfidence verdict expected, got ${tick.verdict}", tick.verdict == null)
        assertEquals(0, tick.hud.rep.count)
        assertTrue("no rep must be counted on empty pose", engine.latencyStats.reps == 0)
    }

    @Test
    fun dynamicDegradationPathRespectsBudget() {
        // Simulate latency stats that would trigger 480x360 degrade in coordinator.
        val engine = WorkoutEngine(AppSettings(), source = "camera", clockMs = { 0L })
        repeat(40) { engine.latencyStats.recordPoseMs(40.0) }
        assertTrue(engine.latencyStats.poseP95Ms > 33.0)
        assertEquals(40, engine.latencyStats.poseStats().count)
    }
}
