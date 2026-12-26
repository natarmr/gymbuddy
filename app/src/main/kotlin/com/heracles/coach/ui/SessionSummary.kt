package com.heracles.coach.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.heracles.coach.data.session.WorkoutSetRecord

/** Source-independent summary, ready for Trainer session records. */
@Composable
fun SessionSummary(records: List<WorkoutSetRecord>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${records.size} sets saved · ${records.sumOf { it.actualReps }} reps", style = MaterialTheme.typography.titleMedium)
        records.lastOrNull()?.let { last ->
            Text("Last set: ${last.actualReps}/${last.targetReps} reps · ${last.durationSec.toInt()}s", style = MaterialTheme.typography.bodyMedium)
            Text(if (last.completedEarly) "Finished early" else "Target reached", style = MaterialTheme.typography.bodyMedium)
            last.weightKg?.let { Text("$it kg", style = MaterialTheme.typography.bodyMedium) }
        }
        Text("Session time: ${records.sumOf { it.durationSec }.toInt()}s of active sets", style = MaterialTheme.typography.bodySmall)
        if (records.any { it.source == "spotter" }) Text("Spotter reps follow a timed cadence; movement is not measured.", style = MaterialTheme.typography.bodySmall)
    }
}
