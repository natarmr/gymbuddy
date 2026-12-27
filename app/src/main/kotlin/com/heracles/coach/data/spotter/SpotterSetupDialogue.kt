package com.heracles.coach.data.spotter

/** A partial spoken setup has no invented counts and is never a runnable config. */
data class SpotterSetupDraft(
    val exercise: String? = null,
    val sets: Int? = null,
    val reps: Int? = null,
    val weightKg: Float? = null,
    val rawTranscript: String = "",
) {
    val missing: Set<String> get() = buildSet {
        if (exercise == null) add("exercise")
        if (sets == null) add("sets")
        if (reps == null) add("reps")
    }
    fun configOrNull(): SpotterConfig? {
        return SpotterConfig(exercise ?: return null, reps ?: return null,
            sets ?: return null, weightKg, rawTranscript)
    }
}

/** Full instructions and follow-up replies always use the same parser. */
class SpotterSetupDialogue {
    var draft = SpotterSetupDraft()
        private set
    fun reset() { draft = SpotterSetupDraft() }

    fun accept(text: String): SpotterSetupDraft {
        if (text.isBlank()) return draft
        val heard = SpotterCommandParser.parseDraft(text)
        val previous = if (draft.exercise != null && heard.exercise != null && heard.exercise != draft.exercise) SpotterSetupDraft() else draft
        val standalone = SpotterCommandParser.extractStandaloneCount(text)
        val oneMissing = previous.missing.singleOrNull()
        draft = SpotterSetupDraft(
            exercise = heard.exercise ?: previous.exercise,
            sets = if (Regex("\\bsets?\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) heard.sets
                else (standalone?.takeIf { oneMissing == "sets" && it in 1..20 }) ?: previous.sets,
            reps = if (Regex("\\b(?:reps?|repetitions?|count)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) heard.reps
                else (standalone?.takeIf { oneMissing == "reps" && it in 1..50 }) ?: previous.reps,
            weightKg = heard.weightKg ?: previous.weightKg,
            rawTranscript = listOf(previous.rawTranscript, text).filter { it.isNotBlank() }.joinToString("; "),
        )
        return draft
    }
}
