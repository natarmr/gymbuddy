package com.heracles.coach.data.camera

import android.content.Context
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/** One RGBA frame handed to the pose source; its buffer must be returned via [release]. */
data class RgbaFrame(
    val buffer: ByteBuffer,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
    val timestampMs: Long,
    val capturedAtMs: Long,
) {
    fun release(source: CameraXSource) = source.returnBuffer(buffer)
}

/**
 * CameraX source with display-resolution preview and KEEP_ONLY_LATEST analysis.
 * A small fixed pool of direct RGBA buffers is reused; if inference is busy,
 * incoming frames are dropped rather than queued.
 */
class CameraXSource(
    private val context: Context,
    private val onFrame: (RgbaFrame) -> Unit,
    private val onError: (String) -> Unit = {},
) {
    private val converter = YuvToRgbaConverter()
    private val lock = Any()
    private val bufferPool = ArrayDeque<ByteBuffer>()
    private var pending: RgbaFrame? = null
    private var draining = false
    private var cameraProvider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null
    private val workScope = CoroutineScope(
        Executors.newSingleThreadExecutor { r -> Thread(r, "pose-inference") }.asCoroutineDispatcher()
            + SupervisorJob(),
    )
    private val cameraExecutor = Executors.newFixedThreadPool(2) { r -> Thread(r, "camera-x") }

    @Volatile
    var analysisWidth: Int = 640
    @Volatile
    var analysisHeight: Int = 480

    val droppedFrames = AtomicLong(0)
    @Volatile
    var fps: Double = 0.0

    private var fpsWindowStartMs = 0L
    private var fpsWindowFrames = 0

    init {
        repeat(3) { bufferPool.addLast(ByteBuffer.allocateDirect(640 * 480 * 4)) }
    }

    /** Dynamic resolution ladder: 640x480 -> 480x360 without rebinding CameraX. */
    fun setAnalysisResolution(width: Int, height: Int) {
        synchronized(lock) {
            analysisWidth = width
            analysisHeight = height
            bufferPool.clear()
            val needed = width * height * 4
            repeat(3) { bufferPool.addLast(ByteBuffer.allocateDirect(needed)) }
            pending = null
        }
    }

    fun start(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                val preview = Preview.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(1280, 720),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                )
                            )
                            .build()
                    )
                    .build()
                    .also { it.setSurfaceProvider(previewView.surfaceProvider) }

                analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(640, 480),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                )
                            )
                            .build()
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build()
                    .also { it.setAnalyzer(cameraExecutor, ::analyze) }

                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            } catch (error: Exception) {
                onError("Camera start failed: ${error.message}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun analyze(image: ImageProxy) {
        val nowMs = System.currentTimeMillis()
        try {
            val width = analysisWidth
            val height = analysisHeight
            val buffer = synchronized(lock) { bufferPool.removeFirstOrNull() }
            if (buffer == null) {
                droppedFrames.incrementAndGet()
                return
            }
            converter.convert(image.image!!, width, height, buffer)
            val frame = RgbaFrame(
                buffer = buffer,
                width = width,
                height = height,
                rotationDegrees = image.imageInfo.rotationDegrees,
                timestampMs = nowMs,
                capturedAtMs = nowMs,
            )
            synchronized(lock) {
                // Only the newest frame is kept; replace and recycle any stale one.
                pending?.let { bufferPool.addLast(it.buffer) }
                pending = frame
                if (!draining) {
                    draining = true
                    workScope.launch { drain() }
                }
            }
            if (fpsWindowStartMs == 0L) fpsWindowStartMs = nowMs
            fpsWindowFrames++
            val elapsed = nowMs - fpsWindowStartMs
            if (elapsed >= 1000L) {
                fps = fpsWindowFrames * 1000.0 / elapsed
                fpsWindowFrames = 0
                fpsWindowStartMs = nowMs
            }
        } catch (error: Exception) {
            onError("Frame conversion failed: ${error.message}")
        } finally {
            image.close()
        }
    }

    private fun drain() {
        while (true) {
            val frame = synchronized(lock) {
                val f = pending
                pending = null
                if (f == null) draining = false
                f
            } ?: return
            try {
                onFrame(frame)
            } catch (error: Exception) {
                onError("Pose inference failed: ${error.message}")
            } finally {
                frame.release(this)
            }
        }
    }

    fun returnBuffer(buffer: ByteBuffer) {
        synchronized(lock) {
            if (buffer.capacity() == analysisWidth * analysisHeight * 4) {
                bufferPool.addLast(buffer)
            }
        }
    }

    fun stop() {
        cameraProvider?.unbindAll()
        cameraProvider = null
        analysis = null
        synchronized(lock) {
            pending = null
            bufferPool.clear()
        }
        workScope.cancel()
        cameraExecutor.shutdownNow()
    }
}
