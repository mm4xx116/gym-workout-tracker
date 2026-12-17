package ua.kpi.gymtracker.server

import kotlinx.coroutines.runBlocking
import org.mindrot.jbcrypt.BCrypt
import ua.kpi.gymtracker.server.data.AppDatabase
import ua.kpi.gymtracker.server.data.SyncRepository
import ua.kpi.gymtracker.server.data.UserRepository
import ua.kpi.gymtracker.shared.PlanDto
import ua.kpi.gymtracker.shared.PlanItemDto
import ua.kpi.gymtracker.shared.SetDto
import ua.kpi.gymtracker.shared.SyncRequest
import ua.kpi.gymtracker.shared.WorkoutDto
import java.time.LocalDate
import java.time.ZoneId

private const val DEMO_EMAIL = "demo@example.com"
private const val DEMO_PASSWORD = "demo12345"

private val names = mapOf(
    "bench_press" to "Жим штанги лежачи",
    "barbell_row" to "Тяга штанги в нахилі",
    "overhead_press" to "Жим штанги стоячи",
    "squat" to "Присідання зі штангою",
    "romanian_deadlift" to "Румунська тяга",
    "calf_raise" to "Підйом на носки стоячи"
)

fun main() = runBlocking {
    val database = AppDatabase(ServerConfig.fromEnvironment().databasePath)
    val users = UserRepository(database)
    val userId = users.create(DEMO_EMAIL, BCrypt.hashpw(DEMO_PASSWORD, BCrypt.gensalt()))
        ?: users.findByEmail(DEMO_EMAIL)!!.id
    SyncRepository(database).sync(userId, SyncRequest(0, plans = demoPlans(), workouts = demoWorkouts(LocalDate.now())))
    println("Демонстраційний акаунт: $DEMO_EMAIL, пароль: $DEMO_PASSWORD")
}

private fun item(id: String, sets: Int, reps: Int) = PlanItemDto(id, names.getValue(id), sets, reps)

private fun demoPlans(): List<PlanDto> {
    val now = System.currentTimeMillis()
    return listOf(
        PlanDto(
            "demo-upper", "Верх тіла", "Понеділок",
            listOf(item("bench_press", 4, 8), item("barbell_row", 4, 8), item("overhead_press", 3, 10)), now
        ),
        PlanDto(
            "demo-legs", "Ноги", "Середа",
            listOf(item("squat", 4, 6), item("romanian_deadlift", 3, 8), item("calf_raise", 4, 15)), now
        )
    )
}

private fun demoWorkouts(today: LocalDate): List<WorkoutDto> {
    val bench = listOf(60.0, 62.5, 62.5, 65.0, 67.5, 67.5, 70.0, 72.5)
    val squat = listOf(80.0, 85.0, 87.5, 90.0, 95.0, 95.0, 100.0, 102.5)
    return bench.indices.flatMap { week ->
        val day = today.minusDays((bench.lastIndex - week) * 7L + 3)
        listOf(
            workout(
                "demo-upper-$week", "Верх тіла", day, 62 + week % 3 * 4,
                "bench_press" to List(4) { set -> bench[week] to 8 - set / 2 },
                "barbell_row" to List(4) { bench[week] - 5 to 8 },
                "overhead_press" to List(3) { 35.0 + week / 2 * 2.5 to 10 }
            ),
            workout(
                "demo-legs-$week", "Ноги", day.plusDays(2), 55 + week % 2 * 6,
                "squat" to List(4) { squat[week] to 6 },
                "romanian_deadlift" to List(3) { squat[week] - 10 to 8 },
                "calf_raise" to List(4) { 40.0 + week * 2.5 to 15 }
            )
        )
    }
}

private fun workout(
    id: String, name: String, day: LocalDate, minutes: Int, vararg exercises: Pair<String, List<Pair<Double, Int>>>
): WorkoutDto {
    val start = day.atTime(18, 10).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val sets = exercises.flatMapIndexed { order, (exercise, items) ->
        items.mapIndexed { index, (weight, reps) -> SetDto(exercise, names.getValue(exercise), order, index, weight, reps) }
    }
    return WorkoutDto(id, name, start, start + minutes * 60_000L, sets, System.currentTimeMillis())
}
