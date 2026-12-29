package com.heracles.coach.data.camera

import android.content.Context
import android.graphics.Bitmap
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
 * decodes frames sequentially with MediaCodec (normal and fragmented MP4),
 * and runs pose + grading locally. No bytes are uploaded anywhere.
 */
class UploadedVideoAnalyzer(
    private val context: Context,
    private val engine: WorkoutEngine,
    private val poseSource: PoseSource,
    private val settings: AppSettings,
) {
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    private var currentJob: Job? = null

    fun analyze(
        uri: Uri,
        onProgress: (Float) -> Unit = {},
        onFrame: (Bitmap, PoseFrame, WorkoutTick) -> Unit,
        onComplete: (Int) -> Unit,
        onError: (String) -> Unit,
    ) {
        currentJob?.cancel()
        currentJob = scope.launch {
            val localFile = copyToPrivateStorage(uri)
            VideoFrameDecoder(localFile.absolutePath).use { decoder ->
                try {
                    onProgress(0f)
                    val durationMs = decoder.durationUs / 1000L
                    poseSource.warmUp()
                    val stepUs = 100_000L // 10 fps sampling — balanced speed and rep coverage
                    val maxFrames = 600
                    val rgba = ByteBuffer.allocateDirect(640 * 480 * 4)
                    val bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
                    var nextSampleUs = 0L
                    var count = 0
                    while (count < maxFrames && isActive) {
                        val ptsUs = decoder.nextFrameAtOrAfter(nextSampleUs, rgba) ?: break
                        nextSampleUs = ptsUs + stepUs
                        val started = System.currentTimeMillis()
                        val poseFrame = poseSource.estimatePose(
                            rgba, 640, 480, decoder.rotationDegrees, ptsUs / 1000L,
                        )
                        val enriched = poseFrame.copy(
                            latencyMs = (System.currentTimeMillis() - started).toDouble(),
                        )
                        rgba.rewind()
                        bitmap.copyPixelsFromBuffer(rgba)
                        val tick = engine.onPoseFrame(enriched)
                        onFrame(bitmap, enriched, tick)
                        count++
                        if (durationMs > 0L) {
                            onProgress((ptsUs / 1000L).toFloat() / durationMs.toFloat())
                        } else {
                            onProgress(count.toFloat() / maxFrames.toFloat())
                        }
                    }
                    onProgress(1f)
                    onComplete(count)
                } catch (error: Exception) {
                    onError("Video analysis failed: ${error.message}")
                }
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
