package com.heracles.coach

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.data.camera.VideoFrameDecoder
import com.heracles.coach.data.pose.MediaPipePoseSource
import com.heracles.coach.data.pose.ModelAssetManager
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.workout.WorkoutEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer

/**
 * End-to-end on-device test of the production recorded-video path:
 * VideoFrameDecoder -> MediaPipePoseSource -> WorkoutEngine (PhaseMachine + FormRules).
 * Catches static-frame / seek failures on fragmented MP4 videos.
 */
@RunWith(AndroidJUnit4::class)
class VideoReviewInstrumentationTest {

    @Test
    fun fragmentedMp4VideosCountExactRepsWithZeroFalseWrongs() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val videoDir = File(context.filesDir, "validation/videos")
        val videos = videoDir.listFiles { it.extension.equals("mp4", true) }?.toList() ?: emptyList()
        assertTrue("No videos in files/validation/videos", videos.isNotEmpty())

        val prepared = ModelAssetManager.prepareModel(context)
        assertTrue("Pose model must be present", prepared != null)
        val modelFile = prepared!!.first

        val expected = mapOf(
            "bicepcurl" to 3,
            "pushup" to 2,
            "plank" to 0,
            "sideplank" to 0,
        )
        for (video in videos.sortedBy { it.name }) {
            val pose = MediaPipePoseSource(context, modelFile, AppSettings())
            try {
                val name = video.name.substringBeforeLast('.').lowercase()
                val exercise = mapOf(
                    "bicepcurl" to "bicep-curl",
                    "pushup" to "push-up",
                    "plank" to "plank",
                    "sideplank" to "side-plank",
                )[name] ?: name
                val settings = AppSettings(exercise = exercise)
                val engine = WorkoutEngine(settings, source = "file")
                val verdicts = ArrayList<FormVerdict>()
                val rgba = ByteBuffer.allocateDirect(640 * 480 * 4)
                var frames = 0
                val distinctHashes = HashSet<Int>()
                val angleLog = ArrayList<String>()
                VideoFrameDecoder(video.absolutePath).use { decoder ->
                    var nextSampleUs = 0L
                    val stepUs = 100_000L
                    while (frames < 600) {
                        val ptsUs = decoder.nextFrameAtOrAfter(nextSampleUs, rgba) ?: break
                        nextSampleUs = ptsUs + stepUs
                        var h = 0
                        for (i in 0 until rgba.limit() step 4096) h = 31 * h + rgba.get(i).toInt()
                        distinctHashes.add(h)
                        val poseFrame = pose.estimatePose(
                            rgba, 640, 480, decoder.rotationDegrees, ptsUs / 1000L,
                        )
                        val tick = engine.onPoseFrame(poseFrame)
                        angleLog.add("${ptsUs / 1000L},${poseFrame.confidence},${engine.latestAngles[exerciseAngle(exercise)]}")
                        if (tick.repCompleted && tick.verdict != null) verdicts.add(tick.verdict!!)
                        frames++
                    }
                }
                File(context.filesDir, "validation/out/review_$name.csv")
                    .apply { parentFile?.mkdirs() }.writeText(angleLog.joinToString("\n"))
                android.util.Log.i(
                    "AscendVideoReview",
                    "$name: frames=$frames distinct=${distinctHashes.size} reps=${verdicts.size} verdicts=$verdicts",
                )
                assertTrue("$name: decoder must produce distinct frames", distinctHashes.size > frames / 2)
                assertTrue("$name: too few frames decoded", frames >= 50)
                expected[name]?.let { assertEquals("$name rep count", it, verdicts.size) }
                assertTrue("$name: false Wrong on correct-form video: $verdicts",
                    verdicts.all { it is FormVerdict.Correct })
            } finally {
                pose.close()
            }
        }
    }

    private fun exerciseAngle(exercise: String): String = when (exercise) {
        "plank", "side-plank", "calf-raise" -> "body_line"
        "deadlift", "hip-thrust", "sit-up" -> "hip"
        else -> "elbow"
    }
}
