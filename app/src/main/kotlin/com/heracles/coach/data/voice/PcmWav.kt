package com.heracles.coach.data.voice

/** Validated PCM WAV chunks; malformed sizes must never reach AudioTrack. */
data class PcmWav(val sampleRate: Int, val channels: Int, val pcm: ByteArray) {
    companion object {
        fun decode(bytes: ByteArray): PcmWav? {
            if (bytes.size < 44 || String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF" ||
                String(bytes, 8, 4, Charsets.US_ASCII) != "WAVE") return null
            fun u16(at: Int) = (bytes[at].toInt() and 255) or ((bytes[at + 1].toInt() and 255) shl 8)
            fun u32(at: Int): Long = (0..3).fold(0L) { n, i -> n or ((bytes[at + i].toLong() and 255) shl (8 * i)) }
            var offset = 12
            var rate = 0
            var channels = 0
            var pcm: ByteArray? = null
            while (offset <= bytes.size - 8) {
                val length = u32(offset + 4)
                val start = offset + 8
                if (length > bytes.size.toLong() - start) return null
                when (String(bytes, offset, 4, Charsets.US_ASCII)) {
                    "fmt " -> {
                        if (length < 16 || u16(start) != 1 || u16(start + 14) != 16) return null
                        channels = u16(start + 2)
                        rate = u32(start + 4).toInt()
                        if (channels !in 1..2 || rate !in 8000..48000 || u16(start + 12) != channels * 2) return null
                    }
                    "data" -> pcm = bytes.copyOfRange(start, start + length.toInt())
                }
                val next = start.toLong() + length + (length and 1)
                if (next > bytes.size) return null
                offset = next.toInt()
            }
            val samples = pcm ?: return null
            if (rate == 0 || samples.isEmpty() || samples.size % (channels * 2) != 0) return null
            return PcmWav(rate, channels, samples)
        }
    }
}
