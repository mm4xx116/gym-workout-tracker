package ua.kpi.gymtracker.server

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.kpi.gymtracker.shared.AuthRequest
import ua.kpi.gymtracker.shared.AuthResponse
import ua.kpi.gymtracker.shared.PlanDto
import ua.kpi.gymtracker.shared.PlanItemDto
import ua.kpi.gymtracker.shared.SetDto
import ua.kpi.gymtracker.shared.StatsDto
import ua.kpi.gymtracker.shared.SyncRequest
import ua.kpi.gymtracker.shared.SyncResponse
import ua.kpi.gymtracker.shared.WorkoutDto

class ServerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun runServer(block: suspend (HttpClient) -> Unit) = testApplication {
        val path = folder.newFile().absolutePath
        application { module(ServerConfig(0, path, "test-secret")) }
        block(createClient { install(ContentNegotiation) { json() } })
    }

    private suspend fun HttpClient.register(email: String = "maksym@example.com"): String =
        post("/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(AuthRequest(email, "password123"))
        }.body<AuthResponse>().token

    private suspend fun HttpClient.sync(token: String, request: SyncRequest): HttpResponse = post("/api/sync") {
        bearerAuth(token)
        contentType(ContentType.Application.Json)
        setBody(request)
    }

    private fun workout(id: String, updatedAt: Long = 100, deleted: Boolean = false, weight: Double = 80.0) = WorkoutDto(
        id, "Верх тіла", 1_000, 2_000,
        listOf(
            SetDto("bench", "Жим лежачи", 0, 0, weight, 5),
            SetDto("bench", "Жим лежачи", 0, 1, 70.0, 10)
        ),
        updatedAt, deleted
    )

    @Test
    fun registrationAndLogin() = runServer { client ->
        client.register()
        val login = client.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(AuthRequest("Maksym@Example.com", "password123"))
        }
        assertEquals(HttpStatusCode.OK, login.status)
        assertTrue(login.body<AuthResponse>().token.isNotBlank())
    }

    @Test
    fun duplicateEmailIsRejected() = runServer { client ->
        client.register()
        val second = client.post("/api/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(AuthRequest("maksym@example.com", "password456"))
        }
        assertEquals(HttpStatusCode.Conflict, second.status)
    }

    @Test
    fun wrongPasswordIsRejected() = runServer { client ->
        client.register()
        val response = client.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(AuthRequest("maksym@example.com", "wrong-password"))
        }
        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun syncRequiresToken() = runServer { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.sync("invalid", SyncRequest(0)).status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/stats").status)
    }

    @Test
    fun secondDeviceReceivesData() = runServer { client ->
        val token = client.register()
        val plan = PlanDto("p1", "Фулбаді", "", listOf(PlanItemDto("squat", "Присідання", 4, 8)), 100)
        client.sync(token, SyncRequest(0, plans = listOf(plan), workouts = listOf(workout("w1"))))

        val received = client.sync(token, SyncRequest(0)).body<SyncResponse>()
        assertEquals(listOf(plan), received.plans)
        assertEquals(listOf(workout("w1")), received.workouts)

        val nothingNew = client.sync(token, SyncRequest(received.revision)).body<SyncResponse>()
        assertTrue(nothingNew.plans.isEmpty() && nothingNew.workouts.isEmpty())
    }

    @Test
    fun olderChangeDoesNotOverwriteNewer() = runServer { client ->
        val token = client.register()
        val first = client.sync(token, SyncRequest(0, workouts = listOf(workout("w1", 200, weight = 90.0)))).body<SyncResponse>()
        val second = client.sync(token, SyncRequest(first.revision, workouts = listOf(workout("w1", 100)))).body<SyncResponse>()
        assertEquals(90.0, second.workouts.single().sets.first().weight, 0.0)
    }

    @Test
    fun usersDoNotSeeEachOther() = runServer { client ->
        val first = client.register("first@example.com")
        val second = client.register("second@example.com")
        client.sync(first, SyncRequest(0, workouts = listOf(workout("w1"))))
        assertTrue(client.sync(second, SyncRequest(0)).body<SyncResponse>().workouts.isEmpty())
    }

    @Test
    fun invalidSetIsRejected() = runServer { client ->
        val token = client.register()
        val response = client.sync(token, SyncRequest(0, workouts = listOf(workout("w1", weight = -5.0))))
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun statsSkipDeletedWorkouts() = runServer { client ->
        val token = client.register()
        client.sync(token, SyncRequest(0, workouts = listOf(workout("w1"), workout("w2", deleted = true))))
        val stats = client.get("/api/stats") { bearerAuth(token) }.body<StatsDto>()
        assertEquals(1, stats.workouts)
        assertEquals(1100.0, stats.volume, 0.0)
        assertEquals(93.3, stats.bestLifts.single().oneRepMax, 0.0)
    }
}
