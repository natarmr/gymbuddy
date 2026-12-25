package com.heracles.coach.data.cloud

import com.heracles.coach.core.feedback.CueCatalog
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.RepFeatures
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Deterministic rep numbers + full locally computed angle snapshot.
 * Never contains frames, video, audio, landmarks, or API keys.
 */
@Serializable
data class VerificationRequest(
    val exercise: String,
    val repIndex: Int,
    val exerciseStatus: String = "VALIDATED",
    val trackedAngle: String = "knee",
    /** All locally computed angles in degrees (knee, hip, elbow, body_line, torso_lean_deg, ...). */
    val angles: Map<String, Float> = emptyMap(),
    val depthDeg: Float,
    val tempoSec: Float,
    val torsoLeanDeg: Float,
    val kneeDriftDeg: Float? = null,
    val valid: Boolean = true,
    val confidence: Float = 1f,
    val localVerdict: String,
) {
    companion object {
        fun from(
            features: RepFeatures,
            localVerdict: FormVerdict,
            angles: Map<String, Double> = emptyMap(),
            trackedAngle: String = "knee",
            exerciseStatus: String = "VALIDATED",
        ): VerificationRequest = VerificationRequest(
            exercise = features.exercise,
            repIndex = features.repIndex,
            exerciseStatus = exerciseStatus,
            trackedAngle = trackedAngle,
            angles = angles.mapValues { (_, v) -> v.toFloat() },
            depthDeg = features.depthDeg,
            tempoSec = features.tempoSec,
            torsoLeanDeg = features.torsoLeanDeg,
            kneeDriftDeg = features.kneeDriftDeg,
            valid = features.valid,
            confidence = features.confidence,
            localVerdict = when (localVerdict) {
                FormVerdict.Correct -> "Correct"
                is FormVerdict.Wrong -> "Wrong:${localVerdict.cue.name}"
                FormVerdict.LowConfidence -> "LowConfidence"
            },
        )
    }
}

@Serializable
data class CloudVerdictPayload(
    val verdict: String? = null,
    val whats_right: List<String> = emptyList(),
    val whats_wrong: List<String> = emptyList(),
    val correction: String? = null,
    val spoken_cue: String? = null,
)

data class VerificationResult(
    val verdictLabel: String,
    val whatsRight: List<String>,
    val whatsWrong: List<String>,
    val correction: String,
)

/** Tolerant parser for the cloud model's structured-JSON reply. */
object StructuredVerdictParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String, maxCorrectionWords: Int = CueCatalog.MAX_WORDS): VerificationResult? {
        val cleaned = raw.trim()
            .removePrefix("```json").removePrefix("```JSON").removePrefix("```")
            .removeSuffix("```").trim()
        val start = cleaned.indexOfFirst { it == '{' }
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val payload = runCatching {
            json.decodeFromString<CloudVerdictPayload>(cleaned.substring(start, end + 1))
        }.getOrNull() ?: return null
        val correction = clipWords(payload.spoken_cue ?: payload.correction ?: "", maxCorrectionWords)
        if (correction.isEmpty()) return null
        return VerificationResult(
            verdictLabel = payload.verdict?.trim()?.takeIf { it.isNotEmpty() } ?: "Unspecified",
            whatsRight = payload.whats_right.map(::sanitize).filter(String::isNotEmpty).take(4),
            whatsWrong = payload.whats_wrong.map(::sanitize).filter(String::isNotEmpty).take(4),
            correction = correction,
        )
    }

    private fun clipWords(text: String, maxWords: Int): String {
        val words = sanitize(text).split(Regex("\\s+")).filter(String::isNotEmpty)
        return words.take(maxOf(1, maxWords)).joinToString(" ")
    }

    private fun sanitize(text: String): String =
        text.filter { it.isLetterOrDigit() || it in " .,!?-°'" }.trim()
}
