package com.heracles.coach.data.camera

import android.graphics.ImageFormat
import android.media.Image
import java.nio.ByteBuffer

/**
 * Zero-allocation YUV_420_888 -> RGBA conversion into a reusable direct buffer,
 * with optional nearest-neighbor downscale for the dynamic resolution ladder.
 * Rotation is handled once by MediaPipe ImageProcessingOptions, not by rotating
 * pixels here.
 */
class YuvToRgbaConverter {
    fun convert(image: Image, targetWidth: Int, targetHeight: Int, out: ByteBuffer) {
        require(image.format == ImageFormat.YUV_420_888) { "Expected YUV_420_888" }
        val planes = image.planes
        val yBuffer = planes[0].buffer
        val uBuffer = planes[1].buffer
        val vBuffer = planes[2].buffer
        val yRowStride = planes[0].rowStride
        val yPixelStride = planes[0].pixelStride
        val uvRowStride = planes[1].rowStride
        val uvPixelStride = planes[1].pixelStride
        val srcWidth = image.width
        val srcHeight = image.height
        val yBase = yBuffer.position()
        val uBase = uBuffer.position()
        val vBase = vBuffer.position()

        out.clear()
        for (ty in 0 until targetHeight) {
            val sy = (ty * srcHeight) / targetHeight
            val yRow = yBase + sy * yRowStride
            val uvRow = (sy / 2) * uvRowStride
            for (tx in 0 until targetWidth) {
                val sx = (tx * srcWidth) / targetWidth
                val y = yBuffer.get(yRow + sx * yPixelStride).toInt() and 0xff
                val uvIndex = uBase + uvRow + (sx / 2) * uvPixelStride
                val u = uBuffer.get(uvIndex).toInt() and 0xff
                val v = vBuffer.get(vBase + uvRow + (sx / 2) * uvPixelStride).toInt() and 0xff

                // BT.601 limited-range transform in fixed point (x1024).
                val y1 = (y - 16) * 1192
                val r = clamp((y1 + 1634 * (v - 128)) shr 10)
                val g = clamp((y1 - 832 * (u - 128) - 401 * (v - 128)) shr 10)
                val b = clamp((y1 + 2065 * (u - 128)) shr 10)
                out.put(r.toByte())
                out.put(g.toByte())
                out.put(b.toByte())
                out.put(255.toByte())
            }
        }
        out.flip()
    }

    private fun clamp(value: Int): Int =
        if (value < 0) 0 else if (value > 255) 255 else value
}
