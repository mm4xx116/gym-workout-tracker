package ua.kpi.gymtracker

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ua.kpi.gymtracker.ui.GymApp
import ua.kpi.gymtracker.ui.LocalAppContainer
import ua.kpi.gymtracker.ui.theme.GymTheme

@OptIn(ExperimentalRoborazziApi::class, ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "uk-w412dp-h915dp-normal-long-notround-any-420dpi-keyshidden-nonav")
class ScreensTest {

    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val compose = createComposeRule()

    private lateinit var env: TestEnvironment

    @Before
    fun setUp() {
        env = TestEnvironment(folder.root)
    }

    @After
    fun tearDown() {
        env.database.close()
    }

    private fun launch(demo: Boolean = true, dark: Boolean = false) {
        if (demo) runBlocking { env.addDemoData() }
        compose.setContent {
            GymTheme(dark) {
                CompositionLocalProvider(LocalAppContainer provides env.container) { GymApp() }
            }
        }
    }

    private fun waitText(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    private fun clickText(text: String) {
        waitText(text)
        compose.onAllNodesWithText(text).onFirst().performClick()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    @Test
    fun emptyHome() {
        launch(demo = false)
        waitText("Нова програма")
        shot("home_empty")
    }

    @Test
    fun home() {
        launch()
        waitText("Останні тренування")
        shot("home")
    }

    @Test
    fun homeDark() {
        launch(dark = true)
        waitText("Останні тренування")
        shot("home_dark")
    }

    @Test
    fun plansAndEditor() {
        launch()
        clickText("Програми")
        waitText("Понеділок і четвер")
        shot("plans")
        compose.onAllNodesWithText("Редагувати").onFirst().performClick()
        waitText("Зберегти програму")
        waitText("Жим штанги лежачи")
        shot("plan_edit")
    }

    @Test
    fun exercisesSearch() {
        launch()
        clickText("Вправи")
        waitText("Випади з гантелями")
        shot("exercises")
        compose.onNodeWithText("Пошук вправи").performTextInput("присід")
        clickText("Присідання зі штангою")
        waitText("Техніка виконання")
        waitText("Особисті рекорди")
        shot("exercise")
    }

    @Test
    fun workoutFromStartToHistory() {
        launch()
        waitText("Почати тренування")
        clickText("Почати")
        waitText("Завершити: 0 з 14")
        for (number in 1..2) {
            compose.onAllNodesWithContentDescriptionFirst("Підхід $number виконано")
            waitText("Завершити: $number з 14")
        }
        waitText("Відпочинок")
        shot("workout")
        clickText("Завершити: 2 з 14 підходів")
        waitText("Підхід 2")
        shot("details")
        val saved = runBlocking { env.container.training.history.first().first() }
        assertEquals(2, saved.sets.size)
        assertEquals(72.5, saved.sets.first().weight, 0.0)
    }

    @Test
    fun exercisePicker() {
        launch(demo = true)
        waitText("Без програми")
        clickText("Без програми")
        waitText("Вправ ще немає")
        clickText("Додати вправу")
        waitText("Оберіть вправу")
        waitText("Випади з гантелями")
        compose.waitForIdle()
        captureScreenRoboImage("build/screens/picker.png")
    }

    @Test
    fun history() {
        launch()
        clickText("Історія")
        waitText("підходів")
        shot("history")
    }

    @Test
    fun progress() {
        launch()
        clickText("Прогрес")
        waitText("Особисті рекорди")
        shot("progress")
    }

    @Test
    fun profile() {
        launch()
        waitText("Gym Tracker")
        compose.onNodeWithContentDescription("Профіль").performClick()
        waitText("Створити акаунт")
        shot("profile")
    }

    @Test
    fun profileSignedIn() {
        runBlocking {
            env.settings.signIn("token", "maksym@example.com")
            env.settings.saveSync(5, System.currentTimeMillis())
        }
        launch()
        waitText("Gym Tracker")
        compose.onNodeWithContentDescription("Профіль").performClick()
        waitText("Синхронізувати")
        shot("profile_signed")
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithContentDescriptionFirst(text: String) {
        onAllNodes(androidx.compose.ui.test.hasContentDescription(text)).onFirst().performClick()
    }
}
