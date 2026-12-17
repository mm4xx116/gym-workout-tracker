package ua.kpi.gymtracker.server.data

import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll

data class User(val id: Int, val email: String, val passwordHash: String)

class UserRepository(private val database: AppDatabase) {

    suspend fun findByEmail(email: String): User? = database.query {
        Users.selectAll().where { Users.email eq email }
            .map { User(it[Users.id], it[Users.email], it[Users.passwordHash]) }
            .singleOrNull()
    }

    suspend fun create(email: String, passwordHash: String): Int? = database.query {
        val exists = Users.selectAll().where { Users.email eq email }.any()
        if (exists) {
            null
        } else {
            Users.insert {
                it[Users.email] = email
                it[Users.passwordHash] = passwordHash
            }[Users.id]
        }
    }
}
