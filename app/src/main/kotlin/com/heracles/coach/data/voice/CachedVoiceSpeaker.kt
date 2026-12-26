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
    private val sarvamTts = SarvamTtsClient(settings)
    private val fallback = AndroidTtsSpeaker(context, onStarted)
    private var closed = false
    val ttsQueryCount: Int get() = sarvamTts.queryCount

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
        cacheKey: String = settings.voiceCacheKey(text),
        assetName: String? = null,
    ) {
        if (closed || settings.sarvamMode == SarvamMode.OFF) return
        val cacheFile = File(appContext.filesDir, "voice-cache/${cacheKey.hashCode()}.wav")
        // Try live Sarvam Bulbul synthesis on cache miss (off the caller's thread).
        if (!cacheFile.exists() && settings.sarvamMode == SarvamMode.LIVE_FALLBACK &&
            settings.sarvamApiKey.isNotBlank()
        ) {
            sarvamTts.synthesize(text, language, speaker, cacheFile)
        }
        val wav = cache.getOrPut(cacheKey) {
            val assetBytes = assetName?.let { name ->
                val relative = "voice/$language/${speaker.value.ifBlank { "default" }}/$name"
                runCatching { appContext.assets.open(relative).use { it.readBytes() } }.getOrNull()
            }
            assetBytes ?: runCatching { cacheFile.readBytes() }.getOrNull()
        }
        if (wav != null && playPcm16Wav(wav)) return
        fallback.speakText(text, language)
    }

    /** Returns true if a minimal 16-bit PCM WAV was decoded and started successfully. */
    private fun playPcm16Wav(wav: ByteArray): Boolean {
        if (wav.size < 44 || String(wav.copyOfRange(0, 4), Charsets.US_ASCII) != "RIFF") return false
        var offset = 12
        var sampleRate = 0
        var channels = 0
        var bitsPerSample = 0
        var dataStart = -1
        var dataSize = 0
        while (offset + 8 <= wav.size) {
            val chunkId = String(wav.copyOfRange(offset, offset + 4), Charsets.US_ASCII)
            val size = littleEndianInt(wav, offset + 4)
            when (chunkId) {
                "fmt " -> {
                    if (offset + 16 > wav.size) return false
                    channels = littleEndianShort(wav, offset + 10)
                    sampleRate = littleEndianInt(wav, offset + 12)
                    bitsPerSample = littleEndianShort(wav, offset + 22)
                }
                "data" -> {
                    dataStart = offset + 8
                    dataSize = size
                }
            }
            offset += 8 + size + (size and 1)
        }
        if (sampleRate <= 0 || channels <= 0 || bitsPerSample != 16 || dataStart < 0) return false
        val pcmEnd = minOf(wav.size, dataStart + dataSize)
        val pcm = wav.copyOfRange(dataStart, pcmEnd)
        val startedMs = System.currentTimeMillis()
        val channelConfig = if (channels == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val minSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
            .build()
        return try {
            synchronized(playbackLock) {
                activeTrack?.stop()
                activeTrack?.release()
                track.write(pcm, 0, pcm.size)
                track.play()
                activeTrack = track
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

    private fun littleEndianInt(bytes: ByteArray, at: Int): Int =
        (bytes[at].toInt() and 0xff) or
            ((bytes[at + 1].toInt() and 0xff) shl 8) or
            ((bytes[at + 2].toInt() and 0xff) shl 16) or
            ((bytes[at + 3].toInt() and 0xff) shl 24)

    private fun littleEndianShort(bytes: ByteArray, at: Int): Int =
        (bytes[at].toInt() and 0xff) or ((bytes[at + 1].toInt() and 0xff) shl 8)
}
