package ua.kpi.gymtracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {

    @Query("SELECT * FROM exercises WHERE deleted = 0 ORDER BY name COLLATE LOCALIZED")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observe(id: String): Flow<ExerciseEntity?>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun find(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE dirty = 1")
    suspend fun dirty(): List<ExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(exercises: List<ExerciseEntity>)

    @Upsert
    suspend fun save(exercise: ExerciseEntity)

    @Query("UPDATE exercises SET dirty = 1 WHERE custom = 1")
    suspend fun markAllDirty()

    @Query("DELETE FROM exercises WHERE custom = 1")
    suspend fun clearCustom()
}

@Dao
interface PlanDao {

    @Transaction
    @Query("SELECT * FROM plans WHERE deleted = 0 ORDER BY name COLLATE LOCALIZED")
    fun observeAll(): Flow<List<PlanWithItems>>

    @Transaction
    @Query("SELECT * FROM plans WHERE id = :id")
    suspend fun find(id: String): PlanWithItems?

    @Transaction
    @Query("SELECT * FROM plans WHERE dirty = 1")
    suspend fun dirty(): List<PlanWithItems>

    @Upsert
    suspend fun savePlan(plan: PlanEntity)

    @Insert
    suspend fun insertItems(items: List<PlanItemEntity>)

    @Query("DELETE FROM plan_items WHERE planId = :planId")
    suspend fun deleteItems(planId: String)

    @Transaction
    suspend fun replace(plan: PlanEntity, items: List<PlanItemEntity>) {
        savePlan(plan)
        deleteItems(plan.id)
        insertItems(items)
    }

    @Query("UPDATE plans SET dirty = 1")
    suspend fun markAllDirty()

    @Query("DELETE FROM plans")
    suspend fun clear()
}

@Dao
interface WorkoutDao {

    @Transaction
    @Query("SELECT * FROM workouts WHERE deleted = 0 AND finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeFinished(): Flow<List<WorkoutWithSets>>

    @Transaction
    @Query("SELECT * FROM workouts WHERE deleted = 0 AND finishedAt IS NULL LIMIT 1")
    fun observeActive(): Flow<WorkoutWithSets?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observe(id: String): Flow<WorkoutWithSets?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun find(id: String): WorkoutWithSets?

    @Query("SELECT * FROM workouts WHERE deleted = 0 AND finishedAt IS NULL LIMIT 1")
    suspend fun findActive(): WorkoutEntity?

    @Transaction
    @Query("SELECT * FROM workouts WHERE dirty = 1 AND finishedAt IS NOT NULL")
    suspend fun dirty(): List<WorkoutWithSets>

    @Query(
        """
        SELECT s.* FROM workout_sets s JOIN workouts w ON w.id = s.workoutId
        WHERE s.exerciseId = :exerciseId AND s.done = 1 AND w.deleted = 0 AND w.finishedAt IS NOT NULL
        AND w.id = (
            SELECT w2.id FROM workouts w2 JOIN workout_sets s2 ON s2.workoutId = w2.id
            WHERE s2.exerciseId = :exerciseId AND s2.done = 1 AND w2.deleted = 0 AND w2.finishedAt IS NOT NULL
            ORDER BY w2.startedAt DESC LIMIT 1
        )
        ORDER BY s.setOrder
        """
    )
    suspend fun lastSets(exerciseId: String): List<SetEntity>

    @Query(
        """
        SELECT w.id AS workoutId, w.startedAt, s.weight, s.reps
        FROM workout_sets s JOIN workouts w ON w.id = s.workoutId
        WHERE s.exerciseId = :exerciseId AND s.done = 1 AND w.deleted = 0 AND w.finishedAt IS NOT NULL
        ORDER BY w.startedAt, s.setOrder
        """
    )
    fun observeRecords(exerciseId: String): Flow<List<ExerciseSetRecord>>

    @Query(
        """
        SELECT s.exerciseId, MAX(s.exerciseName) AS exerciseName
        FROM workout_sets s JOIN workouts w ON w.id = s.workoutId
        WHERE s.done = 1 AND w.deleted = 0 AND w.finishedAt IS NOT NULL
        GROUP BY s.exerciseId ORDER BY COUNT(*) DESC
        """
    )
    fun observePerformedExercises(): Flow<List<PerformedExercise>>

    @Upsert
    suspend fun saveWorkout(workout: WorkoutEntity)

    @Insert
    suspend fun insertSets(sets: List<SetEntity>)

    @Update
    suspend fun updateSet(set: SetEntity)

    @Query("DELETE FROM workout_sets WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId AND exerciseOrder = :exerciseOrder")
    suspend fun deleteExercise(workoutId: String, exerciseOrder: Int)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId AND done = 0")
    suspend fun deleteUnfinishedSets(workoutId: String)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId")
    suspend fun deleteSets(workoutId: String)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: String)

    @Transaction
    suspend fun replace(workout: WorkoutEntity, sets: List<SetEntity>) {
        saveWorkout(workout)
        deleteSets(workout.id)
        insertSets(sets)
    }

    @Query("UPDATE workouts SET dirty = 1")
    suspend fun markAllDirty()

    @Query("DELETE FROM workouts")
    suspend fun clear()
}
