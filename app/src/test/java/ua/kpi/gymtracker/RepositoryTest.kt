package ua.kpi.gymtracker

import android.app.Application
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ua.kpi.gymtracker.data.local.MuscleGroup

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var wger: MockWebServer
    private lateinit var env: TestEnvironment

    @Before
    fun setUp() {
        wger = MockWebServer().apply { start() }
        env = TestEnvironment(folder.root, wger.url("/").toString())
    }

    @After
    fun tearDown() {
        env.database.close()
        wger.shutdown()
    }

    @Test
    fun workoutFromPlanUsesPreviousWeights() = runBlocking {
        env.addPlan("p", "Верх", "", Triple("bench_press", 3, 8))
        env.addWorkout("old", "Верх", 1_000, 50, "bench_press" to listOf(70.0 to 8, 72.5 to 6))

        val id = env.container.training.startWorkout(env.container.training.plan("p"))
        val sets = env.database.workoutDao().find(id)!!.sortedSets

        assertEquals(listOf(70.0, 72.5, 72.5), sets.map { it.weight })
        assertEquals(listOf(8, 8, 8), sets.map { it.reps })
        assertTrue(sets.none { it.done })
    }

    @Test
    fun secondWorkoutIsNotStartedWhileFirstIsActive() = runBlocking {
        val first = env.container.training.startWorkout(null)
        assertEquals(first, env.container.training.startWorkout(null))
    }

    @Test
    fun finishKeepsOnlyCompletedSets() = runBlocking {
        env.addPlan("p", "Верх", "", Triple("bench_press", 3, 8))
        val training = env.container.training
        val id = training.startWorkout(training.plan("p"))
        assertFalse(training.finishWorkout(id))

        val set = env.database.workoutDao().find(id)!!.sortedSets.first()
        training.updateSet(set.copy(weight = 60.0, done = true))
        assertTrue(training.finishWorkout(id))

        assertEquals(1, training.history.first().single().sets.size)
        assertNull(training.activeWorkout.first())
    }

    @Test
    fun deletedWorkoutDisappearsFromHistoryAndProgress() = runBlocking {
        env.addWorkout("w", "Ноги", 1_000, 40, "squat" to listOf(100.0 to 5))
        env.container.training.deleteWorkout("w")
        assertTrue(env.container.training.history.first().isEmpty())
        assertTrue(env.container.training.progress("squat").first().points.isEmpty())
    }

    @Test
    fun catalogPrefersUkrainianTranslation() = runBlocking {
        wger.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """
                {"count": 2, "next": "https://wger.de/api/v2/exerciseinfo/?offset=20", "previous": null, "results": [
                  {"id": 73, "uuid": "a", "category": {"id": 11, "name": "Chest"},
                   "equipment": [{"id": 1, "name": "Barbell"}],
                   "translations": [
                     {"id": 1, "name": "Bench Press", "description": "<p>Lie down</p>", "language": 2},
                     {"id": 2, "name": "Жим лежачи", "description": "<p>Ляжте на лаву</p>", "language": 15}]},
                  {"id": 74, "uuid": "b", "category": {"id": 11, "name": "Chest"}, "equipment": [],
                   "translations": [{"id": 3, "name": "Bankdrücken", "description": "", "language": 1}]}
                ]}
                """.trimIndent()
            )
        )
        val page = env.container.exercises.loadCatalog(MuscleGroup.CHEST, 0)
        val exercise = page.exercises.single()
        assertEquals("Жим лежачи", exercise.name)
        assertEquals("Ляжте на лаву", exercise.description)
        assertEquals("Barbell", exercise.equipment)
        assertEquals(20, page.nextOffset)

        val request = wger.takeRequest().requestUrl!!
        assertEquals("/api/v2/exerciseinfo/", request.encodedPath)
        assertEquals("11", request.queryParameter("category"))

        env.container.exercises.addFromCatalog(exercise)
        assertEquals("Жим лежачи", env.container.exercises.exercises.first().single().name)
    }
}
