package com.heracles.coach.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.heracles.coach.core.exercises.defaultRegistry

/** Phase 1 foundation shell. CameraX + OpenGL overlay + pose arrive in Phase 2. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                WorkoutsScreen(exercises = defaultRegistry.list())
            }
        }
    }
}
