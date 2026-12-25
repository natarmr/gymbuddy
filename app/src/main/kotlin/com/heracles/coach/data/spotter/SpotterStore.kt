package com.heracles.coach.data.spotter

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

@Serializable
data class SpotterSetRecord(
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
)

data class SpotterDailySummary(
    val totalSets: Int,
    val totalReps: Int,
    val byExercise: Map<String, Pair<Int, Int>>,
)

/** App-private daily JSONL log of Spotter sets — never leaves the phone. */
class SpotterStore(private val rootDir: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun append(record: SpotterSetRecord) {
        rootDir.mkdirs()
        val file = File(rootDir, "${record.day}.jsonl")
        file.appendText(json.encodeToString(record) + "\n")
    }

    fun readForDate(day: LocalDate): List<SpotterSetRecord> {
        val file = File(rootDir, "$day.jsonl")
        if (!file.exists()) return emptyList()
        return file.readLines().filter { it.isNotBlank() }
            .mapNotNull { runCatching { json.decodeFromString<SpotterSetRecord>(it) }.getOrNull() }
    }

    fun summaryForDate(day: LocalDate): SpotterDailySummary {
        val records = readForDate(day)
        val grouped = records.groupBy { it.exercise }.mapValues { (_, sets) ->
            sets.size to sets.sumOf { it.actualReps }
        }
        return SpotterDailySummary(
            totalSets = records.size,
            totalReps = records.sumOf { it.actualReps },
            byExercise = grouped,
        )
    }
}
