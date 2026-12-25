package com.heracles.coach.data.pose

/** BlazePose 33-landmark skeleton connections for the OpenGL overlay. */
object PoseConnections {
    val LINES: IntArray = intArrayOf(
        // Face
        0, 1, 1, 2, 2, 3, 3, 7, 0, 4, 4, 5, 5, 6, 6, 8,
        9, 10,
        // Torso
        11, 12, 11, 23, 12, 24, 23, 24,
        // Left arm
        11, 13, 13, 15, 15, 17, 15, 19, 15, 21, 17, 19,
        // Right arm
        12, 14, 14, 16, 16, 18, 16, 20, 16, 22, 18, 20,
        // Left leg
        23, 25, 25, 27, 27, 29, 27, 31, 29, 31,
        // Right leg
        24, 26, 26, 28, 28, 30, 28, 32, 30, 32,
    )

    /** Highlighted joints for the primary squat geometry. */
    val KEY_JOINTS = intArrayOf(11, 12, 23, 24, 25, 26, 27, 28)
}
