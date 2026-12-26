package com.heracles.coach.data.spotter

import com.heracles.coach.core.exercises.defaultRegistry
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

@Serializable
private data class SttResponse(val transcript: String? = null)

/** Sarvam Saaras v4 REST transcription (≤30s WAV, 16 kHz mono PCM). */
class SarvamSttClient(
    private val apiKey: String,
    private val endpoint: String = "https://api.sarvam.ai/speech-to-text",
    private val languageCode: String = "unknown",
    private val connectionFactory: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection },
    private val timeoutMs: Int = 8000,
) {
    private val json = Json { ignoreUnknownKeys = true }
    var queryCount: Int = 0
        private set

    fun transcribe(wav: ByteArray): String? {
        if (apiKey.isBlank() || wav.size < 44) return null
        val boundary = "----Ascend${UUID.randomUUID()}"
        val body = buildMultipart(boundary, wav)
        return try {
            val conn = connectionFactory(endpoint)
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.setRequestProperty("api-subscription-key", apiKey)
            conn.doOutput = true
            conn.outputStream.use { it.write(body) }
            queryCount++
            if (conn.responseCode !in 200..299) return null
            val response = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            json.decodeFromString<SttResponse>(response).transcript?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun buildMultipart(boundary: String, wav: ByteArray): ByteArray {
        val keyterms = (defaultRegistry.list().flatMap { listOf(it.name, it.displayName()) } +
            listOf("go", "stop", "reps", "sets", "kg", "जाओ", "रुको", "शुरू", "पूरा"))
            .distinct().take(50)
            .joinToString(",", prefix = "[", postfix = "]") { "\"$it\"" }
        val out = ByteArrayOutputStream()
        fun part(name: String, value: String) {
            out.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
        }
        out.write(
            ("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"spotter.wav\"\r\n" +
                "Content-Type: audio/wav\r\n\r\n").toByteArray(),
        )
        out.write(wav)
        out.write("\r\n".toByteArray())
        part("model", "saaras:v4")
        part("language_code", languageCode)
        part("mode", "transcribe")
        part("keyterms", keyterms)
        out.write("--$boundary--\r\n".toByteArray())
        return out.toByteArray()
    }
}
