package com.heracles.coach.data.voice

import com.heracles.coach.data.spotter.VoiceCapture
import org.junit.Assert.*
import org.junit.Test

class VoiceAudioTest {
    @Test fun parsesCatalogWithColonInModelName() {
        assertEquals(listOf("aayan_hi_conversational", "am"), SarvamVoiceCatalog.parseSpeakers(
            "Speaker 'rohan' is not compatible with model bulbul:v4-pro. Available speakers for bulbul:v4-pro are: aayan_hi_conversational, am"))
        assertEquals(emptyList<String>(), SarvamVoiceCatalog.parseSpeakers("Unauthorized"))
    }

    @Test fun decodesPcmAndRejectsTruncatedAndEmptyAudio() {
        val bytes = VoiceCapture.pcmToWav(ByteArray(3200), 16000)
        val decoded = PcmWav.decode(bytes)!!
        assertEquals(16000, decoded.sampleRate)
        assertEquals(1, decoded.channels)
        assertEquals(3200, decoded.pcm.size)
        assertNull(PcmWav.decode(bytes.copyOf(bytes.size - 1)))
        assertNull(PcmWav.decode(VoiceCapture.pcmToWav(byteArrayOf())))
        assertNull(PcmWav.decode("not audio".toByteArray()))
    }

    @Test fun rejectsOverflowChunkLengthAndNonPcm() {
        val bytes = VoiceCapture.pcmToWav(ByteArray(64))
        bytes[40] = 0xff.toByte(); bytes[41] = 0xff.toByte(); bytes[42] = 0xff.toByte(); bytes[43] = 0x7f
        assertNull(PcmWav.decode(bytes))
        val compressed = VoiceCapture.pcmToWav(ByteArray(64))
        compressed[20] = 3
        assertNull(PcmWav.decode(compressed))
    }
}
