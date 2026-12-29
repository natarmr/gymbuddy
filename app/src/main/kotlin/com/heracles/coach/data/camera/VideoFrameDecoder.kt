package com.heracles.coach.data.camera

import android.graphics.ImageFormat
import android.media.Image
import android.media.ImageReader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteBuffer

/**
 * Sequential video frame decoder for local video review.
 *
 * Unlike MediaMetadataRetriever.getFrameAtTime, MediaExtractor + MediaCodec
 * decodes both normal and fragmented MP4 (fMP4 / moof) files in presentation
 * order without seeking, so every sampled frame is a real, distinct frame.
 * Output is converted to RGBA at a fixed target size via [YuvToRgbaConverter].
 */
class VideoFrameDecoder(
    path: String,
    private val targetWidth: Int = 640,
    private val targetHeight: Int = 480,
) : AutoCloseable {
    private val extractor = MediaExtractor()
    private val trackIndex: Int
    private val codec: MediaCodec
    private val converter = YuvToRgbaConverter()
    private val outputInfo = MediaCodec.BufferInfo()

    private var reader: ImageReader
    private var sourceWidth: Int
    private var sourceHeight: Int
    private var directRgba: Boolean = false
    var rotationDegrees: Int = 0
        private set
    val durationUs: Long

    private var inputEos = false
    private var outputDone = false
    private var closed = false
    private var drainTimeouts = 0

    init {
        extractor.setDataSource(path)
        trackIndex = (0 until extractor.trackCount).firstOrNull { idx ->
            extractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        } ?: throw IllegalArgumentException("No video track found in $path")
        val format = extractor.getTrackFormat(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME)
            ?: throw IllegalArgumentException("Video track has no MIME type")
        sourceWidth = format.getInteger(MediaFormat.KEY_WIDTH, targetWidth)
        sourceHeight = format.getInteger(MediaFormat.KEY_HEIGHT, targetHeight)
        rotationDegrees = format.getInteger(MediaFormat.KEY_ROTATION, 0)
        durationUs = format.getLong(MediaFormat.KEY_DURATION, 0L)
        extractor.selectTrack(trackIndex)

        reader = ImageReader.newInstance(sourceWidth, sourceHeight, ImageFormat.YUV_420_888, 6)
        codec = MediaCodec.createDecoderByType(mime)
        val colorFormats = codec.codecInfo.getCapabilitiesForType(mime).colorFormats
        val rgbaFormat = colorFormats.firstOrNull {
            it == MediaCodecInfo.CodecCapabilities.COLOR_Format32bitABGR8888 ||
                it == MediaCodecInfo.CodecCapabilities.COLOR_FormatRGBAFlexible
        }
        if (rgbaFormat != null) {
            directRgba = true
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, rgbaFormat)
            codec.configure(format, null, null, 0)
        } else {
            codec.configure(format, reader.surface, null, 0)
        }
        codec.setVideoScalingMode(MediaCodec.VIDEO_SCALING_MODE_SCALE_TO_FIT)
        codec.start()
    }

    /**
     * Returns the next decoded frame whose presentation time is >= [minPtsUs],
     * converted into [outRgba] (targetWidth * targetHeight * 4 bytes), or null
     * at end of stream.
     */
    fun nextFrameAtOrAfter(minPtsUs: Long, outRgba: ByteBuffer): Long? {
        if (closed) return null
        while (!outputDone) {
            pumpInput()
            when (val index = codec.dequeueOutputBuffer(outputInfo, 500_000L)) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val outFormat = codec.outputFormat
                    val w = outFormat.getInteger(MediaFormat.KEY_WIDTH, sourceWidth)
                    val h = outFormat.getInteger(MediaFormat.KEY_HEIGHT, sourceHeight)
                    rotationDegrees = outFormat.getInteger(MediaFormat.KEY_ROTATION, rotationDegrees)
                    if (!directRgba && (w != sourceWidth || h != sourceHeight)) {
                        reader.close()
                        sourceWidth = w
                        sourceHeight = h
                        reader = ImageReader.newInstance(w, h, ImageFormat.YUV_420_888, 6)
                        codec.setOutputSurface(reader.surface)
                    }
                }
                MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (inputEos) {
                        val image = reader.acquireNextImage()
                        if (image != null) {
                            drainTimeouts = 0
                            val pts = emit(image, minPtsUs, outRgba)
                            image.close()
                            return pts
                        }
                        if (++drainTimeouts >= 3) outputDone = true
                    }
                }
                else -> if (index >= 0) {
                    val eos = outputInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    val pts = outputInfo.presentationTimeUs
                    if (eos) outputDone = true
                    val wanted = pts >= minPtsUs
                    if (wanted && directRgba && emitDirect(index, outRgba)) {
                        codec.releaseOutputBuffer(index, false)
                        return pts
                    }
                    codec.releaseOutputBuffer(index, wanted)
                    if (wanted) {
                        val image = acquireRenderedImage()
                        if (image != null) {
                            val emitted = emit(image, pts, outRgba)
                            image.close()
                            if (emitted != null) return emitted
                        }
                    }
                    if (eos) return null
                }
            }
        }
        return null
    }

    private fun emitDirect(index: Int, outRgba: ByteBuffer): Boolean {
        val data = codec.getOutputBuffer(index) ?: return false
        val size = outputInfo.size
        val stride = size / sourceHeight
        if (stride < sourceWidth * 4) return false
        data.clear()
        data.limit(outputInfo.offset + size)
        data.position(outputInfo.offset)
        outRgba.clear()
        for (ty in 0 until targetHeight) {
            val sy = (ty * sourceHeight) / targetHeight
            for (tx in 0 until targetWidth) {
                val sx = (tx * sourceWidth) / targetWidth
                val off = sy * stride + sx * 4
                val b = data.get(off).toInt() and 0xff
                val g = data.get(off + 1).toInt() and 0xff
                val r = data.get(off + 2).toInt() and 0xff
                outRgba.put(r.toByte()).put(g.toByte()).put(b.toByte()).put(255.toByte())
            }
        }
        outRgba.flip()
        return true
    }

    private fun acquireRenderedImage(): Image? {
        repeat(20) {
            reader.acquireNextImage()?.let { return it }
            try { Thread.sleep(2) } catch (_: InterruptedException) { return null }
        }
        return null
    }

    private fun emit(image: Image, ptsUs: Long, outRgba: ByteBuffer): Long {
        converter.convert(image, targetWidth, targetHeight, outRgba)
        return ptsUs
    }

    private fun pumpInput() {
        if (inputEos) return
        val index = codec.dequeueInputBuffer(500_000L)
        if (index < 0) return
        val buffer = codec.getInputBuffer(index) ?: return
        buffer.clear()
        val size = extractor.readSampleData(buffer, 0)
        if (size < 0) {
            codec.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            inputEos = true
            return
        }
        val pts = extractor.sampleTime
        val flags = extractor.sampleFlags
        codec.queueInputBuffer(index, 0, size, pts, flags)
        extractor.advance()
    }

    override fun close() {
        if (closed) return
        closed = true
        try { codec.stop() } catch (_: Exception) {}
        try { codec.release() } catch (_: Exception) {}
        try { reader.close() } catch (_: Exception) {}
        try { extractor.release() } catch (_: Exception) {}
    }
}
