package com.heracles.coach.core.feedback

import com.heracles.coach.core.model.CueId

/**
 * Static, localized phrase catalogue. Sarvam Bulbul only renders these strings;
 * it never grades form or generates coaching text.
 */
object CueCatalog {
    const val MAX_WORDS = 10
    val SUPPORTED_LANGUAGES = setOf("en-IN", "hi-IN")

    private val EN_IN = mapOf(
        CueId.CORRECT to "Correct. Push through your heels.",
        CueId.WRONG_DEPTH to "Depth short. Bend your knees lower.",
        CueId.WRONG_FORWARD_LEAN to "Leaning forward. Keep your chest tall.",
        CueId.WRONG_KNEE_DRIFT to "Knees inward. Drive them out.",
        CueId.WRONG_TEMPO to "Too fast. Slow the descent.",
        CueId.WRONG_CAMERA to "Reposition. Use a side view.",
        CueId.NO_PERSON to "No person detected. Face the camera.",
    )

    private val HI_IN = mapOf(
        CueId.CORRECT to "सही। एड़ियों से दबाएँ।",
        CueId.WRONG_DEPTH to "गहराई कम। घुटने और नीचे झुकाएँ।",
        CueId.WRONG_FORWARD_LEAN to "आगे झुक रहे हैं। छाती सीधी रखें।",
        CueId.WRONG_KNEE_DRIFT to "घुटने अंदर। बाहर धकेलें।",
        CueId.WRONG_TEMPO to "बहुत तेज़। नीचे धीरे जाएँ।",
        CueId.WRONG_CAMERA to "कैमरा सेट करें। साइड से दिखें।",
        CueId.NO_PERSON to "व्यक्ति दिखा नहीं। कैमरे के सामने आएँ।",
    )

    private val CATALOG: Map<String, Map<CueId, String>> = mapOf(
        "en-IN" to EN_IN,
        "hi-IN" to HI_IN,
    )

    init {
        for ((language, phrases) in CATALOG) {
            require(phrases.keys == CueId.entries.toSet()) { "Missing cues for $language" }
            for ((cue, text) in phrases) {
                require(text.split(Regex("\\s+")).size <= MAX_WORDS) {
                    "Cue $cue ($language) exceeds $MAX_WORDS words: $text"
                }
            }
        }
    }

    fun text(cue: CueId, language: String = "en-IN"): String =
        CATALOG[language]?.get(cue)
            ?: throw IllegalArgumentException("Unsupported language '$language'")
}
