package com.heracles.coach.data.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.heracles.coach.core.feedback.CueCatalog
import com.heracles.coach.core.model.CueId
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.settings.SarvamMode
import java.io.File

/**
 * VoiceSpeaker order: cached Sarvam WAV (assets or private cache) -> live Sarvam
 * Bulbul v4 synthesis on cache miss -> Android system TTS -> silent HUD.
 * Cache key includes model, voice tag, language, sample rate and pace.
 */
class CachedVoiceSpeaker(
    context: Context,
    private val settings: AppSettings,
    private val onStarted: (Double, VoiceSource) -> Unit = { _, _ -> },
) : VoiceSpeaker {
    private val appContext = context.applicationContext
    private val cache = HashMap<String, ByteArray?>()
    private val playbackLock = Any()
    private var activeTrack: AudioTrack? = null
    private var activeFrames = 0
    val isSpeaking: Boolean get() = synchronized(playbackLock) {
        fallback.isSpeaking || (activeTrack?.let { it.playState == AudioTrack.PLAYSTATE_PLAYING && it.playbackHeadPosition < activeFrames } ?: false)
    }
    private val sarvamTts = SarvamTtsClient(settings)
    private val fallback = AndroidTtsSpeaker(context, onStarted)
    @Volatile private var closed = false
    val ttsQueryCount: Int get() = sarvamTts.queryCount
    val lastTtsError: String get() = sarvamTts.lastError

    override fun speak(cue: CueId, language: String, speaker: SpeakerId) {
        speakText(
            text = CueCatalog.text(cue, language),
            language = language,
            speaker = speaker,
            assetName = "${cue.name.lowercase()}.wav",
        )
    }

    /** Speaks any short cue or Spotter phrase with the user's selected Sarvam language/voice. */
    fun speakText(
        text: String,
        language: String,
        speaker: SpeakerId,
        cacheKey: String = settings.copy(language = language, sarvamVoice = speaker.value).voiceCacheKey(text),
        assetName: String? = null,
    ): VoiceSource {
        if (closed || settings.sarvamMode == SarvamMode.OFF) return VoiceSource.SILENT_HUD
        val cacheFile = File(appContext.filesDir, "voice-cache/${cacheKey.hashCode()}.wav")
        // Try live Sarvam Bulbul synthesis on cache miss (off the caller's thread).
        if (!cacheFile.exists() && settings.sarvamMode == SarvamMode.LIVE_FALLBACK &&
            settings.sarvamApiKey.isNotBlank()
        ) {
            sarvamTts.synthesize(text, language, speaker, cacheFile)
        }
        if (closed) return VoiceSource.SILENT_HUD
        val wav = cache.getOrPut(cacheKey) {
            val assetBytes = assetName?.let { name ->
                val relative = "voice/$language/${speaker.value.ifBlank { "default" }}/$name"
                runCatching { appContext.assets.open(relative).use { it.readBytes() } }.getOrNull()
            }
            assetBytes ?: runCatching { cacheFile.readBytes() }.getOrNull()
        }
        if (wav != null && playPcm16Wav(wav)) return VoiceSource.CACHED_SARVAM
        cache.remove(cacheKey)
        android.util.Log.w("AscendTTS", "No Sarvam WAV for language=$language; using Android TTS fallback")
        fallback.speakText(text, language)
        return VoiceSource.ANDROID_TTS
    }

    /** Returns true if a minimal 16-bit PCM WAV was decoded and started successfully. */
    private fun playPcm16Wav(wav: ByteArray): Boolean {
        val audio = PcmWav.decode(wav) ?: return false
        val sampleRate = audio.sampleRate
        val channels = audio.channels
        val pcm = audio.pcm
        val startedMs = System.currentTimeMillis()
        val channelConfig = if (channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val minSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
        val track = runCatching { AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfig)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minSize, pcm.size))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build() }.getOrNull() ?: return false
        return try {
            synchronized(playbackLock) {
                if (closed) { track.release(); return false }
                activeTrack?.stop()
                activeTrack?.release()
                activeTrack = null
                val written = track.write(pcm, 0, pcm.size)
                if (written != pcm.size) { track.release(); return false }
                track.play()
                activeTrack = track
                activeFrames = pcm.size / (channels * 2)
                android.util.Log.i(
                    "AscendTTS",
                    "Playing WAV: ${pcm.size}B written=$written state=${track.state} playState=${track.playState} " +
                        "rate=$sampleRate ch=$channels",
                )
            }
            onStarted((System.currentTimeMillis() - startedMs).toDouble(), VoiceSource.CACHED_SARVAM)
            true
        } catch (_: Exception) {
            track.release()
            false
        }
    }

    override fun stop() {
        synchronized(playbackLock) {
            activeTrack?.stop()
            activeTrack?.release()
            activeTrack = null
        }
        fallback.stop()
    }

    override fun close() {
        closed = true
        stop()
        fallback.close()
    }

}
