package com.heracles.coach.data.spotter

import java.io.File
import java.time.LocalDate

typealias SpotterSetRecord = com.heracles.coach.data.session.WorkoutSetRecord

data class SpotterDailySummary(
    val totalSets: Int,
    val totalReps: Int,
    val byExercise: Map<String, Pair<Int, Int>>,
)

/** App-private daily JSONL log of Spotter sets — never leaves the phone. */
class SpotterStore(private val rootDir: File) {
    private val history = com.heracles.coach.data.session.WorkoutHistory(rootDir)
    fun append(record: SpotterSetRecord) = history.append(record)
    fun readAll(): List<SpotterSetRecord> = history.readAll().filter { it.source == "spotter" }
    fun readForDate(day: LocalDate): List<SpotterSetRecord> = readAll().filter { it.day == day.toString() }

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
