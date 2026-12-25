package com.heracles.coach.data.settings

import com.heracles.coach.BuildConfig
import com.heracles.coach.core.exercises.Strictness

/** Loads/saves AppSettings, preferring DeviceSettings clean values, fallback BuildConfig/.env defaults. */
class SettingsRepository(private val store: KeyValueStore) {
    fun load(): AppSettings {
        val storedKey = store.getString("sarvam_api_key", "")
        val key = storedKey.ifBlank { BuildConfig.SARVAM_API_KEY }
        return AppSettings(
            exercise = store.getString("exercise", "squat"),
            strictness = Strictness.fromWire(store.getString("strictness", "normal")),
            language = store.getString("language", "en-IN"),
            sarvamMode = runCatching { SarvamMode.valueOf(store.getString("sarvam_mode", "LIVE_FALLBACK")) }
                .getOrDefault(SarvamMode.LIVE_FALLBACK),
            sarvamModel = runCatching { SarvamModel.valueOf(store.getString("sarvam_model", "BULBUL_V4_PRO")) }
                .getOrDefault(SarvamModel.BULBUL_V4_PRO),
            sarvamVoice = store.getString("sarvam_voice", ""),
            speechPace = store.getFloat("speech_pace", 1.35f).toDouble(),
            successVoiceTag = store.getString("success_voice_tag", ""),
            correctionVoiceTag = store.getString("correction_voice_tag", ""),
            cloudVerificationEnabled = store.getBoolean("cloud_verification_enabled", true),
            cloudVerifierEndpoint = store.getString("cloud_verifier_endpoint", BuildConfig.SARVAM_VERIFIER_ENDPOINT),
            cloudVerifierModel = store.getString("cloud_verifier_model", BuildConfig.SARVAM_VERIFIER_MODEL),
            sarvamApiKey = key,
        )
    }

    fun save(settings: AppSettings) {
        // Persist everything except the raw key handling: only store key when non-empty.
        if (settings.sarvamApiKey.isNotBlank()) store.putString("sarvam_api_key", settings.sarvamApiKey)
        store.putString("exercise", settings.exercise)
        store.putString("strictness", settings.strictness.wire)
        store.putString("language", settings.language)
        store.putString("sarvam_mode", settings.sarvamMode.name)
        store.putString("sarvam_model", settings.sarvamModel.name)
        store.putString("sarvam_voice", settings.sarvamVoice)
        store.putFloat("speech_pace", settings.speechPace.toFloat())
        store.putString("success_voice_tag", settings.successVoiceTag)
        store.putString("correction_voice_tag", settings.correctionVoiceTag)
        store.putBoolean("cloud_verification_enabled", settings.cloudVerificationEnabled)
        store.putString("cloud_verifier_endpoint", settings.cloudVerifierEndpoint)
        store.putString("cloud_verifier_model", settings.cloudVerifierModel)
    }

    fun clearKey() {
        store.remove("sarvam_api_key")
    }
}
