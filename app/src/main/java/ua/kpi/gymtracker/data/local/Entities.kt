package ua.kpi.gymtracker.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val muscleGroup: MuscleGroup,
    val equipment: String,
    val description: String,
    val custom: Boolean,
    val updatedAt: Long = 0,
    val dirty: Boolean = false,
    val deleted: Boolean = false
)

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val note: String,
    val updatedAt: Long,
    val dirty: Boolean = true,
    val deleted: Boolean = false
)

@Entity(
    tableName = "plan_items",
    primaryKeys = ["planId", "position"],
    foreignKeys = [ForeignKey(
        entity = PlanEntity::class,
        parentColumns = ["id"],
        childColumns = ["planId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class PlanItemEntity(
    val planId: String,
    val position: Int,
    val exerciseId: String,
    val exerciseName: String,
    val sets: Int,
    val reps: Int
)

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val name: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val updatedAt: Long,
    val dirty: Boolean = true,
    val deleted: Boolean = false
)

@Entity(
    tableName = "workout_sets",
    foreignKeys = [ForeignKey(
        entity = WorkoutEntity::class,
        parentColumns = ["id"],
        childColumns = ["workoutId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("workoutId"), Index("exerciseId")]
)
data class SetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: String,
    val exerciseId: String,
    val exerciseName: String,
    val exerciseOrder: Int,
    val setOrder: Int,
    val weight: Double,
    val reps: Int,
    val done: Boolean
)

data class PlanWithItems(
    @Embedded val plan: PlanEntity,
    @Relation(parentColumn = "id", entityColumn = "planId") val items: List<PlanItemEntity>
) {
    val sortedItems: List<PlanItemEntity> get() = items.sortedBy { it.position }
}

data class WorkoutWithSets(
    @Embedded val workout: WorkoutEntity,
    @Relation(parentColumn = "id", entityColumn = "workoutId") val sets: List<SetEntity>
) {
    val sortedSets: List<SetEntity> get() = sets.sortedWith(compareBy({ it.exerciseOrder }, { it.setOrder }))
    val doneSets: List<SetEntity> get() = sortedSets.filter { it.done }
    val volume: Double get() = doneSets.sumOf { it.weight * it.reps }
}

data class ExerciseSetRecord(
    val workoutId: String,
    val startedAt: Long,
    val weight: Double,
    val reps: Int
)

data class PerformedExercise(val exerciseId: String, val exerciseName: String)
