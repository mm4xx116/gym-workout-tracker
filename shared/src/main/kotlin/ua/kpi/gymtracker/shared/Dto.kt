package ua.kpi.gymtracker.shared

import kotlinx.serialization.Serializable

@Serializable
data class AuthRequest(val email: String, val password: String)

@Serializable
data class AuthResponse(val token: String, val email: String)

@Serializable
data class ErrorResponse(val message: String)

@Serializable
data class ExerciseDto(
    val id: String,
    val name: String,
    val muscleGroup: String,
    val equipment: String,
    val description: String,
    val updatedAt: Long,
    val deleted: Boolean = false
)

@Serializable
data class PlanItemDto(
    val exerciseId: String,
    val exerciseName: String,
    val sets: Int,
    val reps: Int
)

@Serializable
data class PlanDto(
    val id: String,
    val name: String,
    val note: String,
    val items: List<PlanItemDto>,
    val updatedAt: Long,
    val deleted: Boolean = false
)

@Serializable
data class SetDto(
    val exerciseId: String,
    val exerciseName: String,
    val exerciseOrder: Int,
    val setOrder: Int,
    val weight: Double,
    val reps: Int
)

@Serializable
data class WorkoutDto(
    val id: String,
    val name: String,
    val startedAt: Long,
    val finishedAt: Long,
    val sets: List<SetDto>,
    val updatedAt: Long,
    val deleted: Boolean = false
)

@Serializable
data class SyncRequest(
    val revision: Long,
    val exercises: List<ExerciseDto> = emptyList(),
    val plans: List<PlanDto> = emptyList(),
    val workouts: List<WorkoutDto> = emptyList()
)

@Serializable
data class SyncResponse(
    val revision: Long,
    val exercises: List<ExerciseDto>,
    val plans: List<PlanDto>,
    val workouts: List<WorkoutDto>
)

@Serializable
data class BestLiftDto(val exerciseName: String, val oneRepMax: Double)

@Serializable
data class StatsDto(
    val workouts: Int,
    val sets: Int,
    val volume: Double,
    val bestLifts: List<BestLiftDto>
)
