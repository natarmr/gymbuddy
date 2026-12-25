package com.heracles.coach.data.pose

import com.heracles.coach.data.pose.SyntheticPoseFactory
import org.junit.Assert.assertEquals
import org.junit.Test

class FramingTest {
    @Test
    fun fullBodyFrameIsFullBody() {
        val frame = PoseFrame(SyntheticPoseFactory.landmarks(178.0, 2.0, 0.95f), 0.95f, 0L)
        assertEquals(Framing.FULL_BODY, FramingChecker.check(frame, "squat"))
    }

    @Test
    fun legsOnlyFrameIsPartialBody() {
        val landmarks = SyntheticPoseFactory.landmarks(178.0, 2.0, 0.95f).toMutableList()
        // Blank out shoulders (indices 11,12) to 0 visibility.
        landmarks[11] = landmarks[11].copy(visibility = 0f)
        landmarks[12] = landmarks[12].copy(visibility = 0f)
        val frame = PoseFrame(landmarks, 0.95f, 0L)
        assertEquals(Framing.PARTIAL_BODY, FramingChecker.check(frame, "squat"))
    }

    @Test
    fun floorExerciseNeedsHipsAndAnkleNotShoulders() {
        val landmarks = SyntheticPoseFactory.landmarks(178.0, 2.0, 0.95f).toMutableList()
        landmarks[11] = landmarks[11].copy(visibility = 0f)
        landmarks[12] = landmarks[12].copy(visibility = 0f)
        val frame = PoseFrame(landmarks, 0.95f, 0L)
        assertEquals(Framing.FULL_BODY, FramingChecker.check(frame, "push-up"))
        assertEquals(Framing.FULL_BODY, FramingChecker.check(frame, "plank"))
        assertEquals(Framing.PARTIAL_BODY, FramingChecker.check(frame, "squat"))
    }

    @Test
    fun emptyFrameIsNoPerson() {
        assertEquals(Framing.NO_PERSON, FramingChecker.check(PoseFrame.empty(0L), "squat"))
    }

    @Test
    fun partialBodyGuidanceDoesNotClaimNoPerson() {
        val text = FramingChecker.guidance(Framing.PARTIAL_BODY, "squat")
        assertEquals("Upper body not visible. Step back so shoulders and hips fit.", text)
    }
}
