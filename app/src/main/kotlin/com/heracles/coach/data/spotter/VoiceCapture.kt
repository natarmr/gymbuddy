package com.heracles.coach.data.spotter

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

/**
 * 16 kHz mono PCM capture with RMS voice-activity detection: emits a 16-bit WAV
 * once the user stops talking. No continuous audio is stored or uploaded.
 */
class VoiceCapture(
    private val onLevel: (Float) -> Unit,
    private val onSpeechCaptured: (ByteArray) -> Unit,
    private val onError: (String) -> Unit = {},
    private val acceptSpeech: () -> Boolean = { true },
) {
    private val sampleRate = 16000
    private val chunkBytes = 3200 // 100 ms of 16-bit mono PCM
    private var scope: CoroutineScope? = null
    private var job: Job? = null
    @Volatile
    var silenceTimeoutMs: Long = 650L

    fun start() {
        stop()
        val s = CoroutineScope(Dispatchers.IO + Job())
        scope = s
        job = s.launch {
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            val bufferSize = maxOf(minBuffer, chunkBytes * 2)
            val record = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            } catch (e: Exception) {
                onError("Microphone unavailable: ${e.message}")
                return@launch
            }
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                onError("Microphone init failed")
                record.release()
                return@launch
            }
            try {
                record.startRecording()
                val chunk = ByteArray(chunkBytes)
                var speaking = false
                var silenceMs = 0L
                var speechMs = 0L
                val pcm = ByteArrayOutputStream()
                while (isActive) {
                    val read = record.read(chunk, 0, chunk.size)
                    if (read <= 0) continue
                    if (!acceptSpeech()) {
                        speaking = false
                        speechMs = 0L
                        silenceMs = 0L
                        pcm.reset()
                        continue
                    }
                    val rms = rms(chunk, read)
                    onLevel((rms / 3000.0).coerceIn(0.0, 1.0).toFloat())
                    val loud = rms > 350.0
                    if (loud) {
                        if (!speaking) {
                            speaking = true
                            pcm.reset()
                            speechMs = 0L
                        }
                        silenceMs = 0L
                        speechMs += 100L
                        pcm.write(chunk, 0, read)
                    } else if (speaking) {
                        pcm.write(chunk, 0, read)
                        silenceMs += 100L
                        if (silenceMs >= silenceTimeoutMs || speechMs >= 10_000L) {
                            onSpeechCaptured(pcmToWav(pcm.toByteArray(), sampleRate))
                            speaking = false
                            pcm.reset()
                        }
                    }
                    if (speechMs >= 28_000L) {
                        onSpeechCaptured(pcmToWav(pcm.toByteArray(), sampleRate))
                        speaking = false
                        pcm.reset()
                    }
                }
            } catch (e: Exception) {
                onError("Mic capture failed: ${e.message}")
            } finally {
                try { record.stop() } catch (_: Exception) {}
                record.release()
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        scope?.cancel()
        scope = null
        onLevel(0f)
    }

    private fun rms(bytes: ByteArray, length: Int): Double {
        var sum = 0.0
        var count = 0
        for (i in 0 until length - 1 step 2) {
            val sample = ((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xff)).toShort().toDouble()
            sum += sample * sample
            count++
        }
        return if (count == 0) 0.0 else kotlin.math.sqrt(sum / count)
    }

    companion object {
        fun pcmToWav(pcm: ByteArray, sampleRate: Int = 16000): ByteArray {
            val out = ByteArrayOutputStream(44 + pcm.size)
            fun ascii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
            fun int32(v: Int) {
                out.write(v and 0xff); out.write((v shr 8) and 0xff)
                out.write((v shr 16) and 0xff); out.write((v shr 24) and 0xff)
            }
            fun int16(v: Int) { out.write(v and 0xff); out.write((v shr 8) and 0xff) }
            ascii("RIFF"); int32(36 + pcm.size); ascii("WAVE")
            ascii("fmt "); int32(16); int16(1); int16(1)
            int32(sampleRate); int32(sampleRate * 2); int16(2); int16(16)
            ascii("data"); int32(pcm.size)
            out.write(pcm)
            return out.toByteArray()
        }
    }
}
