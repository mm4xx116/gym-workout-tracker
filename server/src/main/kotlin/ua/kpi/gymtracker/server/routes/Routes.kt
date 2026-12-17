package ua.kpi.gymtracker.server.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import ua.kpi.gymtracker.server.ApiException
import ua.kpi.gymtracker.server.auth.AuthService
import ua.kpi.gymtracker.server.data.SyncRepository
import ua.kpi.gymtracker.shared.SyncRequest

fun Route.authRoutes(auth: AuthService) {
    route("/api/auth") {
        post("/register") {
            call.respond(HttpStatusCode.Created, auth.register(call.receive()))
        }
        post("/login") {
            call.respond(auth.login(call.receive()))
        }
    }
}

fun Route.trainingRoutes(repository: SyncRepository) {
    get("/api/health") {
        call.respond(mapOf("status" to "ok"))
    }
    authenticate {
        post("/api/sync") {
            val request = call.receive<SyncRequest>()
            validate(request)
            call.respond(repository.sync(call.userId(), request))
        }
        get("/api/workouts") {
            call.respond(repository.workouts(call.userId()))
        }
        get("/api/stats") {
            call.respond(repository.stats(call.userId()))
        }
    }
}

private fun ApplicationCall.userId(): Int =
    principal<JWTPrincipal>()?.payload?.getClaim("userId")?.asInt()
        ?: throw ApiException(HttpStatusCode.Unauthorized, "Потрібно увійти в акаунт")

private fun validate(request: SyncRequest) {
    val validSets = request.workouts.flatMap { it.sets }.all { it.weight in 0.0..1000.0 && it.reps in 1..1000 }
    val validItems = request.plans.flatMap { it.items }.all { it.sets in 1..50 && it.reps in 1..1000 }
    val validNames = (request.exercises.map { it.name } + request.plans.map { it.name } + request.workouts.map { it.name })
        .all { it.isNotBlank() && it.length <= 200 }
    if (!validSets || !validItems || !validNames) {
        throw ApiException(HttpStatusCode.BadRequest, "Дані тренування містять некоректні значення")
    }
}
