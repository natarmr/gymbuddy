package com.heracles.coach.data.settings

data class SarvamLanguage(val code: String, val name: String, val nativeName: String)

/** All languages supported by Sarvam Bulbul TTS and Saaras STT REST APIs. */
object SarvamLanguages {
    val ALL = listOf(
        SarvamLanguage("en-IN", "English", "English"),
        SarvamLanguage("hi-IN", "Hindi", "हिन्दी"),
        SarvamLanguage("bn-IN", "Bengali", "বাংলা"),
        SarvamLanguage("gu-IN", "Gujarati", "ગુજરાતી"),
        SarvamLanguage("kn-IN", "Kannada", "ಕನ್ನಡ"),
        SarvamLanguage("ml-IN", "Malayalam", "മലയാളം"),
        SarvamLanguage("mr-IN", "Marathi", "मराठी"),
        SarvamLanguage("od-IN", "Odia", "ଓଡ଼ିଆ"),
        SarvamLanguage("pa-IN", "Punjabi", "ਪੰਜਾਬੀ"),
        SarvamLanguage("ta-IN", "Tamil", "தமிழ்"),
        SarvamLanguage("te-IN", "Telugu", "తెలుగు"),
    )
    val CODES: Set<String> = ALL.map { it.code }.toSet()

    fun name(code: String): String = ALL.firstOrNull { it.code == code }?.name ?: code

    /** Known Bulbul v4 persona / v3 speakers; custom voice tags from Sarvam's beta doc can be entered directly. */
    val VOICE_PRESETS = listOf(
        "",
        "shubh_enhi_ads",
        "shubh_hi_devotional",
        "ishita_hi_ads",
        "ishita_hi_devotional",
        "simran_en_customer",
        "shubh",
        "ishita",
        "aditya",
        "ritu",
        "priya",
        "neha",
        "rahul",
        "pooja",
        "rohan",
        "simran",
        "kavya",
        "amit",
        "dev",
        "ishita",
        "shreya",
        "varun",
        "anand",
        "tanya",
        "tarun",
        "sunny",
        "mani",
        "vijay",
        "shruti",
        "mohit",
        "kavitha",
        "soham",
    ).distinct()
}
