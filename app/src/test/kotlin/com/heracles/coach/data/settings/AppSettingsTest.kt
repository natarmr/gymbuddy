package com.heracles.coach.data.settings

import com.heracles.coach.core.exercises.Strictness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {
    @Test
    fun apiKeyNeverAppearsInToStringOrSafeMap() {
        val settings = AppSettings(sarvamApiKey = "sk-supersecretkeyvalue12345")
        assertFalse(settings.toString().contains("supersecret"))
        assertFalse(settings.safeMap().toString().contains("supersecret"))
        assertEquals(true, settings.safeMap()["has_sarvam_key"])
    }

    @Test
    fun voiceCacheKeyIncludesModelVoiceLanguageRateAndText() {
        val settings = AppSettings()
        val key = settings.voiceCacheKey("  Correct. Push through your heels. ")
        assertEquals(
            "bulbul:v4-pro|voice-v2|server-default|en-IN|22050|1.25|correct. push through your heels.",
            key,
        )
        assertFalse(key.contains("sk-"))
    }

    @Test
    fun defaultSettingsStayOfflineAndSquatValidated() {
        val settings = AppSettings()
        assertEquals("squat", settings.exercise)
        assertEquals(Strictness.NORMAL, settings.strictness)
        assertEquals(SarvamMode.LIVE_FALLBACK, settings.sarvamMode)
        assertEquals(SarvamModel.BULBUL_V4_PRO, settings.sarvamModel)
        assertEquals("deepseekv4.1-flash-1214", settings.cloudVerifierModel)
        assertTrue(settings.cloudVerificationEnabled)
        assertEquals(640, settings.analysisWidth)
        assertEquals(480, settings.analysisHeight)
        assertTrue(settings.minPoseDetectionConfidence in 0f..1f)
    }
}
