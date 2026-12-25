package com.heracles.coach.data.cloud

import com.heracles.coach.core.exercises.ExerciseSignals
import com.heracles.coach.core.feedback.CueCatalog
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.RepFeatures
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Exercise-specific deterministic signals only. E.g. push-up sends elbow angles,
 * body-line, head/shoulder height; squat sends knee/hip/torso lean — never a
 * generic dump of every angle, and never frames, video, audio, or API keys.
 */
@Serializable
data class VerificationRequest(
    val exercise: String,
    val repIndex: Int,
    val exerciseStatus: String = "VALIDATED",
    val trackedAngle: String = "knee",
    val signals: Map<String, Float> = emptyMap(),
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
            signals = ExerciseSignals.signalsOnly(
                exercise = features.exercise,
                angles = angles,
                depthDeg = features.depthDeg,
                tempoSec = features.tempoSec,
            ),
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
