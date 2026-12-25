package com.heracles.coach.data.spotter

import com.heracles.coach.core.exercises.defaultRegistry

data class SpotterConfig(
    val exercise: String,
    val reps: Int,
    val sets: Int,
    val weightKg: Float? = null,
    val rawTranscript: String = "",
)

enum class SpotterVoiceCommand { GO, STOP, UNKNOWN }

/** Deterministic parsing of spoken Spotter commands — no LLM call needed. */
object SpotterCommandParser {
    private val NUMBER_WORDS = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "fifteen" to 15, "twenty" to 20,
    )

    fun parseConfig(transcript: String): SpotterConfig? {
        val lower = transcript.lowercase().replace('_', '-')
        val exercise = defaultRegistry.list().firstOrNull { def ->
            val names = listOf(def.name, def.name.replace('-', ' '), def.displayName().lowercase()) + def.aliases
            names.any { token ->
                val variants = setOf(token, "$token s", "${token}s")
                variants.any { Regex("\\b${Regex.escape(it.trim())}\\b").containsMatchIn(lower) }
            }
        }?.name ?: return null

        val reps = extractNumber(lower, listOf("reps", "repetitions", "rep", "count")) ?: 12
        val sets = extractNumber(lower, listOf("sets", "set")) ?: 3
        val weight = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:kg|kilograms?)\\b")
            .findAll(lower)
            .mapNotNull { it.groupValues[1].toFloatOrNull() }
            .firstOrNull { it > 0f }
        return SpotterConfig(
            exercise = exercise,
            reps = reps.coerceIn(1, 50),
            sets = sets.coerceIn(1, 20),
            weightKg = weight,
            rawTranscript = transcript,
        )
    }

    fun parseCommand(transcript: String): SpotterVoiceCommand {
        val lower = transcript.lowercase()
        if (Regex("\\b(go|start|begin|let'?s go)\\b").containsMatchIn(lower)) return SpotterVoiceCommand.GO
        if (Regex("\\b(stop|done|finish|finished|that'?s it|end)\\b").containsMatchIn(lower)) return SpotterVoiceCommand.STOP
        return SpotterVoiceCommand.UNKNOWN
    }

    private fun extractNumber(text: String, keywords: List<String>): Int? {
        for (key in keywords) {
            val pattern = Regex("(\\d+|${NUMBER_WORDS.keys.joinToString("|")})\\s*(?:$key)\\b")
            pattern.find(text)?.let { match ->
                val token = match.groupValues[1]
                return token.toIntOrNull() ?: NUMBER_WORDS[token]
            }
            val reverse = Regex("\\b(?:$key)\\s*(\\d+|${NUMBER_WORDS.keys.joinToString("|")})\\b")
            reverse.find(text)?.let { match ->
                val token = match.groupValues[1]
                return token.toIntOrNull() ?: NUMBER_WORDS[token]
            }
        }
        return null
    }
}
