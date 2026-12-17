package ua.kpi.gymtracker.data

import ua.kpi.gymtracker.data.local.ExerciseSetRecord
import ua.kpi.gymtracker.data.local.WorkoutWithSets
import ua.kpi.gymtracker.shared.Strength
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class ProgressPoint(val date: Long, val oneRepMax: Double, val maxWeight: Double, val volume: Double)

data class Progress(
    val points: List<ProgressPoint> = emptyList(),
    val bestOneRepMax: Double = 0.0,
    val bestWeight: Double = 0.0,
    val bestWeightReps: Int = 0,
    val bestVolume: Double = 0.0
)

data class WeekSummary(val workouts: Int, val sets: Int, val volume: Double)

fun calculateProgress(records: List<ExerciseSetRecord>): Progress {
    if (records.isEmpty()) return Progress()
    val points = records.groupBy { it.workoutId }.values
        .map { sets ->
            ProgressPoint(
                date = sets.first().startedAt,
                oneRepMax = sets.maxOf { Strength.oneRepMax(it.weight, it.reps) },
                maxWeight = sets.maxOf { it.weight },
                volume = sets.sumOf { it.weight * it.reps }
            )
        }
        .sortedBy { it.date }
    val heaviest = records.maxWith(compareBy({ it.weight }, { it.reps }))
    return Progress(
        points = points,
        bestOneRepMax = points.maxOf { it.oneRepMax },
        bestWeight = heaviest.weight,
        bestWeightReps = heaviest.reps,
        bestVolume = points.maxOf { it.volume }
    )
}

fun summarizeWeek(
    workouts: List<WorkoutWithSets>,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault()
): WeekSummary {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val week = workouts.filter {
        val date = Instant.ofEpochMilli(it.workout.startedAt).atZone(zone).toLocalDate()
        date >= monday && date < monday.plusDays(7)
    }
    return WeekSummary(week.size, week.sumOf { it.doneSets.size }, week.sumOf { it.volume })
}
