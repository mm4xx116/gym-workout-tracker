package ua.kpi.gymtracker.shared

import org.junit.Assert.assertEquals
import org.junit.Test

class StrengthTest {

    private fun set(weight: Double, reps: Int) = SetDto("bench", "Жим лежачи", 0, 0, weight, reps)

    @Test
    fun singleRepEqualsWeight() {
        assertEquals(100.0, Strength.oneRepMax(100.0, 1), 0.0)
    }

    @Test
    fun epleyFormulaForSeveralReps() {
        assertEquals(100.0, Strength.oneRepMax(75.0, 10), 0.0)
        assertEquals(93.3, Strength.oneRepMax(80.0, 5), 0.0)
    }

    @Test
    fun zeroForInvalidInput() {
        assertEquals(0.0, Strength.oneRepMax(0.0, 10), 0.0)
        assertEquals(0.0, Strength.oneRepMax(50.0, 0), 0.0)
    }

    @Test
    fun volumeIsSumOfWeightAndReps() {
        assertEquals(1450.0, Strength.volume(listOf(set(80.0, 10), set(65.0, 10))), 0.0)
    }
}
