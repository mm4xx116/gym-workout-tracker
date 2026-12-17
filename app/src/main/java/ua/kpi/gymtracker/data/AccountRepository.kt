package ua.kpi.gymtracker.data

import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.GymDatabase
import ua.kpi.gymtracker.data.local.MuscleGroup
import ua.kpi.gymtracker.data.local.PlanEntity
import ua.kpi.gymtracker.data.local.PlanItemEntity
import ua.kpi.gymtracker.data.local.PlanWithItems
import ua.kpi.gymtracker.data.local.SetEntity
import ua.kpi.gymtracker.data.local.WorkoutEntity
import ua.kpi.gymtracker.data.local.WorkoutWithSets
import ua.kpi.gymtracker.data.remote.ApiFactory
import ua.kpi.gymtracker.shared.AuthRequest
import ua.kpi.gymtracker.shared.ErrorResponse
import ua.kpi.gymtracker.shared.ExerciseDto
import ua.kpi.gymtracker.shared.PlanDto
import ua.kpi.gymtracker.shared.PlanItemDto
import ua.kpi.gymtracker.shared.SetDto
import ua.kpi.gymtracker.shared.SyncRequest
import ua.kpi.gymtracker.shared.SyncResponse
import ua.kpi.gymtracker.shared.WorkoutDto
import java.io.IOException

class AccountException(message: String) : Exception(message)

class AccountRepository(
    private val database: GymDatabase,
    private val settings: SettingsStore,
    private val apiFactory: ApiFactory
) {
    private val exercises = database.exerciseDao()
    private val plans = database.planDao()
    private val workouts = database.workoutDao()
    private val mutex = Mutex()

    suspend fun signIn(email: String, password: String, register: Boolean) {
        request {
            val api = apiFactory.gymApi(settings.current().serverUrl)
            val credentials = AuthRequest(email.trim(), password)
            val response = if (register) api.register(credentials) else api.login(credentials)
            database.withTransaction {
                exercises.markAllDirty()
                plans.markAllDirty()
                workouts.markAllDirty()
            }
            settings.signIn(response.token, response.email)
        }
        sync()
    }

    suspend fun sync() = mutex.withLock {
        request {
            val current = settings.current()
            val token = current.token ?: throw AccountException("Спочатку увійдіть в акаунт")
            val changes = SyncRequest(
                revision = current.revision,
                exercises = exercises.dirty().map { it.toDto() },
                plans = plans.dirty().map { it.toDto() },
                workouts = workouts.dirty().map { it.toDto() }
            )
            val response = try {
                apiFactory.gymApi(current.serverUrl).sync("Bearer $token", changes)
            } catch (e: HttpException) {
                if (e.code() != 401) throw e
                settings.signOut()
                throw AccountException("Сеанс завершився, увійдіть ще раз")
            }
            database.withTransaction { saveResponse(response) }
            settings.saveSync(response.revision, System.currentTimeMillis())
        }
    }

    suspend fun signOut() {
        sync()
        database.withTransaction {
            exercises.clearCustom()
            plans.clear()
            workouts.clear()
        }
        settings.signOut()
    }

    private suspend fun saveResponse(response: SyncResponse) {
        response.exercises.forEach { dto ->
            val local = exercises.find(dto.id)
            if (local == null || !local.dirty || dto.updatedAt >= local.updatedAt) exercises.save(dto.toEntity())
        }
        response.plans.forEach { dto ->
            val local = plans.find(dto.id)?.plan
            if (local == null || !local.dirty || dto.updatedAt >= local.updatedAt) {
                plans.replace(
                    PlanEntity(dto.id, dto.name, dto.note, dto.updatedAt, dirty = false, deleted = dto.deleted),
                    dto.items.mapIndexed { index, item ->
                        PlanItemEntity(dto.id, index, item.exerciseId, item.exerciseName, item.sets, item.reps)
                    }
                )
            }
        }
        response.workouts.forEach { dto ->
            val local = workouts.find(dto.id)?.workout
            if (local == null || !local.dirty || dto.updatedAt >= local.updatedAt) {
                workouts.replace(
                    WorkoutEntity(dto.id, dto.name, dto.startedAt, dto.finishedAt, dto.updatedAt, dirty = false, deleted = dto.deleted),
                    dto.sets.map {
                        SetEntity(0, dto.id, it.exerciseId, it.exerciseName, it.exerciseOrder, it.setOrder, it.weight, it.reps, done = true)
                    }
                )
            }
        }
    }

    private suspend fun request(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: HttpException) {
            throw AccountException(serverMessage(e))
        } catch (e: IOException) {
            throw AccountException("Немає зв'язку із сервером")
        } catch (e: SerializationException) {
            throw AccountException("Сервер надіслав незрозумілу відповідь")
        } catch (e: IllegalArgumentException) {
            throw AccountException("Некоректна адреса сервера")
        }
    }

    private fun serverMessage(e: HttpException): String {
        val body = e.response()?.errorBody()?.string().orEmpty()
        return runCatching { apiFactory.json.decodeFromString<ErrorResponse>(body).message }
            .getOrDefault("Помилка сервера (${e.code()})")
    }
}

private fun ExerciseEntity.toDto() =
    ExerciseDto(id, name, muscleGroup.name, equipment, description, updatedAt, deleted)

private fun ExerciseDto.toEntity() =
    ExerciseEntity(id, name, MuscleGroup.fromName(muscleGroup), equipment, description, true, updatedAt, false, deleted)

private fun PlanWithItems.toDto() = PlanDto(
    plan.id, plan.name, plan.note,
    sortedItems.map { PlanItemDto(it.exerciseId, it.exerciseName, it.sets, it.reps) },
    plan.updatedAt, plan.deleted
)

private fun WorkoutWithSets.toDto() = WorkoutDto(
    workout.id, workout.name, workout.startedAt, workout.finishedAt ?: workout.startedAt,
    doneSets.map { SetDto(it.exerciseId, it.exerciseName, it.exerciseOrder, it.setOrder, it.weight, it.reps) },
    workout.updatedAt, workout.deleted
)
