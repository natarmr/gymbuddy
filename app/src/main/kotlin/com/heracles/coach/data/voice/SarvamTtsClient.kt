package com.heracles.coach.data.voice

import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.settings.SarvamModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

@Serializable
private data class TtsRequest(
    val text: String,
    val model: String,
    val language_code: String,
    val speaker: String? = null,
    val pace: Double = 1.25,
    val temperature: Double = 0.6,
    val speech_sample_rate: Int = 22050,
    val output_audio_codec: String = "wav",
)

@Serializable
private data class TtsResponse(val audios: List<String> = emptyList())

/**
 * Sarvam Bulbul TTS only: deterministic static text in, WAV bytes out.
 * Serialized on the caller's voice executor; cache hits make zero network calls.
 */
class SarvamTtsClient(
    private val settings: AppSettings,
    endpoint: String = "https://api.sarvam.ai/text-to-speech",
    private val connectionFactory: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection },
    private val timeoutMs: Int = 8000,
) {
    private val endpoint = endpoint
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    var queryCount: Int = 0
        private set
    /** Last Sarvam error message, for the Settings "Test voice" diagnostics. */
    var lastError: String = ""
        private set

    /** Omit a blank speaker so the server selects the correct model default. */
    fun resolveSpeaker(speaker: SpeakerId): String? = speaker.value.trim().takeIf { it.isNotEmpty() }

    /** Returns an existing cached WAV or synthesizes and caches one on a cache miss. */
    fun synthesize(text: String, language: String, speaker: SpeakerId, cacheFile: File): File? {
        if (settings.sarvamApiKey.isBlank() || settings.sarvamMode == com.heracles.coach.data.settings.SarvamMode.OFF) {
            lastError = "No API key or TTS disabled"
            return null
        }
        if (cacheFile.exists() && runCatching { PcmWav.decode(cacheFile.readBytes()) != null }.getOrDefault(false)) {
            lastError = ""
            return cacheFile
        }
        // Never silently substitute a different persona — the user's chosen voice must be used.
        val result = trySynthesize(text, language, resolveSpeaker(speaker), cacheFile)
        if (result == null) {
            android.util.Log.w("AscendTTS", "Sarvam synthesis failed: $lastError")
        } else {
            lastError = ""
        }
        return result
    }

    private fun trySynthesize(text: String, language: String, speaker: String?, cacheFile: File): File? {
        return try {
        val body = json.encodeToString(
            TtsRequest.serializer(),
            TtsRequest(
                text = text,
                model = settings.sarvamModel.wire,
                language_code = language,
                speaker = speaker,
                speech_sample_rate = settings.sarvamSampleRate,
                pace = settings.speechPace,
            ),
        )
        val conn = connectionFactory(endpoint)
        try {
        conn.requestMethod = "POST"
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("api-subscription-key", settings.sarvamApiKey)
        conn.doOutput = true
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        queryCount++
        if (conn.responseCode !in 200..299) {
            val errorBody = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() } }.getOrNull()
            lastError = "HTTP ${conn.responseCode}: ${errorBody?.take(300) ?: "unknown error"}"
            android.util.Log.w("AscendTTS", lastError)
            return null
        }
        val response = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val encoded = json.decodeFromString<TtsResponse>(response).audios.firstOrNull()
            ?: run { lastError = "Sarvam returned no audio"; return null }
        val wav = Base64.getDecoder().decode(encoded)
        if (PcmWav.decode(wav) == null) {
            lastError = "Sarvam returned unsupported or empty WAV audio"
            return null
        }
        cacheFile.parentFile?.mkdirs()
        val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
        tmp.writeBytes(wav)
        if (!tmp.renameTo(cacheFile)) {
            tmp.delete()
            return null
        }
        cacheFile
        } finally { conn.disconnect() }
        } catch (error: Exception) {
            lastError = when (error) {
                is java.net.SocketTimeoutException -> "Sarvam request timed out. Try again."
                is IOException -> "Could not connect to Sarvam. Check your connection."
                else -> "Could not decode Sarvam audio response."
            }
            null
        }
    }

    /** Cache key from model/voice/language/sample rate/normalized text. */
    fun cacheKey(text: String): String = settings.voiceCacheKey(text)

    val model: SarvamModel get() = settings.sarvamModel
}
