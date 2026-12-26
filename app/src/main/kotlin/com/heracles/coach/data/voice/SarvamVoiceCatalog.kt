package com.heracles.coach.data.voice

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Serializable
private data class ErrorEnvelope(val error: ErrorMessage? = null)
@Serializable
private data class ErrorMessage(val message: String? = null)

/**
 * Discovers the speaker IDs Sarvam actually accepts for a given Bulbul model.
 * Sarvam's 400 response for an unknown speaker lists all valid speakers for that model.
 */
object SarvamVoiceCatalog {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

    fun parseSpeakers(message: String): List<String> = message.substringAfter(" are:", "")
        .split(",").map { it.trim().trimEnd('.') }
        .filter { it.matches(Regex("[a-z0-9_]+")) }.distinct()

    fun fetchSpeakers(apiKey: String, model: String,
        connectionFactory: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection },
    ): List<String> {
        if (apiKey.isBlank()) return emptyList()
        cache[model]?.let { return it }
        return try {
            val conn = connectionFactory("https://api.sarvam.ai/text-to-speech")
            try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("api-subscription-key", apiKey)
            conn.doOutput = true
            val body = """{"text":"hi","model":"$model","language_code":"en-IN","speaker":"__ascend_probe__"}"""
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val message = runCatching { json.decodeFromString<ErrorEnvelope>(text).error?.message }
                .getOrNull() ?: ""
            val speakers = parseSpeakers(message)
            if (speakers.isNotEmpty()) cache[model] = speakers
            speakers
            } finally { conn.disconnect() }
        } catch (_: IOException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    fun cached(model: String): List<String> = cache[model] ?: emptyList()
}
