package com.heracles.coach.data.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.heracles.coach.core.feedback.CueCatalog
import com.heracles.coach.core.model.CueId
import java.util.Locale

/** Offline Android system TTS fallback. Never blocking pose inference or scoring. */
class AndroidTtsSpeaker(
    context: Context,
    private val onStarted: (Double, VoiceSource) -> Unit = { _, _ -> },
    private val onLanguageUnavailable: (String) -> Unit = {},
) : VoiceSpeaker {
    private var tts: TextToSpeech? = null
    val isSpeaking: Boolean get() = pending != null || tts?.isSpeaking == true
    private var ready = false
    private var pending: Pair<String, String>? = null
    private var requestStartedMs = 0L
    @Volatile
    private var speechRate: Float = 1.25f

    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.8f, 1.8f)
        tts?.setSpeechRate(speechRate)
    }

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onStarted((System.currentTimeMillis() - requestStartedMs).toDouble(), VoiceSource.ANDROID_TTS)
                    }
                    override fun onDone(utteranceId: String?) = Unit
                    override fun onError(utteranceId: String?) = Unit
                })
                pending?.let { (text, language) ->
                    pending = null
                    speakNow(text, language)
                }
            }
        }
    }

    override fun speak(cue: CueId, language: String, speaker: SpeakerId) {
        speakText(CueCatalog.text(cue, language), language)
    }

    fun speakText(text: String, language: String) {
        requestStartedMs = System.currentTimeMillis()
        if (ready) speakNow(text, language) else pending = text to language
    }

    private fun speakNow(text: String, language: String) {
        val engine = tts ?: return
        val locale = runCatching { Locale.forLanguageTag(language) }.getOrDefault(Locale.US)
        val availability = engine.setLanguage(locale)
        if (availability != TextToSpeech.LANG_AVAILABLE && availability != TextToSpeech.LANG_COUNTRY_AVAILABLE) {
            onLanguageUnavailable(language)
            engine.setLanguage(Locale.US)
        }
        engine.setSpeechRate(speechRate)
        // QUEUE_ADD avoids flushing mid-phrase if two cues overlap.
        engine.speak(text, TextToSpeech.QUEUE_ADD, null, "cue-${System.nanoTime()}")
    }

    override fun stop() {
        pending = null
        tts?.stop()
    }

    override fun close() {
        pending = null
        tts?.shutdown()
        tts = null
    }
}
