package ua.kpi.gymtracker.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import org.slf4j.event.Level
import ua.kpi.gymtracker.server.auth.AuthService
import ua.kpi.gymtracker.server.auth.TokenService
import ua.kpi.gymtracker.server.data.AppDatabase
import ua.kpi.gymtracker.server.data.SyncRepository
import ua.kpi.gymtracker.server.data.UserRepository
import ua.kpi.gymtracker.server.routes.authRoutes
import ua.kpi.gymtracker.server.routes.trainingRoutes
import ua.kpi.gymtracker.shared.ErrorResponse

class ApiException(val status: HttpStatusCode, override val message: String) : RuntimeException(message)

fun main() {
    val config = ServerConfig.fromEnvironment()
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") { module(config) }.start(wait = true)
}

fun Application.module(config: ServerConfig) {
    val database = AppDatabase(config.databasePath)
    val tokens = TokenService(config.jwtSecret)
    val auth = AuthService(UserRepository(database), tokens)
    val sync = SyncRepository(database)

    install(CallLogging) { level = Level.INFO }
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    install(StatusPages) {
        exception<ApiException> { call, cause ->
            call.respond(cause.status, ErrorResponse(cause.message))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("Некоректний запит"))
        }
        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Unhandled error", cause)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Внутрішня помилка сервера"))
        }
    }
    install(Authentication) {
        jwt {
            verifier(tokens.verifier)
            validate { credential -> credential.payload.getClaim("userId").asInt()?.let { JWTPrincipal(credential.payload) } }
            challenge { _, _ -> call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Потрібно увійти в акаунт")) }
        }
    }
    routing {
        authRoutes(auth)
        trainingRoutes(sync)
    }
}
