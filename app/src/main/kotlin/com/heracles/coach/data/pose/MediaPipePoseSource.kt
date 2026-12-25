package com.heracles.coach.data.pose

import android.content.Context
import android.os.ParcelFileDescriptor
import com.google.mediapipe.framework.image.ByteBufferImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.heracles.coach.core.model.Landmark
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.settings.DelegatePreference
import java.io.File
import java.nio.ByteBuffer

/**
 * On-device BlazePose / PoseLandmarker Lite inference with a GPU -> NPU -> CPU
 * delegate ladder, a single long-lived session, and reusable RGBA buffers.
 */
class MediaPipePoseSource(
    context: Context,
    modelFile: File,
    settings: AppSettings,
    onDelegateSelected: (String) -> Unit = {},
) : PoseSource {
    private val landmarker: PoseLandmarker
    val delegateUsed: String

    private var reusableBuffer: ByteBuffer = ByteBuffer.allocateDirect(640 * 480 * 4)
    private var rotationDegrees = 0
    private var cachedOptions: ImageProcessingOptions =
        ImageProcessingOptions.builder().setRotationDegrees(0).build()

    init {
        val ladder: List<Delegate> = when (settings.delegatePreference) {
            DelegatePreference.GPU -> listOf(Delegate.GPU, Delegate.NPU, Delegate.CPU)
            DelegatePreference.NNAPI -> listOf(Delegate.NPU, Delegate.GPU, Delegate.CPU)
            DelegatePreference.CPU -> listOf(Delegate.CPU)
        }
        var lastError: Exception? = null
        var created: PoseLandmarker? = null
        var chosen: Delegate = Delegate.CPU
        for (candidate in ladder) {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = ParcelFileDescriptor.open(modelFile, ParcelFileDescriptor.MODE_READ_ONLY)
                val baseOptions = BaseOptions.builder()
                    .setModelAssetFileDescriptor(pfd.fd)
                    .setDelegate(candidate)
                    .build()
                val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.VIDEO)
                    .setNumPoses(1)
                    .setMinPoseDetectionConfidence(settings.minPoseDetectionConfidence)
                    .setMinPosePresenceConfidence(settings.minPosePresenceConfidence)
                    .setMinTrackingConfidence(settings.minTrackingConfidence)
                    .build()
                created = PoseLandmarker.createFromOptions(context, options)
                chosen = candidate
                break
            } catch (error: Exception) {
                lastError = error
            } finally {
                // MediaPipe dup's the fd during task creation; close our handle.
                try { pfd?.close() } catch (_: Exception) {}
            }
        }
        landmarker = created ?: throw IllegalStateException(
            "Could not create PoseLandmarker with delegates $ladder", lastError
        )
        delegateUsed = chosen.name
        onDelegateSelected(delegateUsed)
    }

    override fun warmUp() {
        // Warm GPU shaders / delegate kernels once during permission/setup.
        val size = 64
        val bytes = ByteArray(size * size * 4) { 128.toByte() }
        val buffer = ByteBuffer.allocateDirect(bytes.size)
        buffer.put(bytes)
        buffer.flip()
        val image = ByteBufferImageBuilder(buffer, size, size, MPImage.IMAGE_FORMAT_RGBA).build()
        try {
            landmarker.detectForVideo(image, cachedOptions, 0L)
        } catch (_: Exception) {
            // Warm-up is best-effort; inference errors surface on real frames.
        } finally {
            image.close()
        }
    }

    override fun estimatePose(
        rgba: ByteBuffer,
        width: Int,
        height: Int,
        rotationDegrees: Int,
        timestampMs: Long,
    ): PoseFrame {
        val startNs = System.nanoTime()
        val needed = width * height * 4
        if (rgba.remaining() != needed) {
            // Buffer/resolution mismatch (stale frame after resolution change):
            // skip instead of handing MediaPipe a wrong-sized buffer.
            return PoseFrame.empty(timestampMs)
        }
        if (reusableBuffer.capacity() != needed) {
            reusableBuffer = ByteBuffer.allocateDirect(needed)
        }
        reusableBuffer.clear()
        reusableBuffer.put(rgba)
        reusableBuffer.flip()

        if (rotationDegrees != this.rotationDegrees) {
            this.rotationDegrees = rotationDegrees
            cachedOptions = ImageProcessingOptions.builder().setRotationDegrees(rotationDegrees).build()
        }
        val mpImage = ByteBufferImageBuilder(
            reusableBuffer,
            width,
            height,
            MPImage.IMAGE_FORMAT_RGBA,
        ).build()
        return try {
            val result = landmarker.detectForVideo(mpImage, cachedOptions, timestampMs)
            val raw = result.landmarks().firstOrNull()
            if (raw == null || raw.size != 33) {
                PoseFrame.empty(timestampMs)
            } else {
                val landmarks = raw.map { lm ->
                    Landmark(
                        x = lm.x().coerceIn(0f, 1f),
                        y = lm.y().coerceIn(0f, 1f),
                        visibility = lm.visibility().orElse(0f).coerceIn(0f, 1f),
                        z = lm.z(),
                    )
                }
                val keyJoints = intArrayOf(11, 12, 23, 24, 25, 26, 27, 28)
                val confidence = keyJoints.map { landmarks[it].visibility }.average().toFloat()
                PoseFrame(
                    landmarks = landmarks,
                    confidence = confidence,
                    timestampMs = timestampMs,
                    latencyMs = (System.nanoTime() - startNs) / 1_000_000.0,
                )
            }
        } finally {
            mpImage.close()
        }
    }

    override fun close() = landmarker.close()
}
