package ua.kpi.gymtracker

import android.app.Application
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.netty.NettyApplicationEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ua.kpi.gymtracker.data.AccountException
import ua.kpi.gymtracker.data.local.MuscleGroup
import ua.kpi.gymtracker.server.ServerConfig
import ua.kpi.gymtracker.server.module

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SyncIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var server: EmbeddedServer<NettyApplicationEngine, NettyApplicationEngine.Configuration>
    private lateinit var phone: TestEnvironment
    private lateinit var tablet: TestEnvironment

    @Before
    fun setUp() {
        val config = ServerConfig(0, folder.newFile("server.db").absolutePath, "test-secret")
        server = embeddedServer(Netty, port = 0, host = "127.0.0.1") { module(config) }.start(wait = false)
        runBlocking {
            val url = "http://127.0.0.1:${server.engine.resolvedConnectors().first().port}"
            phone = TestEnvironment(folder.root).also { it.settings.setServerUrl(url) }
            tablet = TestEnvironment(folder.root).also { it.settings.setServerUrl(url) }
        }
    }

    @After
    fun tearDown() {
        phone.database.close()
        tablet.database.close()
        server.stop(0, 0)
    }

    @Test
    fun dataAppearsOnSecondDevice() = runBlocking {
        phone.addPlan("p", "Верх", "Нотатка", Triple("bench_press", 4, 8))
        phone.addWorkout("w", "Верх", 1_000, 50, "bench_press" to listOf(70.0 to 8, 72.5 to 6))
        phone.container.exercises.saveCustom("my", "Жим у тренажері Сміта", MuscleGroup.CHEST, "Тренажер", "")
        phone.container.account.signIn("user@example.com", "password123", register = true)

        tablet.container.account.signIn("user@example.com", "password123", register = false)

        val plan = tablet.container.training.allPlans.first().single()
        assertEquals("Нотатка", plan.plan.note)
        assertEquals(4, plan.items.single().sets)
        assertEquals(995.0, tablet.container.training.history.first().single().volume, 0.0)
        assertEquals("Жим у тренажері Сміта", tablet.container.exercises.exercises.first().single().name)
    }

    @Test
    fun deletionIsSynchronized() = runBlocking {
        phone.addWorkout("w", "Верх", 1_000, 50, "bench_press" to listOf(70.0 to 8))
        phone.container.account.signIn("user@example.com", "password123", register = true)
        tablet.container.account.signIn("user@example.com", "password123", register = false)

        tablet.container.training.deleteWorkout("w")
        tablet.container.account.sync()
        phone.container.account.sync()

        assertTrue(phone.container.training.history.first().isEmpty())
    }

    @Test
    fun syncedRecordsAreNotSentAgain() = runBlocking {
        phone.addWorkout("w", "Верх", 1_000, 50, "bench_press" to listOf(70.0 to 8))
        phone.container.account.signIn("user@example.com", "password123", register = true)
        assertTrue(phone.database.workoutDao().dirty().isEmpty())
        val revision = phone.settings.current().revision
        phone.container.account.sync()
        assertEquals(revision, phone.settings.current().revision)
    }

    @Test
    fun wrongPasswordShowsServerMessage() {
        val error = assertThrows(AccountException::class.java) {
            runBlocking { phone.container.account.signIn("user@example.com", "password123", register = false) }
        }
        assertEquals("Неправильна пошта або пароль", error.message)
    }

    @Test
    fun signOutKeepsDataWhenServerIsUnavailable() = runBlocking {
        phone.addWorkout("w", "Верх", 1_000, 50, "bench_press" to listOf(70.0 to 8))
        phone.container.account.signIn("user@example.com", "password123", register = true)
        server.stop(0, 0)

        val error = runCatching { phone.container.account.signOut() }.exceptionOrNull()
        assertEquals("Немає зв'язку із сервером", error?.message)
        assertTrue(phone.settings.current().signedIn)
        assertEquals(1, phone.container.training.history.first().size)
    }

    @Test
    fun expiredSessionAsksToSignInAgain() = runBlocking {
        phone.addWorkout("w", "Верх", 1_000, 50, "bench_press" to listOf(70.0 to 8))
        phone.settings.signIn("expired-token", "user@example.com")

        val error = runCatching { phone.container.account.sync() }.exceptionOrNull()
        assertEquals("Сеанс завершився, увійдіть ще раз", error?.message)
        assertFalse(phone.settings.current().signedIn)
        assertEquals(1, phone.container.training.history.first().size)
    }

    @Test
    fun signOutClearsDevice() = runBlocking {
        phone.addWorkout("w", "Верх", 1_000, 50, "bench_press" to listOf(70.0 to 8))
        phone.container.account.signIn("user@example.com", "password123", register = true)
        phone.container.account.signOut()
        assertFalse(phone.settings.current().signedIn)
        assertTrue(phone.container.training.history.first().isEmpty())
    }
}
