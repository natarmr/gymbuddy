package com.heracles.coach

import android.Manifest
import android.graphics.ImageFormat
import android.media.ImageReader
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.heracles.coach.data.camera.YuvToRgbaConverter
import com.heracles.coach.data.pose.ModelAssetManager
import com.heracles.coach.data.pose.ReplayPoseSource
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.workout.WorkoutEngine
import com.heracles.coach.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer

@RunWith(AndroidJUnit4::class)
class AndroidPipelineInstrumentationTest {
    @get:Rule
    val cameraPermission: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.CAMERA)

    @Test
    fun bundledPoseModelPassesSha256AndSizeCheck() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manifest = ModelAssetManager.readManifest(context)
        assertNotNull("assets/pose/manifest.json must exist", manifest)
        val prepared = ModelAssetManager.prepareModel(context)
        assertNotNull("pose model must be present and verified", prepared)
        val (file, info) = prepared!!
        assertEquals(info.bytes, file.length())
        assertEquals(info.sha256, ModelAssetManager.sha256(file))
    }

    @Test
    fun yuvToRgbaConverterProducesExpectedRedPixel() {
        val reader = ImageReader.newInstance(16, 16, ImageFormat.YUV_420_888, 2)
        val writer = android.media.ImageWriter.newInstance(reader.surface, 16, 16)
        val input = writer.dequeueInputImage()
        input.planes.forEach { plane ->
            plane.buffer.rewind()
            while (plane.buffer.hasRemaining()) plane.buffer.put(0)
            plane.buffer.rewind()
        }
        writer.queueInputImage(input)
        val image = reader.acquireLatestImage()
        assertNotNull("YUV frame must be available from ImageWriter", image)
        image!!
        // BT.601 limited range red: Y=81, U=90, V=240
        val values = listOf(81.toByte(), 90.toByte(), 240.toByte())
        image.planes.forEachIndexed { index, plane ->
            plane.buffer.rewind()
            while (plane.buffer.hasRemaining()) plane.buffer.put(values[index])
            plane.buffer.rewind()
        }
        val out = ByteBuffer.allocateDirect(16 * 16 * 4)
        YuvToRgbaConverter().convert(image, 16, 16, out)
        // Converted pixels are full-range BT.601 approximations (red channel dominant).
        val r = out.get(0).toInt() and 0xff
        val g = out.get(1).toInt() and 0xff
        val b = out.get(2).toInt() and 0xff
        assertTrue("red must dominate: (r=$r, g=$g, b=$b)", r > g + 100 && r > b + 100)
        image.close()
        writer.close()
        reader.close()
    }

    @Test
    fun replayFixtureGradesThreeRepsOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val json = context.assets.open("fixtures/video1_knees.json").bufferedReader().use { it.readText() }
        val source = ReplayPoseSource.fromKneeJson(json)
        var nowMs = 0L
        val engine = WorkoutEngine(AppSettings(), source = "file", clockMs = { nowMs })
        repeat(source.frameCount) {
            val frame = source.estimatePose(ByteBuffer.allocate(0), 640, 480, 0, nowMs)
            engine.onPoseFrame(frame)
            nowMs += 33
        }
        assertEquals(3, engine.latencyStats.reps)
        assertEquals(source.frameCount, engine.latencyStats.poseStats().count)
    }

    @Test
    fun mainActivityLaunchesTrainerHome() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withText("Today")).check(matches(isDisplayed()))
            onView(withText("Upload video")).check(matches(isDisplayed()))
            onView(withText("Record form")).check(matches(isDisplayed()))
            onView(withText("Trainer")).check(matches(isDisplayed()))
            onView(withText("Progress")).check(matches(isDisplayed()))
        }
    }
}
