package com.heracles.coach.data.camera

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.heracles.coach.data.pose.PoseFrame
import com.heracles.coach.data.pose.PoseSource
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.workout.WorkoutEngine
import com.heracles.coach.data.workout.WorkoutTick
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer

/**
 * On-device video analysis: copies the picked URI into app-private storage,
 * samples frames with MediaMetadataRetriever, runs pose + grading locally.
 * No bytes are uploaded anywhere.
 */
class UploadedVideoAnalyzer(
    private val context: Context,
    private val engine: WorkoutEngine,
    private val poseSource: PoseSource,
    private val settings: AppSettings,
) {
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    private var currentJob: Job? = null
    private val rgbaBuffer: ByteBuffer = ByteBuffer.allocateDirect(640 * 480 * 4)

    fun analyze(
        uri: Uri,
        onProgress: (Float) -> Unit = {},
        onFrame: (Bitmap, PoseFrame, WorkoutTick) -> Unit,
        onComplete: (Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        currentJob?.cancel()
        currentJob = scope.launch {
            val retriever = MediaMetadataRetriever()
            try {
                onProgress(0f)
                val localFile = copyToPrivateStorage(uri)
                retriever.setDataSource(localFile.absolutePath)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                if (durationMs <= 0L) {
                    onError("Could not read video duration.")
                    return@launch
                }
                poseSource.warmUp()
                val stepMs = 100L // 10 fps sampling — balanced speed and rep coverage
                val maxFrames = 600
                var count = 0
                var t = 0L
                while (t <= durationMs && count < maxFrames && isActive) {
                    val bitmap = retriever.getFrameAtTime(
                        t * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    )
                    if (bitmap != null) {
                        val scaled = if (bitmap.width != 640 || bitmap.height != 480) {
                            Bitmap.createScaledBitmap(bitmap, 640, 480, true)
                        } else {
                            bitmap
                        }
                        rgbaBuffer.clear()
                        scaled.copyPixelsToBuffer(rgbaBuffer)
                        rgbaBuffer.flip()
                        val started = System.currentTimeMillis()
                        val poseFrame = poseSource.estimatePose(rgbaBuffer, 640, 480, 0, started)
                        val enriched = poseFrame.copy(latencyMs = (System.currentTimeMillis() - started).toDouble())
                        val tick = engine.onPoseFrame(enriched)
                        onFrame(scaled, enriched, tick)
                        count++
                        onProgress((t.toFloat() / durationMs).coerceIn(0f, 1f))
                    }
                    t += stepMs
                }
                onProgress(1f)
                onComplete(count)
            } catch (error: Exception) {
                onError("Video analysis failed: ${error.message}")
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }
        }
    }

    private fun copyToPrivateStorage(uri: Uri): File {
        val dir = File(context.filesDir, "uploads").apply { mkdirs() }
        val name = "video-${System.currentTimeMillis()}.mp4"
        val target = File(dir, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: throw IllegalArgumentException("Cannot open selected video")
        return target
    }

    fun cancel() {
        currentJob?.cancel()
        currentJob = null
        scope.cancel()
    }
}
