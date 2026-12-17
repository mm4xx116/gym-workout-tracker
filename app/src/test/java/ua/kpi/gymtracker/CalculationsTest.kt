package ua.kpi.gymtracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.gymtracker.data.calculateProgress
import ua.kpi.gymtracker.data.htmlToText
import ua.kpi.gymtracker.data.local.ExerciseSetRecord
import ua.kpi.gymtracker.data.local.SetEntity
import ua.kpi.gymtracker.data.local.WorkoutEntity
import ua.kpi.gymtracker.data.local.WorkoutWithSets
import ua.kpi.gymtracker.data.summarizeWeek
import ua.kpi.gymtracker.ui.formatDuration
import ua.kpi.gymtracker.ui.formatNumber
import ua.kpi.gymtracker.ui.plural
import ua.kpi.gymtracker.ui.workout.parseReps
import ua.kpi.gymtracker.ui.workout.parseWeight
import java.time.LocalDate
import java.time.ZoneOffset

class CalculationsTest {

    private fun millis(date: LocalDate) = date.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun workout(id: String, date: LocalDate): WorkoutWithSets {
        val start = millis(date)
        return WorkoutWithSets(
            WorkoutEntity(id, "Тест", start, start + 1, start),
            listOf(
                SetEntity(1, id, "squat", "Присідання", 0, 0, 100.0, 5, done = true),
                SetEntity(2, id, "squat", "Присідання", 0, 1, 100.0, 5, done = false)
            )
        )
    }

    @Test
    fun progressIsGroupedByWorkout() {
        val progress = calculateProgress(
            listOf(
                ExerciseSetRecord("second", 200, 80.0, 5),
                ExerciseSetRecord("second", 200, 70.0, 10),
                ExerciseSetRecord("first", 100, 75.0, 8)
            )
        )
        assertEquals(listOf(100L, 200L), progress.points.map { it.date })
        assertEquals(93.3, progress.points.last().oneRepMax, 0.0)
        assertEquals(95.0, progress.bestOneRepMax, 0.0)
        assertEquals(80.0, progress.bestWeight, 0.0)
        assertEquals(5, progress.bestWeightReps)
        assertEquals(1100.0, progress.bestVolume, 0.0)
    }

    @Test
    fun emptyProgress() {
        assertTrue(calculateProgress(emptyList()).points.isEmpty())
    }

    @Test
    fun weekStartsOnMonday() {
        val tuesday = LocalDate.of(2026, 12, 15)
        val summary = summarizeWeek(
            listOf(
                workout("sunday", LocalDate.of(2026, 12, 13)),
                workout("monday", LocalDate.of(2026, 12, 14)),
                workout("next", LocalDate.of(2026, 12, 21))
            ),
            tuesday, ZoneOffset.UTC
        )
        assertEquals(1, summary.workouts)
        assertEquals(1, summary.sets)
        assertEquals(500.0, summary.volume, 0.0)
    }

    @Test
    fun userInputIsValidated() {
        assertEquals(72.5, parseWeight("72,5")!!, 0.0)
        assertNull(parseWeight(""))
        assertNull(parseWeight("-5"))
        assertNull(parseWeight("1001"))
        assertEquals(12, parseReps("12"))
        assertNull(parseReps("0"))
        assertNull(parseReps("1,5"))
    }

    @Test
    fun htmlIsConvertedToText() {
        assertEquals("Ляжте на лаву.\nВижміть & опустіть", htmlToText("<p>Ляжте на лаву.</p><p>Вижміть &amp; опустіть</p>"))
    }

    @Test
    fun ukrainianFormatting() {
        assertEquals("72,5", formatNumber(72.5))
        assertEquals("100", formatNumber(100.0))
        assertEquals("1 год 5 хв", formatDuration(65 * 60_000L))
        assertEquals("1 підхід", plural(1, "підхід", "підходи", "підходів"))
        assertEquals("3 підходи", plural(3, "підхід", "підходи", "підходів"))
        assertEquals("12 підходів", plural(12, "підхід", "підходи", "підходів"))
        assertEquals("21 підхід", plural(21, "підхід", "підходи", "підходів"))
    }
}
