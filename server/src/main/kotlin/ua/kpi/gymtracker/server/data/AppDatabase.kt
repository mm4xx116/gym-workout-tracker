package ua.kpi.gymtracker.server.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction
import org.sqlite.SQLiteConfig
import org.sqlite.SQLiteDataSource

class AppDatabase(path: String) {

    private val mutex = Mutex()

    private val database = Database.connect(
        SQLiteDataSource(SQLiteConfig().apply { enforceForeignKeys(true) }).apply { url = "jdbc:sqlite:$path" }
    )

    init {
        transaction(database) {
            SchemaUtils.create(Users, Exercises, Plans, PlanItems, Workouts, WorkoutSets)
        }
    }

    suspend fun <T> query(block: suspend Transaction.() -> T): T = mutex.withLock {
        newSuspendedTransaction(Dispatchers.IO, database) { block() }
    }
}
