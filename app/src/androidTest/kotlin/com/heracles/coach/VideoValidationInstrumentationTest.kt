package com.heracles.coach

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.heracles.coach.core.angles.jointAngles
import com.heracles.coach.data.pose.MediaPipePoseSource
import com.heracles.coach.data.pose.ModelAssetManager
import com.heracles.coach.data.settings.AppSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer

/**
 * On-device validation harness: reads ffmpeg-extracted 10fps frames from
 * externalFilesDir/validation/frames/&lt;exercise&gt; (JPEG frames), runs the exact
 * production MediaPipePoseSource + AngleMath, and writes derived angle JSON
 * to <filesDir>/validation/out/<exercise>.json.
 */
@RunWith(AndroidJUnit4::class)
class VideoValidationInstrumentationTest {

    @Serializable
    data class FrameAngles(
        val frame: Int,
        val timestampMs: Long,
        val visibility: Float,
        val angles: Map<String, Double>,
    )

    @Serializable
    data class VideoReport(
        val file: String,
        val exercise: String,
        val durationMs: Long,
        val frames: Int,
        val detectedFrames: Int,
        val samples: List<FrameAngles>,
    )

    @Test
    fun extractAnglesFromValidationFrames() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val framesRoot = File(context.filesDir, "validation/frames")
        val dirs = framesRoot.listFiles { it.isDirectory }?.toList() ?: emptyList()
        assertTrue("No frame directories in $framesRoot", dirs.isNotEmpty())

        val prepared = ModelAssetManager.prepareModel(context)
        assertTrue("Pose model must be present", prepared != null)
        val modelFile = prepared!!.first
        val outDir = File(context.filesDir, "validation/out").apply { mkdirs() }

        for (dir in dirs) {
            val exercise = exerciseFor(dir.name)
            val images = dir.listFiles { f -> f.extension.equals("jpg", true) || f.extension.equals("png", true) }
                ?.sortedBy { it.name } ?: emptyList()
            assertTrue("No frames for ${dir.name}", images.isNotEmpty())
            val pose = MediaPipePoseSource(context, modelFile, AppSettings())
            val buffer = ByteBuffer.allocateDirect(640 * 480 * 4)
            val samples = ArrayList<FrameAngles>()
            try {
                images.forEachIndexed { index, img ->
                    val bitmap = BitmapFactory.decodeFile(img.absolutePath) ?: return@forEachIndexed
                    val scaled = if (bitmap.width == 640 && bitmap.height == 480) bitmap
                    else Bitmap.createScaledBitmap(bitmap, 640, 480, true)
                    buffer.clear()
                    scaled.copyPixelsToBuffer(buffer)
                    buffer.flip()
                    val poseFrame = pose.estimatePose(buffer, 640, 480, 0, index * 100L)
                    if (poseFrame.hasPerson) {
                        samples.add(
                            FrameAngles(index, index * 100L, poseFrame.confidence,
                                jointAngles(poseFrame.landmarks).mapValues { (_, v) -> (v * 100).toInt() / 100.0 }),
                        )
                    }
                }
            } finally {
                pose.close()
            }
            val report = VideoReport("${dir.name}.mp4", exercise, images.size * 100L, images.size, samples.size, samples)
            val json = Json.encodeToString(report)
            File(outDir, "${dir.name}.json").writeText(json)
            android.util.Log.i("AscendValidate", "${dir.name} -> $exercise: frames=${images.size} detected=${samples.size}")
        }
    }

    private fun exerciseFor(name: String): String = when (name.lowercase()) {
        "bicepcurl", "bicep_curl", "curl" -> "bicep-curl"
        "pushup", "push_up", "push-ups" -> "push-up"
        "sideplank", "side_plank" -> "side-plank"
        "plank" -> "plank"
        "squat" -> "squat"
        "overheadpress", "overhead_press", "press" -> "overhead-press"
        "deadlift" -> "deadlift"
        "lunge" -> "lunge"
        "hipthrust", "hip_thrust" -> "hip-thrust"
        "calfraise", "calf_raise" -> "calf-raise"
        "pullup", "pull_up" -> "pull-up"
        "tricepdip", "tricep_dip" -> "tricep-dip"
        "bentoverrow", "bent_over_row" -> "bent-over-row"
        "situp", "sit_up" -> "sit-up"
        "shoulderpress", "shoulder_press" -> "shoulder-press"
        "frontraise", "front_raise" -> "front-raise"
        else -> name.lowercase().replace('_', '-')
    }
}
