package com.heracles.coach.data.voice

import com.heracles.coach.core.model.CueId

@JvmInline
value class SpeakerId(val value: String)

enum class VoiceSource {
    CACHED_SARVAM,
    LIVE_SARVAM,
    ANDROID_TTS,
    SILENT_HUD,
}

/**
 * Speech boundary ported from Heracles `speak.py`, with the implementation
 * replaced by cached Sarvam audio + Android TTS fallback.
 * Never called on the camera/pose thread.
 */
interface VoiceSpeaker {
    fun speak(cue: CueId, language: String, speaker: SpeakerId)
    fun stop()
    fun close()
}
