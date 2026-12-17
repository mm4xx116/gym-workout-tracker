package ua.kpi.gymtracker

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ua.kpi.gymtracker.data.SettingsStore
import ua.kpi.gymtracker.data.local.BuiltInExercises
import ua.kpi.gymtracker.data.local.GymDatabase
import ua.kpi.gymtracker.data.local.PlanEntity
import ua.kpi.gymtracker.data.local.PlanItemEntity
import ua.kpi.gymtracker.data.local.SetEntity
import ua.kpi.gymtracker.data.local.WorkoutEntity
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class TestEnvironment(directory: File, wgerUrl: String = "http://localhost:1") {

    val database: GymDatabase = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), GymDatabase::class.java
    ).allowMainThreadQueries().build()

    val settings = SettingsStore(
        PreferenceDataStoreFactory.create(scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)) {
            File(directory, "${UUID.randomUUID()}.preferences_pb")
        }
    )

    val container = AppContainer(database, settings, wgerUrl = wgerUrl)

    private val names = BuiltInExercises.all.associate { it.id to it.name }

    suspend fun addPlan(id: String, name: String, note: String, vararg items: Triple<String, Int, Int>) {
        database.planDao().replace(
            PlanEntity(id, name, note, updatedAt = 1),
            items.mapIndexed { index, (exercise, sets, reps) ->
                PlanItemEntity(id, index, exercise, names.getValue(exercise), sets, reps)
            }
        )
    }

    suspend fun addWorkout(id: String, name: String, start: Long, minutes: Int, vararg items: Pair<String, List<Pair<Double, Int>>>) {
        database.workoutDao().replace(
            WorkoutEntity(id, name, start, start + minutes * 60_000L, updatedAt = start),
            items.flatMapIndexed { order, (exercise, sets) ->
                sets.mapIndexed { index, (weight, reps) ->
                    SetEntity(0, id, exercise, names.getValue(exercise), order, index, weight, reps, done = true)
                }
            }
        )
    }

    suspend fun addDemoData(today: LocalDate = LocalDate.now()) {
        container.exercises.addBuiltIn()
        addPlan(
            "push", "Верх тіла", "Понеділок і четвер",
            Triple("bench_press", 4, 8), Triple("barbell_row", 4, 8), Triple("overhead_press", 3, 10), Triple("barbell_curl", 3, 12)
        )
        addPlan(
            "legs", "Ноги", "Вівторок",
            Triple("squat", 4, 6), Triple("romanian_deadlift", 3, 8), Triple("calf_raise", 4, 15)
        )
        val bench = listOf(60.0, 62.5, 62.5, 65.0, 67.5, 67.5, 70.0, 72.5)
        val squat = listOf(80.0, 85.0, 87.5, 90.0, 95.0, 95.0, 100.0, 102.5)
        for (week in 0 until 8) {
            val day = today.minusDays((7 - week) * 7L + 1)
            addWorkout(
                "push$week", "Верх тіла", time(day, 18), 62 + week % 3 * 4,
                "bench_press" to listOf(bench[week] to 8, bench[week] to 8, bench[week] to 7, bench[week] to 6),
                "barbell_row" to List(3) { bench[week] - 5 to 8 },
                "overhead_press" to List(3) { 35.0 + week / 2 * 2.5 to 10 }
            )
            if (week < 7) {
                addWorkout(
                    "legs$week", "Ноги", time(day.plusDays(2), 19), 55 + week % 2 * 6,
                    "squat" to List(4) { squat[week] to 6 },
                    "romanian_deadlift" to List(3) { squat[week] - 10 to 8 }
                )
            }
        }
    }

    private fun time(date: LocalDate, hour: Int): Long =
        date.atTime(hour, 10).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}
