package ua.kpi.gymtracker.server

import java.util.UUID

data class ServerConfig(
    val port: Int,
    val databasePath: String,
    val jwtSecret: String
) {
    companion object {
        fun fromEnvironment(): ServerConfig = ServerConfig(
            port = System.getenv("PORT")?.toIntOrNull() ?: 8080,
            databasePath = System.getenv("DB_PATH") ?: "gymtracker.db",
            jwtSecret = System.getenv("JWT_SECRET") ?: UUID.randomUUID().toString()
        )
    }
}
