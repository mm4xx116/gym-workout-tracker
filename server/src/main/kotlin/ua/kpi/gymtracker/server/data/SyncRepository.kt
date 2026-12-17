package ua.kpi.gymtracker.server.data

import io.ktor.http.HttpStatusCode
import org.jetbrains.exposed.sql.Op
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.greater
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.batchInsert
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.statements.UpdateBuilder
import org.jetbrains.exposed.sql.update
import org.jetbrains.exposed.sql.upsert
import ua.kpi.gymtracker.server.ApiException
import ua.kpi.gymtracker.shared.BestLiftDto
import ua.kpi.gymtracker.shared.ExerciseDto
import ua.kpi.gymtracker.shared.PlanDto
import ua.kpi.gymtracker.shared.PlanItemDto
import ua.kpi.gymtracker.shared.SetDto
import ua.kpi.gymtracker.shared.StatsDto
import ua.kpi.gymtracker.shared.Strength
import ua.kpi.gymtracker.shared.SyncRequest
import ua.kpi.gymtracker.shared.SyncResponse
import ua.kpi.gymtracker.shared.WorkoutDto

class SyncRepository(private val database: AppDatabase) {

    suspend fun sync(userId: Int, request: SyncRequest): SyncResponse = database.query {
        val current = currentRevision(userId)
        val hasChanges = request.exercises.isNotEmpty() || request.plans.isNotEmpty() || request.workouts.isNotEmpty()
        val revision = if (hasChanges) current + 1 else current

        val staleExercises = request.exercises.filterNot { saveExercise(userId, it, revision) }.map { it.id }
        val stalePlans = request.plans.filterNot { savePlan(userId, it, revision) }.map { it.id }
        val staleWorkouts = request.workouts.filterNot { saveWorkout(userId, it, revision) }.map { it.id }

        if (hasChanges) {
            Users.update({ Users.id eq userId }) { it[Users.revision] = revision }
        }

        SyncResponse(
            revision = revision,
            exercises = loadExercises(changedSince(Exercises, userId, request.revision, staleExercises)),
            plans = loadPlans(userId, changedSince(Plans, userId, request.revision, stalePlans)),
            workouts = loadWorkouts(userId, changedSince(Workouts, userId, request.revision, staleWorkouts))
        )
    }

    suspend fun workouts(userId: Int): List<WorkoutDto> = database.query {
        loadWorkouts(userId, (Workouts.userId eq userId) and (Workouts.deleted eq false))
    }

    suspend fun stats(userId: Int): StatsDto {
        val workouts = workouts(userId)
        val sets = workouts.flatMap { it.sets }
        val best = sets.groupBy { it.exerciseId }
            .map { (_, items) -> BestLiftDto(items.first().exerciseName, items.maxOf { Strength.oneRepMax(it.weight, it.reps) }) }
            .filter { it.oneRepMax > 0 }
            .sortedByDescending { it.oneRepMax }
        return StatsDto(workouts.size, sets.size, Strength.volume(sets), best)
    }

    private fun currentRevision(userId: Int): Long =
        Users.selectAll().where { Users.id eq userId }.singleOrNull()?.get(Users.revision)
            ?: throw ApiException(HttpStatusCode.Unauthorized, "Акаунт не знайдено")

    private fun changedSince(table: SyncedTable, userId: Int, revision: Long, stale: List<String>): Op<Boolean> =
        (table.userId eq userId) and ((table.revision greater revision) or (table.id inList stale))

    private fun isStale(table: SyncedTable, userId: Int, id: String, updatedAt: Long): Boolean {
        val stored = table.selectAll().where { (table.userId eq userId) and (table.id eq id) }.singleOrNull()
        return stored != null && stored[table.updatedAt] > updatedAt
    }

    private fun UpdateBuilder<*>.common(
        table: SyncedTable, userId: Int, id: String, name: String, updatedAt: Long, deleted: Boolean, revision: Long
    ) {
        this[table.userId] = userId
        this[table.id] = id
        this[table.name] = name
        this[table.updatedAt] = updatedAt
        this[table.deleted] = deleted
        this[table.revision] = revision
    }

    private fun saveExercise(userId: Int, dto: ExerciseDto, revision: Long): Boolean {
        if (isStale(Exercises, userId, dto.id, dto.updatedAt)) return false
        Exercises.upsert {
            it.common(Exercises, userId, dto.id, dto.name, dto.updatedAt, dto.deleted, revision)
            it[muscleGroup] = dto.muscleGroup
            it[equipment] = dto.equipment
            it[description] = dto.description
        }
        return true
    }

    private fun savePlan(userId: Int, dto: PlanDto, revision: Long): Boolean {
        if (isStale(Plans, userId, dto.id, dto.updatedAt)) return false
        Plans.upsert {
            it.common(Plans, userId, dto.id, dto.name, dto.updatedAt, dto.deleted, revision)
            it[note] = dto.note
        }
        PlanItems.deleteWhere { (PlanItems.userId eq userId) and (planId eq dto.id) }
        PlanItems.batchInsert(dto.items.withIndex()) { (index, item) ->
            this[PlanItems.userId] = userId
            this[PlanItems.planId] = dto.id
            this[PlanItems.position] = index
            this[PlanItems.exerciseId] = item.exerciseId
            this[PlanItems.exerciseName] = item.exerciseName
            this[PlanItems.sets] = item.sets
            this[PlanItems.reps] = item.reps
        }
        return true
    }

    private fun saveWorkout(userId: Int, dto: WorkoutDto, revision: Long): Boolean {
        if (isStale(Workouts, userId, dto.id, dto.updatedAt)) return false
        Workouts.upsert {
            it.common(Workouts, userId, dto.id, dto.name, dto.updatedAt, dto.deleted, revision)
            it[startedAt] = dto.startedAt
            it[finishedAt] = dto.finishedAt
        }
        WorkoutSets.deleteWhere { (WorkoutSets.userId eq userId) and (workoutId eq dto.id) }
        WorkoutSets.batchInsert(dto.sets) { set ->
            this[WorkoutSets.userId] = userId
            this[WorkoutSets.workoutId] = dto.id
            this[WorkoutSets.exerciseOrder] = set.exerciseOrder
            this[WorkoutSets.setOrder] = set.setOrder
            this[WorkoutSets.exerciseId] = set.exerciseId
            this[WorkoutSets.exerciseName] = set.exerciseName
            this[WorkoutSets.weight] = set.weight
            this[WorkoutSets.reps] = set.reps
        }
        return true
    }

    private fun loadExercises(condition: Op<Boolean>): List<ExerciseDto> =
        Exercises.selectAll().where { condition }.map {
            ExerciseDto(
                id = it[Exercises.id],
                name = it[Exercises.name],
                muscleGroup = it[Exercises.muscleGroup],
                equipment = it[Exercises.equipment],
                description = it[Exercises.description],
                updatedAt = it[Exercises.updatedAt],
                deleted = it[Exercises.deleted]
            )
        }

    private fun loadPlans(userId: Int, condition: Op<Boolean>): List<PlanDto> {
        val rows = Plans.selectAll().where { condition }.toList()
        val items = PlanItems.selectAll()
            .where { (PlanItems.userId eq userId) and (PlanItems.planId inList rows.map { it[Plans.id] }) }
            .orderBy(PlanItems.position, SortOrder.ASC)
            .groupBy { it[PlanItems.planId] }
        return rows.map { row ->
            PlanDto(
                id = row[Plans.id],
                name = row[Plans.name],
                note = row[Plans.note],
                items = items[row[Plans.id]].orEmpty().map(::toPlanItem),
                updatedAt = row[Plans.updatedAt],
                deleted = row[Plans.deleted]
            )
        }
    }

    private fun loadWorkouts(userId: Int, condition: Op<Boolean>): List<WorkoutDto> {
        val rows = Workouts.selectAll().where { condition }.orderBy(Workouts.startedAt, SortOrder.DESC).toList()
        val sets = WorkoutSets.selectAll()
            .where { (WorkoutSets.userId eq userId) and (WorkoutSets.workoutId inList rows.map { it[Workouts.id] }) }
            .orderBy(WorkoutSets.exerciseOrder to SortOrder.ASC, WorkoutSets.setOrder to SortOrder.ASC)
            .groupBy { it[WorkoutSets.workoutId] }
        return rows.map { row ->
            WorkoutDto(
                id = row[Workouts.id],
                name = row[Workouts.name],
                startedAt = row[Workouts.startedAt],
                finishedAt = row[Workouts.finishedAt],
                sets = sets[row[Workouts.id]].orEmpty().map(::toSet),
                updatedAt = row[Workouts.updatedAt],
                deleted = row[Workouts.deleted]
            )
        }
    }

    private fun toPlanItem(row: ResultRow) = PlanItemDto(
        exerciseId = row[PlanItems.exerciseId],
        exerciseName = row[PlanItems.exerciseName],
        sets = row[PlanItems.sets],
        reps = row[PlanItems.reps]
    )

    private fun toSet(row: ResultRow) = SetDto(
        exerciseId = row[WorkoutSets.exerciseId],
        exerciseName = row[WorkoutSets.exerciseName],
        exerciseOrder = row[WorkoutSets.exerciseOrder],
        setOrder = row[WorkoutSets.setOrder],
        weight = row[WorkoutSets.weight],
        reps = row[WorkoutSets.reps]
    )
}
