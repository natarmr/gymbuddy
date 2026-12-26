package com.heracles.coach.data.spotter

import com.heracles.coach.core.exercises.defaultRegistry

data class SpotterConfig(
    val exercise: String,
    val reps: Int,
    val sets: Int,
    val weightKg: Float? = null,
    val rawTranscript: String = "",
)

typealias SpotterVoiceCommand = com.heracles.coach.data.session.SessionCommand

/** Deterministic parsing of spoken Spotter commands — no LLM call needed. */
object SpotterCommandParser {
    private val NUMBER_WORDS = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "fifteen" to 15, "twenty" to 20,
    )

    data class ConfigParse(val config: SpotterConfig?, val missing: Set<String>)

    fun parseConfig(transcript: String): SpotterConfig? = parseConfigResult(transcript).config

    fun parseConfigResult(transcript: String): ConfigParse {
        val lower = transcript.lowercase().replace('_', '-')
        val exercise = defaultRegistry.list().firstOrNull { def ->
            val names = listOf(def.name, def.name.replace('-', ' '), def.displayName().lowercase()) + def.aliases
            names.any { token ->
                val variants = setOf(token, "$token s", "${token}s")
                variants.any { Regex("\\b${Regex.escape(it.trim())}\\b").containsMatchIn(lower) }
            }
        }?.name ?: return ConfigParse(null, setOf("exercise"))

        // Spoken order: workout, sets, reps, weight (e.g. "squats, 2 sets, 30 reps, 25kg").
        val sets = extractNumber(lower, listOf("sets", "set"))
        val reps = extractNumber(lower, listOf("reps", "repetitions", "rep", "count"))
        if (sets == null || reps == null) {
            val missing = buildSet { if (sets == null) add("sets"); if (reps == null) add("reps") }
            return ConfigParse(null, missing)
        }
        val weight = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:kg|kilograms?)\\b")
            .findAll(lower)
            .mapNotNull { it.groupValues[1].toFloatOrNull() }
            .firstOrNull { it > 0f }
        return ConfigParse(SpotterConfig(
            exercise = exercise,
            reps = reps.coerceIn(1, 50),
            sets = sets.coerceIn(1, 20),
            weightKg = weight,
            rawTranscript = transcript,
        ), emptySet())
    }

    private val GO_WORDS = listOf(
        "go", "start", "begin", "let's go", "जाओ", "शुरू", "চলো", "শুরু",
        "શરૂ", "ಪ್ರಾರಂಭಿಸಿ", "തുടങ്ങൂ", "सुरू", "ଆରମ୍ଭ", "ਸ਼ੁਰੂ", "தொடங்கு", "మొదలుపెట్టు",
    )
    private val STOP_WORDS = listOf(
        "stop", "done", "finish", "finished", "that's it", "end",
        "रुको", "पूरा", "शेष", "থামো", "শেষ", "થામો", "પૂરું",
        "ನಿಲ್ಲಿಸಿ", "ಮುಗಿದಿದೆ", "നിർത്തൂ", "पूर्ण", "ରୋକ", "ସମ୍ପୂର୍ଣ୍ଣ",
        "ਰੋਕੋ", "ਪੂਰਾ", "நிறுத்து", "முடிந்தது", "ఆగు", "పూర్తయింది",
    )

    private fun matchesWord(text: String, token: String): Boolean =
        if (token.all { it.code < 128 }) Regex("\\b${Regex.escape(token)}\\b").containsMatchIn(text)
        else text.contains(token)

    fun parseCommand(transcript: String, language: String = "en-IN"): SpotterVoiceCommand {
        val lower = transcript.lowercase()
        if (listOf("finish workout", "end workout", "finish session", "end session").any { matchesWord(lower, it) }) return SpotterVoiceCommand.FINISH
        if (listOf("pause", "hold on").any { matchesWord(lower, it) }) return SpotterVoiceCommand.PAUSE
        if (listOf("resume", "continue").any { matchesWord(lower, it) }) return SpotterVoiceCommand.RESUME
        if (listOf("new workout", "new session").any { matchesWord(lower, it) }) return SpotterVoiceCommand.NEW
        if (STOP_WORDS.any { matchesWord(lower, it) }) return SpotterVoiceCommand.STOP
        if (GO_WORDS.any { matchesWord(lower, it) }) return SpotterVoiceCommand.GO
        if (STOP_WORDS.any { matchesWord(lower, it) }) return SpotterVoiceCommand.STOP
        return SpotterVoiceCommand.UNKNOWN
    }

    fun extractCount(text: String, keywords: List<String>): Int? = extractNumber(text.lowercase(), keywords)

    fun extractStandaloneCount(text: String): Int? {
        val tokenPattern = ("\\d+|" + NUMBER_WORDS.keys.joinToString("|")).toRegex()
        val matches = tokenPattern.findAll(text.lowercase()).toList()
        if (matches.size != 1) return null
        val token = matches.single().value
        return token.toIntOrNull() ?: NUMBER_WORDS[token]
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
