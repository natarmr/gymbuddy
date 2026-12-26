package com.heracles.coach.data.session

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class WorkoutSetRecord(
    val exercise: String,
    val setIndex: Int,
    val totalSets: Int,
    val targetReps: Int,
    val actualReps: Int,
    val durationSec: Double,
    val completedEarly: Boolean,
    val weightKg: Float? = null,
    val timestampMs: Long,
    val day: String,
    val sessionId: String = "",
    val source: String = "spotter",
)


/** Shared history contract for voice sessions in Spotter and Trainer.
 * Existing Spotter JSONL records remain readable; old records have no session ID.
 */
class WorkoutHistory(private val directory: File) {
    private val json = Json { ignoreUnknownKeys = true }
    @Synchronized fun append(record: WorkoutSetRecord) {
        directory.mkdirs()
        require(record.day.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")))
        File(directory, "${record.day}.jsonl").appendText(json.encodeToString(record) + "\n")
    }
    @Synchronized fun readAll(): List<WorkoutSetRecord> = directory.listFiles().orEmpty()
        .filter { it.extension == "jsonl" }.sortedBy { it.name }
        .flatMap { file -> file.readLines().mapNotNull { line ->
            runCatching { json.decodeFromString<WorkoutSetRecord>(line) }.getOrNull()
        } }.sortedBy { it.timestampMs }
}
