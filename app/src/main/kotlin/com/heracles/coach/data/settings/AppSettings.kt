package com.heracles.coach.data.settings

import com.heracles.coach.core.exercises.Strictness
import com.heracles.coach.core.feedback.CueCatalog

/** Sarvam is TTS-only; CACHED means zero network in the workout hot loop. */
enum class SarvamMode { CACHED, LIVE_FALLBACK, OFF }

enum class SarvamModel(val wire: String) {
    BULBUL_V4_PRO("bulbul:v4-pro"),
    BULBUL_V4_FLASH("bulbul:v4-flash"),
    BULBUL_V3("bulbul:v3"),
}

enum class DelegatePreference { GPU, NNAPI, CPU }

/**
 * Typed settings snapshot. `sarvamApiKey` is deliberately excluded from
 * [safeMap] and [toString] so it cannot leak into diagnostics or logs.
 * On Android the key is stored in EncryptedSharedPreferences only.
 */
data class AppSettings(
    val exercise: String = "squat",
    val strictness: Strictness = Strictness.NORMAL,
    val targetFps: Int = 30,
    val delegatePreference: DelegatePreference = DelegatePreference.GPU,
    val analysisWidth: Int = 640,
    val analysisHeight: Int = 480,
    val language: String = "en-IN",
    val sarvamMode: SarvamMode = SarvamMode.LIVE_FALLBACK,
    val sarvamModel: SarvamModel = SarvamModel.BULBUL_V4_PRO,
    val sarvamVoice: String = "",
    val sarvamSampleRate: Int = 22050,
    /** Workout pacing: slightly faster than default 1.0 so cues finish between reps. */
    val speechPace: Double = 1.25,
    /** Bulbul v4 Pro voice tags (from Sarvam's tag document); blank = model default voice. */
    val successVoiceTag: String = "",
    val correctionVoiceTag: String = "",
    val minPoseDetectionConfidence: Float = 0.4f,
    val minPosePresenceConfidence: Float = 0.4f,
    val minTrackingConfidence: Float = 0.4f,
    val goodRepCueInterval: Int = 3,
    val cueCooldownMs: Long = 2000L,
    /** Optional post-local structured-JSON verification; never gates the hot loop. */
    val cloudVerificationEnabled: Boolean = true,
    val cloudVerifierEndpoint: String = "https://api.sarvam.ai/v1/chat/completions",
    val cloudVerifierModel: String = "deepseekv4.1-flash-1214",
    val cloudVerifierHeader: String = "api-subscription-key",
    val cloudVerificationTimeoutMs: Long = 4000L,
    val sarvamApiKey: String = "",
) {
    init {
        require(language in CueCatalog.SUPPORTED_LANGUAGES) { "Unsupported language: $language" }
        require(minPoseDetectionConfidence in 0f..1f)
        require(minPosePresenceConfidence in 0f..1f)
        require(minTrackingConfidence in 0f..1f)
        require(analysisWidth > 0 && analysisHeight > 0)
        require(targetFps in 1..60)
    }

    /** Cache key inputs only; no key material. */
    fun voiceCacheKey(normalizedText: String): String =
        listOf(
            sarvamModel.wire,
            "voice-v2",
            sarvamVoice.ifBlank { "server-default" },
            language,
            sarvamSampleRate.toString(),
            speechPace.toString(),
            normalizedText.trim().lowercase(),
        ).joinToString("|")

    fun safeMap(): Map<String, Any> = mapOf(
        "exercise" to exercise,
        "strictness" to strictness.wire,
        "target_fps" to targetFps,
        "delegate_preference" to delegatePreference.name,
        "analysis_resolution" to "${analysisWidth}x$analysisHeight",
        "language" to language,
        "sarvam_mode" to sarvamMode.name,
        "sarvam_model" to sarvamModel.wire,
        "sarvam_voice" to sarvamVoice,
        "sarvam_sample_rate" to sarvamSampleRate,
        "speech_pace" to speechPace,
        "success_voice_tag" to successVoiceTag,
        "correction_voice_tag" to correctionVoiceTag,
        "min_pose_detection_confidence" to minPoseDetectionConfidence,
        "min_pose_presence_confidence" to minPosePresenceConfidence,
        "min_tracking_confidence" to minTrackingConfidence,
        "good_rep_cue_interval" to goodRepCueInterval,
        "cue_cooldown_ms" to cueCooldownMs,
        "cloud_verification_enabled" to cloudVerificationEnabled,
        "cloud_verifier_endpoint" to cloudVerifierEndpoint,
        "cloud_verifier_model" to cloudVerifierModel,
        "cloud_verification_timeout_ms" to cloudVerificationTimeoutMs,
        "has_sarvam_key" to sarvamApiKey.isNotEmpty(),
    )

    override fun toString(): String = "AppSettings(${safeMap()})"
}
