package com.fitcrat.app.run

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressMathTest {

    // sábado, 12/12/2026 — a semana começa na segunda 07/12
    private val today = LocalDate.of(2026, 12, 12)

    private fun act(id: String, date: LocalDate, km: Double, sec: Long = 1800, elev: Double = 0.0, efforts: Map<Effort, Int> = emptyMap()) =
        StatActivity(id, null, date, km * 1000, sec, elev, efforts)

    @Test fun weekStartsOnMonday() {
        assertEquals(LocalDate.of(2026, 12, 7), ProgressMath.weekStart(today))
        assertEquals(LocalDate.of(2026, 12, 7), ProgressMath.weekStart(LocalDate.of(2026, 12, 7)))
        assertEquals(LocalDate.of(2026, 12, 7), ProgressMath.weekStart(LocalDate.of(2026, 12, 13)))
    }

    @Test fun weekSumsOnlyThisWeekAndFillsDays() {
        val acts = listOf(
            act("a", LocalDate.of(2026, 12, 8), 1.7, 600, 10.0),  // terça
            act("b", LocalDate.of(2026, 12, 10), 3.7, 1200, 20.0), // quinta
            act("c", LocalDate.of(2026, 12, 12), 6.4, 2200, 26.0), // sábado
            act("old", LocalDate.of(2026, 12, 6), 9.0),            // domingo da semana passada
        )
        val w = ProgressMath.week(acts, today)
        assertEquals(11800.0, w.distanceM, 0.01)
        assertEquals(4000L, w.durationSec)
        assertEquals(56.0, w.elevationM, 0.01)
        assertEquals(3, w.count)
        assertEquals(listOf(false, true, false, true, false, true, false), w.dayActive)
        assertEquals(3700.0, w.dayDistanceM[3], 0.01)
    }

    @Test fun lastWeeksIsOldestFirstAndEndsThisWeek() {
        val acts = listOf(act("a", today, 5.0), act("b", today.minusWeeks(11), 2.0), act("c", today.minusWeeks(12), 9.0))
        val weeks = ProgressMath.lastWeeks(acts, today)
        assertEquals(12, weeks.size)
        assertEquals(2000.0, weeks.first().distanceM, 0.01)
        assertEquals(5000.0, weeks.last().distanceM, 0.01)
    }

    @Test fun streakCountsConsecutiveWeeksAndToleratesEmptyCurrentWeek() {
        val acts = listOf(act("a", today, 1.0), act("b", today.minusWeeks(1), 1.0), act("c", today.minusWeeks(3), 1.0))
        assertEquals(2, ProgressMath.streakWeeks(acts, today))
        // semana atual vazia: conta a partir da passada
        val noCurrent = listOf(act("b", today.minusWeeks(1), 1.0), act("c", today.minusWeeks(2), 1.0))
        assertEquals(2, ProgressMath.streakWeeks(noCurrent, today))
        assertEquals(0, ProgressMath.streakWeeks(listOf(act("x", today.minusWeeks(3), 1.0)), today))
    }

    @Test fun bestMarksAreTopThreeOnePerActivity() {
        val acts = listOf(
            act("a", today.minusDays(1), 5.0, efforts = mapOf(Effort.K5 to 1614)),
            act("b", today.minusYears(1), 5.0, efforts = mapOf(Effort.K5 to 1812)),
            act("c", today.minusDays(5), 5.0, efforts = mapOf(Effort.K5 to 1700)),
            act("d", today.minusDays(9), 5.0, efforts = mapOf(Effort.K5 to 2000)),
            act("e", today, 3.0, efforts = mapOf(Effort.K1 to 280)),
        )
        val top = ProgressMath.bestMarks(acts, Effort.K5)
        assertEquals(listOf("a", "c", "b"), top.map { it.activityId })
        assertEquals(1614, top[0].sec)
        assertEquals(3, ProgressMath.rank(acts, Effort.K5, 1750))
        assertEquals(1, ProgressMath.rank(acts, Effort.K5, 1614, excludeId = "a"))
    }

    @Test fun riegelMatchesKnownValues() {
        // 5 km em 25:00 -> 10 km em ~52:07
        assertEquals(3127.0, ProgressMath.riegel(1500, 5000.0, 10000.0), 2.0)
    }

    @Test fun predictionsUseRecentEffortsAndShowImprovement() {
        val acts = listOf(
            act("now", today.minusDays(3), 5.0, efforts = mapOf(Effort.K5 to 1614)),   // 26:54
            act("then", today.minusDays(40), 5.0, efforts = mapOf(Effort.K5 to 1714)), // 28:34
        )
        val p = ProgressMath.predictions(acts, today)
        val p5 = p.first { it.target == Effort.K5 }
        assertEquals(1614, p5.sec)
        assertEquals(-100, p5.deltaSec)
        assertTrue(p.any { it.target == Effort.K10 })
        assertTrue(kotlin.math.abs(p5.paceSecPerKm - 323) <= 1) // 1614 s / 5 km
    }

    @Test fun noPredictionWithoutRecentEfforts() {
        val acts = listOf(act("old", today.minusDays(200), 5.0, efforts = mapOf(Effort.K5 to 1500)))
        assertTrue(ProgressMath.predictions(acts, today).isEmpty())
        val onlyOne = listOf(act("a", today.minusDays(2), 5.0, efforts = mapOf(Effort.K5 to 1500)))
        assertNull(ProgressMath.predictions(onlyOne, today).first().deltaSec)
    }

    @Test fun formats() {
        assertEquals("1 min 40 s", ProgressMath.formatDelta(-100))
        assertEquals("45 s", ProgressMath.formatDelta(45))
        assertEquals("2 min", ProgressMath.formatDelta(120))
        assertEquals("11,81 km", ProgressMath.formatKm(11810.0))
        assertEquals("1h 19min", ProgressMath.formatHoursMin(4740))
        assertEquals("42min", ProgressMath.formatHoursMin(2520))
    }
}
