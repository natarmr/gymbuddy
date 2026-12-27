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
        "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
        "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18,
        "nineteen" to 19, "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
    )
    private val numberPattern = "(?:twenty|thirty|forty)(?:[ -]+(?:one|two|three|four|five|six|seven|eight|nine))|" +
        "\\d+|" + NUMBER_WORDS.keys.joinToString("|")
    private val units = "sets?|reps?|repetitions?|count|kg|kilograms?|kilos?"

    data class ConfigParse(val config: SpotterConfig?, val missing: Set<String>)

    fun parseConfig(transcript: String): SpotterConfig? = parseConfigResult(transcript).config

    fun parseConfigResult(transcript: String): ConfigParse {
        val draft = parseDraft(transcript)
        return ConfigParse(draft.configOrNull(), draft.missing)
    }

    fun parseDraft(transcript: String): SpotterSetupDraft {
        val lower = normalize(transcript)
        val exercise = defaultRegistry.list().firstOrNull { def ->
            val names = listOf(def.name, def.name.replace('-', ' '), def.displayName().lowercase()) + def.aliases +
                if (def.name == "squat") listOf("squars") else emptyList()
            names.any { token ->
                listOf(token, "$token s", "${token}s").any {
                    Regex("\\b${Regex.escape(it.trim())}\\b").containsMatchIn(lower)
                }
            }
        }?.name
        val weight = Regex("(?<![\\d.\\-])(\\d+(?:\\.\\d+)?)\\s*(?:kg|kilograms?|kilos?)\\b")
            .find(lower)?.groupValues?.get(1)?.toFloatOrNull()?.takeIf { it > 0 && it.isFinite() }
        return SpotterSetupDraft(
            exercise = exercise,
            sets = extractCount(lower, listOf("sets", "set"))?.takeIf { it in 1..20 },
            reps = extractCount(lower, listOf("reps", "repetitions", "rep", "count"))?.takeIf { it in 1..50 },
            weightKg = weight,
            rawTranscript = transcript,
        )
    }

    private fun normalize(text: String): String = text.lowercase().replace('_', '-')
        .map { char -> if (char.isDigit()) char.digitToInt().digitToChar() else char }.joinToString("")

    private fun numberValue(token: String): Int? = token.toIntOrNull()
        ?: NUMBER_WORDS[token]
        ?: token.split(Regex("[ -]+")).takeIf { it.size == 2 }?.let { parts ->
            val tens = NUMBER_WORDS[parts[0]] ?: return@let null
            val ones = NUMBER_WORDS[parts[1]] ?: return@let null
            (tens + ones).takeIf { tens in listOf(20, 30, 40) && ones in 1..9 }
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

    fun extractCount(text: String, keywords: List<String>): Int? {
        val normalized = normalize(text)
        val labels = keywords.joinToString("|") { Regex.escape(it) }
        val before = Regex("(?<![\\w.\\-])($numberPattern)\\s*(?:$labels)\\b")
        // Do not steal a rep count for an unnumbered 'sets' label, or a weight for reps.
        val after = Regex("\\b(?:$labels)\\s*[:=]?\\s*($numberPattern)\\b(?!\\s*(?:$units)\\b)")
        val followedByUnit = Regex("^(?:$numberPattern)\\s*(?:$units)\\b")
        val reverseMatches = after.findAll(normalized).filterNot { match ->
            followedByUnit.containsMatchIn(normalized.substring(match.groups[1]!!.range.first))
        }
        val matches = before.findAll(normalized).toList() + reverseMatches.toList()
        val values = matches.map { numberValue(it.groupValues[1]) }
        return values.takeIf { it.isNotEmpty() && it.none { value -> value == null } }
            ?.filterNotNull()?.distinct()?.singleOrNull()
    }

    fun extractStandaloneCount(text: String): Int? {
        val normalized = normalize(text).trim().trimEnd('.', '!', '?')
        return Regex("^(?:please\\s+)?($numberPattern)(?:\\s+please)?$")
            .matchEntire(normalized)?.groupValues?.get(1)?.let(::numberValue)
    }
}
