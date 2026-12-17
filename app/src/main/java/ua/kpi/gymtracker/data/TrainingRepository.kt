package ua.kpi.gymtracker.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.PerformedExercise
import ua.kpi.gymtracker.data.local.PlanDao
import ua.kpi.gymtracker.data.local.PlanEntity
import ua.kpi.gymtracker.data.local.PlanItemEntity
import ua.kpi.gymtracker.data.local.PlanWithItems
import ua.kpi.gymtracker.data.local.SetEntity
import ua.kpi.gymtracker.data.local.WorkoutDao
import ua.kpi.gymtracker.data.local.WorkoutEntity
import ua.kpi.gymtracker.data.local.WorkoutWithSets
import java.util.UUID

class TrainingRepository(private val plans: PlanDao, private val workouts: WorkoutDao) {

    val allPlans: Flow<List<PlanWithItems>> = plans.observeAll()
    val history: Flow<List<WorkoutWithSets>> = workouts.observeFinished()
    val activeWorkout: Flow<WorkoutWithSets?> = workouts.observeActive()
    val performedExercises: Flow<List<PerformedExercise>> = workouts.observePerformedExercises()

    fun workout(id: String): Flow<WorkoutWithSets?> = workouts.observe(id)

    fun progress(exerciseId: String): Flow<Progress> = workouts.observeRecords(exerciseId).map(::calculateProgress)

    suspend fun plan(id: String): PlanWithItems? = plans.find(id)

    suspend fun savePlan(id: String?, name: String, note: String, items: List<PlanItemEntity>) {
        val planId = id ?: UUID.randomUUID().toString()
        plans.replace(
            PlanEntity(planId, name.trim(), note.trim(), System.currentTimeMillis()),
            items.mapIndexed { index, item -> item.copy(planId = planId, position = index) }
        )
    }

    suspend fun deletePlan(id: String) {
        val plan = plans.find(id)?.plan ?: return
        plans.savePlan(plan.copy(deleted = true, dirty = true, updatedAt = System.currentTimeMillis()))
    }

    suspend fun startWorkout(plan: PlanWithItems?): String {
        workouts.findActive()?.let { return it.id }
        val now = System.currentTimeMillis()
        val workout = WorkoutEntity(
            id = UUID.randomUUID().toString(),
            name = plan?.plan?.name ?: "Вільне тренування",
            startedAt = now,
            finishedAt = null,
            updatedAt = now
        )
        val sets = plan?.sortedItems.orEmpty().flatMap { item ->
            val previous = workouts.lastSets(item.exerciseId)
            List(item.sets) { index ->
                SetEntity(
                    workoutId = workout.id,
                    exerciseId = item.exerciseId,
                    exerciseName = item.exerciseName,
                    exerciseOrder = item.position,
                    setOrder = index,
                    weight = (previous.getOrNull(index) ?: previous.lastOrNull())?.weight ?: 0.0,
                    reps = item.reps,
                    done = false
                )
            }
        }
        workouts.replace(workout, sets)
        return workout.id
    }

    suspend fun addExercise(workoutId: String, exercise: ExerciseEntity) {
        val current = workouts.find(workoutId) ?: return
        val previous = workouts.lastSets(exercise.id)
        val order = (current.sets.maxOfOrNull { it.exerciseOrder } ?: -1) + 1
        val count = previous.size.coerceIn(1, 10)
        workouts.insertSets(List(count) { index ->
            SetEntity(
                workoutId = workoutId,
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                exerciseOrder = order,
                setOrder = index,
                weight = previous.getOrNull(index)?.weight ?: 0.0,
                reps = previous.getOrNull(index)?.reps ?: 10,
                done = false
            )
        })
    }

    suspend fun addSet(workoutId: String, exerciseOrder: Int) {
        val last = workouts.find(workoutId)?.sortedSets?.lastOrNull { it.exerciseOrder == exerciseOrder } ?: return
        workouts.insertSets(listOf(last.copy(id = 0, setOrder = last.setOrder + 1, done = false)))
    }

    suspend fun updateSet(set: SetEntity) = workouts.updateSet(set)

    suspend fun deleteSet(id: Long) = workouts.deleteSet(id)

    suspend fun removeExercise(workoutId: String, exerciseOrder: Int) = workouts.deleteExercise(workoutId, exerciseOrder)

    suspend fun finishWorkout(id: String): Boolean {
        val current = workouts.find(id) ?: return false
        if (current.doneSets.isEmpty()) return false
        workouts.deleteUnfinishedSets(id)
        val now = System.currentTimeMillis()
        workouts.saveWorkout(current.workout.copy(finishedAt = now, updatedAt = now, dirty = true))
        return true
    }

    suspend fun cancelWorkout(id: String) = workouts.deleteWorkout(id)

    suspend fun deleteWorkout(id: String) {
        val workout = workouts.find(id)?.workout ?: return
        workouts.saveWorkout(workout.copy(deleted = true, dirty = true, updatedAt = System.currentTimeMillis()))
    }
}
