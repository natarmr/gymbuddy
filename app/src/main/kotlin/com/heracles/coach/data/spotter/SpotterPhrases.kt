package com.heracles.coach.data.spotter

import java.text.NumberFormat
import java.util.Locale

/** Short Spotter phrases in the user's selected Sarvam speech language. */
object SpotterPhrases {
    private val GO = mapOf(
        "en-IN" to "Go", "hi-IN" to "जाओ", "bn-IN" to "শুরু করো", "gu-IN" to "શરૂ કરો",
        "kn-IN" to "ಪ್ರಾರಂಭಿಸಿ", "ml-IN" to "തുടങ്ങൂ", "mr-IN" to "सुरू करा",
        "od-IN" to "ଆରମ୍ଭ କର", "pa-IN" to "ਸ਼ੁਰੂ ਕਰੋ", "ta-IN" to "தொடங்கு", "te-IN" to "మొదలుపెట్టు",
    )
    private val SET_DONE = mapOf(
        "en-IN" to "Set done", "hi-IN" to "सेट पूरा", "bn-IN" to "সেট শেষ", "gu-IN" to "સેટ પૂરું",
        "kn-IN" to "ಸೆಟ್ ಮುಗಿದಿದೆ", "ml-IN" to "സെറ്റ് പൂർത്തിയായി", "mr-IN" to "सेट पूर्ण",
        "od-IN" to "ସେଟ୍ ସମ୍ପୂର୍ଣ୍ଣ", "pa-IN" to "ਸੈੱਟ ਪੂਰਾ", "ta-IN" to "செட் முடிந்தது", "te-IN" to "సెట్ పూర్తయింది",
    )
    private val WORKOUT_DONE = mapOf(
        "en-IN" to "Workout done", "hi-IN" to "वर्कआउट पूरा", "bn-IN" to "ওয়ার্কআউট শেষ", "gu-IN" to "વર્કઆઉટ પૂરું",
        "kn-IN" to "ವ್ಯಾಯಾಮ ಮುಗಿದಿದೆ", "ml-IN" to "വർക്ക്ഔട്ട് പൂർത്തിയായി", "mr-IN" to "वर्कआउट पूर्ण",
        "od-IN" to "ୱର୍କଆଉଟ୍ ସମ୍ପୂର୍ଣ୍ଣ", "pa-IN" to "ਵਰਕਆਊਟ ਪੂਰਾ", "ta-IN" to "பயிற்சி முடிந்தது", "te-IN" to "వ్యాయామం పూర్తయింది",
    )
    private val SAY_GO = mapOf(
        "en-IN" to "Say go", "hi-IN" to "जाओ बोलें", "bn-IN" to "শুরু বলুন", "gu-IN" to "શરૂ કહો",
        "kn-IN" to "ಪ್ರಾರಂಭಿಸಿ ಎನ್ನಿ", "ml-IN" to "തുടങ്ങൂ എന്ന് പറയുക", "mr-IN" to "सुरू म्हणा",
        "od-IN" to "ଆରମ୍ଭ ବୋଲନ୍ତୁ", "pa-IN" to "ਸ਼ੁਰੂ ਬੋਲੋ", "ta-IN" to "தொடங்கு என்க", "te-IN" to "మొదలుపెట్టు అనండి",
    )

    fun go(language: String): String = GO[language] ?: "Go"
    fun setDone(language: String): String = SET_DONE[language] ?: "Set done"
    fun workoutDone(language: String): String = WORKOUT_DONE[language] ?: "Workout done"
    fun sayGo(language: String): String = SAY_GO[language] ?: "Say go"
    fun number(value: Int, language: String): String =
        runCatching { NumberFormat.getIntegerInstance(Locale.forLanguageTag(language)).format(value) }
            .getOrDefault(value.toString())
}
