package com.fitcrat.app.nutrition

import com.fitcrat.app.data.HistoryDayDto
import com.fitcrat.app.data.ProfileDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class HistoryMathTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val profile = ProfileDto(weight_kg = 80.0, height_cm = 180.0, birth_date = "1996-01-10", gender = "male")

    private fun day(ago: Long, eaten: Int, exercise: Int = 0) =
        HistoryDayDto(today.minusDays(ago).toString(), eaten, exercise)

    @Test fun restingSpendUsesSedentaryFactor() {
        // 800 + 1125 - 150 + 5 = 1780; x1,2 = 2136
        assertEquals(2136, HistoryMath.restingSpend(profile, today))
        assertNull(HistoryMath.restingSpend(profile.copy(weight_kg = null), today))
    }

    @Test fun deficitMeansLosingAndExerciseCounts() {
        val data = listOf(day(1, 1800, 300), day(2, 1900), day(3, 2000, 200))
        val s = HistoryMath.summary(HistoryMath.days(data, 2136, today, 30))
        assertEquals(WeightTrend.Losing, s.trend)
        assertEquals(3, s.countedDays)
        assertEquals(-403, s.avgBalance)
    }

    @Test fun todayEmptyAndIncompleteDaysAreIgnored() {
        val data = listOf(day(0, 500), day(1, 2600), day(2, 2600), day(3, 300))
        val days = HistoryMath.days(data, 2136, today, 30)
        assertEquals(30, days.size)
        assertEquals(WeightTrend.NotEnoughData, HistoryMath.summary(days).trend)
        val more = HistoryMath.days(data + day(4, 2600), 2136, today, 30)
        assertEquals(WeightTrend.Gaining, HistoryMath.summary(more).trend)
    }
}
