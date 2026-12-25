package com.heracles.coach.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.heracles.coach.R
import com.heracles.coach.core.exercises.ExerciseDefinition
import com.heracles.coach.core.exercises.ExerciseStatus

@Composable
fun WorkoutsScreen(exercises: List<ExerciseDefinition>, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Heracles Form Coach", style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.privacy_notice), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.general_guidance_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            Text("Exercises", style = MaterialTheme.typography.titleMedium)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(exercises, key = { it.name }) { exercise ->
                    ExerciseRow(exercise)
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(exercise: ExerciseDefinition) {
    val label = when (exercise.status) {
        ExerciseStatus.VALIDATED -> "VALIDATED (squat only)"
        ExerciseStatus.EXPERIMENTAL -> "EXPERIMENTAL"
    }
    Column {
        Text("${exercise.name}  ·  $label", style = MaterialTheme.typography.titleSmall)
        Text(
            "Side view · ${exercise.downDeg.toInt()}° down / ${exercise.upDeg.toInt()}° up",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
