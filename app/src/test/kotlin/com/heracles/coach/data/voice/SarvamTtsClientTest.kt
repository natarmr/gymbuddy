package com.heracles.coach.data.voice

import com.heracles.coach.data.FakeHttpURLConnection
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.settings.SarvamMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URL
import java.nio.file.Files
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger

class SarvamTtsClientTest {
    private fun fakeWav(): ByteArray = com.heracles.coach.data.spotter.VoiceCapture.pcmToWav(ByteArray(64))

    @Test
    fun synthesizesAndCachesBulbulV4Audio() {
        val calls = AtomicInteger()
        var capturedBody = ""
        var capturedKey: String? = null
        val reply = """{"audios":["${Base64.getEncoder().encodeToString(fakeWav())}"]}"""
        val dir = Files.createTempDirectory("sarvam-tts-test").toFile()
        try {
            val client = SarvamTtsClient(
                AppSettings(sarvamMode = SarvamMode.LIVE_FALLBACK, sarvamApiKey = "test-key"),
                endpoint = "https://example.invalid/tts",
                connectionFactory = { url ->
                    FakeHttpURLConnection(URL(url), 200, reply) { conn ->
                        calls.incrementAndGet()
                        capturedBody = conn.requestBody()
                        capturedKey = conn.getRequestProperty("api-subscription-key")
                    }
                },
            )
            val key = client.cacheKey("Correct. Push through your heels.")
            val cacheFile = File(dir, "${key.hashCode()}.wav")
            val cached = client.synthesize("Correct. Push through your heels.", "en-IN", SpeakerId(""), cacheFile)
            assertEquals(cacheFile, cached)
            assertTrue(cacheFile.exists())
            assertTrue(capturedBody.contains("\"model\":\"bulbul:v4-pro\""))
            assertTrue(capturedBody.contains("\"language_code\":\"en-IN\""))
            assertEquals("test-key", capturedKey)
            assertTrue(!capturedBody.contains("\"speaker\""))
            // Cache hit: no additional network call
            client.synthesize("Correct. Push through your heels.", "en-IN", SpeakerId(""), cacheFile)
            assertEquals(1, calls.get())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun ttsFailureReturnsNullAndAllowsFallback() {
        val dir = Files.createTempDirectory("sarvam-tts-fail").toFile()
        try {
            val client = SarvamTtsClient(
                AppSettings(sarvamMode = SarvamMode.LIVE_FALLBACK, sarvamApiKey = "key"),
                endpoint = "https://example.invalid/tts",
                connectionFactory = { url -> FakeHttpURLConnection(URL(url), 429, "") },
            )
            assertNull(client.synthesize("Depth short.", "en-IN", SpeakerId(""), File(dir, "miss.wav")))
            assertNull(client.synthesize("Depth short.", "en-IN", SpeakerId(""), File(dir, "miss2.wav")))
        } finally {
            dir.deleteRecursively()
        }
    }
    @Test
    fun defaultsAreResolvedByServerForEveryModel() {
        com.heracles.coach.data.settings.SarvamModel.entries.forEach { model ->
            val client = SarvamTtsClient(AppSettings(sarvamModel = model))
            assertNull(client.resolveSpeaker(SpeakerId("")))
            assertEquals("chosen_voice", client.resolveSpeaker(SpeakerId("chosen_voice")))
        }
    }

    @Test
    fun malformedAudioIsNotCachedAndReportsTheProblem() {
        val dir = Files.createTempDirectory("sarvam-bad-audio").toFile()
        try {
            val reply = """{"audios":["${Base64.getEncoder().encodeToString("bad audio".toByteArray())}"]}"""
            val client = SarvamTtsClient(AppSettings(sarvamApiKey = "key"),
                connectionFactory = { url -> FakeHttpURLConnection(URL(url), 200, reply) })
            val file = File(dir, "bad.wav")
            assertNull(client.synthesize("test", "ml-IN", SpeakerId(""), file))
            assertTrue(!file.exists())
            assertTrue(client.lastError.contains("WAV"))
        } finally { dir.deleteRecursively() }
    }

}
