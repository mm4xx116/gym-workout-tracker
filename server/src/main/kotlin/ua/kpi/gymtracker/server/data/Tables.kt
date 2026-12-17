package ua.kpi.gymtracker.server.data

import org.jetbrains.exposed.sql.ReferenceOption
import org.jetbrains.exposed.sql.Table

object Users : Table("users") {
    val id = integer("id").autoIncrement()
    val email = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 60)
    val revision = long("revision").default(0)
    override val primaryKey = PrimaryKey(id)
}

abstract class SyncedTable(name: String) : Table(name) {
    val userId = integer("user_id").references(Users.id, onDelete = ReferenceOption.CASCADE)
    val id = varchar("id", 64)
    val name = varchar("name", 200)
    val updatedAt = long("updated_at")
    val deleted = bool("deleted")
    val revision = long("revision")
    override val primaryKey = PrimaryKey(userId, id)
}

object Exercises : SyncedTable("exercises") {
    val muscleGroup = varchar("muscle_group", 32)
    val equipment = varchar("equipment", 100)
    val description = text("description")
}

object Plans : SyncedTable("plans") {
    val note = text("note")
}

object PlanItems : Table("plan_items") {
    val userId = integer("user_id")
    val planId = varchar("plan_id", 64)
    val position = integer("position")
    val exerciseId = varchar("exercise_id", 64)
    val exerciseName = varchar("exercise_name", 200)
    val sets = integer("sets")
    val reps = integer("reps")
    override val primaryKey = PrimaryKey(userId, planId, position)

    init {
        foreignKey(userId, planId, target = Plans.primaryKey, onDelete = ReferenceOption.CASCADE)
    }
}

object Workouts : SyncedTable("workouts") {
    val startedAt = long("started_at")
    val finishedAt = long("finished_at")
}

object WorkoutSets : Table("workout_sets") {
    val userId = integer("user_id")
    val workoutId = varchar("workout_id", 64)
    val exerciseOrder = integer("exercise_order")
    val setOrder = integer("set_order")
    val exerciseId = varchar("exercise_id", 64)
    val exerciseName = varchar("exercise_name", 200)
    val weight = double("weight")
    val reps = integer("reps")
    override val primaryKey = PrimaryKey(userId, workoutId, exerciseOrder, setOrder)

    init {
        foreignKey(userId, workoutId, target = Workouts.primaryKey, onDelete = ReferenceOption.CASCADE)
    }
}
