package com.heracles.coach.data.cloud

import com.heracles.coach.data.settings.AppSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Optional post-local verification boundary. Slow/failed calls never block grading. */
interface CloudVerifier {
    fun verify(request: VerificationRequest): VerificationResult?
}

@Serializable
private data class ChatMessage(val role: String, val content: String)

@Serializable
private data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val temperature: Double = 0.0,
)

@Serializable
private data class ChatResponse(val choices: List<Choice>? = null) {
    @Serializable
    data class Choice(val message: Message? = null)

    @Serializable
    data class Message(val content: String? = null)
}

/**
 * Sends only locally computed rep numbers to the user-configured cloud model
 * and parses the structured JSON verdict. Serialized by the caller's voice
 * executor; never sends frames, video, audio, or keys in the body.
 */
class SarvamCloudVerifier(
    private val settings: AppSettings,
    private val connectionFactory: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection },
    private val cacheSize: Int = 32,
) : CloudVerifier {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = LinkedHashMap<String, VerificationResult?>()
    var queryCount: Int = 0
        private set

    private val systemPrompt = """
        You are a general workout form verifier for basic exercises (squat, bicep-curl,
        push-up, overhead-press, plank). Given deterministic rep features and ALL locally
        computed joint angles in degrees, judge using the appropriate angle ranges for the
        named exercise (knee for squat, elbow for curl/push-up/press, body_line for plank,
        plus torso_lean_deg and tempo as relevant). Do not assume squat thresholds for
        other exercises. Respond with ONLY a JSON object with keys:
        verdict ("Correct" or "Wrong"), whats_right (array of short strings),
        whats_wrong (array of short strings), correction (one short actionable correction
        under 10 words, or spoken_cue). Never make medical, diagnostic, or injury-prevention claims.
    """.trimIndent()

    override fun verify(request: VerificationRequest): VerificationResult? {
        if (!settings.cloudVerificationEnabled ||
            settings.cloudVerifierEndpoint.isBlank() ||
            settings.cloudVerifierModel.isBlank() ||
            settings.sarvamApiKey.isBlank()
        ) return null

        val cacheKey = sha256(
            listOf(
                settings.cloudVerifierEndpoint,
                settings.cloudVerifierModel,
                json.encodeToString(VerificationRequest.serializer(), request),
            ).joinToString("|")
        )
        synchronized(cache) {
            if (cache.containsKey(cacheKey)) return cache[cacheKey]
            if (cache.size >= cacheSize) cache.remove(cache.keys.first())
        }

        val result = try {
            val body = json.encodeToString(
                ChatRequest.serializer(),
                ChatRequest(
                    model = settings.cloudVerifierModel,
                    messages = listOf(
                        ChatMessage("system", systemPrompt),
                        ChatMessage("user", json.encodeToString(VerificationRequest.serializer(), request)),
                    ),
                ),
            )
            val conn = connectionFactory(settings.cloudVerifierEndpoint)
            conn.requestMethod = "POST"
            conn.connectTimeout = settings.cloudVerificationTimeoutMs.toInt()
            conn.readTimeout = settings.cloudVerificationTimeoutMs.toInt()
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            // Key is only ever placed in a header, never in the body or logs.
            conn.setRequestProperty(
                settings.cloudVerifierHeader.ifBlank { "api-subscription-key" },
                settings.sarvamApiKey,
            )
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            queryCount++
            if (conn.responseCode !in 200..299) return null
            val response = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val content = runCatching {
                json.decodeFromString<ChatResponse>(response).choices?.firstOrNull()?.message?.content
            }.getOrNull() ?: response
            StructuredVerdictParser.parse(content)
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        synchronized(cache) { cache[cacheKey] = result }
        return result
    }

    private fun sha256(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
