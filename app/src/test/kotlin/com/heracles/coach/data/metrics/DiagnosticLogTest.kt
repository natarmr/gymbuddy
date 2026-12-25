package com.heracles.coach.data.metrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLogTest {
    @Test
    fun percentileAndStatsIncludeWorstCase() {
        assertEquals(0.0, percentile(emptyList(), 0.95), 1e-6)
        assertEquals(10.0, percentile(listOf(10.0), 0.95), 1e-6)
        assertEquals(15.0, percentile(listOf(10.0, 20.0, 30.0), 0.25), 1e-6)
        assertEquals(25.0, percentile(listOf(10.0, 20.0, 30.0), 0.75), 1e-6)
        val stats = Stats.fromValues(listOf(12.0, 15.0, 40.0))
        assertEquals(40.0, stats.max, 1e-6)
        assertEquals(15.0, stats.median, 1e-6)
        assertEquals(37.5, stats.p95, 1e-6)
    }

    @Test
    fun latencyStatsAreBoundedAndTrackDrops() {
        val stats = LatencyStats(capacity = 4)
        for (i in 1..10) stats.recordPoseMs(i.toDouble())
        assertEquals(4, stats.poseStats().count)
        assertEquals(10.0, stats.worstPoseMs, 1e-6)
        repeat(3) { stats.recordDroppedFrame() }
        stats.recordFrameAgeMs(55)
        stats.recordFrameAgeMs(12)
        assertEquals(3L, stats.droppedFrames)
        assertEquals(55L, stats.worstFrameAgeMs)
        assertEquals(12L, stats.frameAgeMs)
    }

    @Test
    fun redactorRemovesSecretKeysAndValuePatterns() {
        val redacted = Redactor.redact(
            mapOf(
                "api_subscription_key" to "do-not-log",
                "SARVAM_API_KEY" to "do-not-log",
                "authorization" to "Bearer abcdefghijklmnopqrstuvwxyz",
                "message" to "key sk-ABCDEFGHIJKLMNOPQRST token eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0In0.signature",
                "delegate" to "GPU",
                "reps" to 3,
            ),
        ) as Map<*, *>
        assertEquals("[REDACTED]", redacted["api_subscription_key"])
        assertEquals("[REDACTED]", redacted["SARVAM_API_KEY"])
        assertEquals("[REDACTED]", redacted["authorization"])
        assertEquals("GPU", redacted["delegate"])
        assertEquals(3, redacted["reps"])
        val message = redacted["message"] as String
        assertFalse(message.contains("sk-ABCDEFGHIJKLMNOPQRST"))
        assertFalse(message.contains("eyJhbGci"))
    }

    @Test
    fun diagnosticExportIsRedactedJsonl() {
        val log = DiagnosticLog()
        log.logRep(mapOf("rep_index" to 1, "depth_deg" to 83.0, "api_key" to "leak-me"))
        log.logSnapshot(DiagnosticSnapshot(delegate = "GPU", poseP95Ms = 18.4, voiceSource = "CACHED_SARVAM"))
        val jsonl = log.toJsonL()
        val lines = jsonl.split("\n")
        assertEquals(2, lines.size)
        assertFalse(jsonl.contains("leak-me"))
        assertTrue(lines[0].contains("\"api_key\":\"[REDACTED]\""))
        assertTrue(lines[1].contains("\"delegate\":\"GPU\""))
    }
}
