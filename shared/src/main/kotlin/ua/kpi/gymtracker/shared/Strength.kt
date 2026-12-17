package ua.kpi.gymtracker.shared

import kotlin.math.round

object Strength {

    fun oneRepMax(weight: Double, reps: Int): Double = when {
        weight <= 0.0 || reps <= 0 -> 0.0
        reps == 1 -> weight
        else -> round(weight * (1 + reps / 30.0) * 10) / 10
    }

    fun volume(sets: List<SetDto>): Double = sets.sumOf { it.weight * it.reps }
}
