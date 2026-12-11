package com.fitcrat.app.nutrition

import com.fitcrat.app.data.ActivityDto
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.JsonPrimitive

class HomeMathTest {
    private val utc = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 11) // sexta

    private fun act(type: String, at: String, km: Double = 0.0, kcal: Int = 100) =
        ActivityDto(id = at + type, type = type, distance_km = JsonPrimitive(km.toString()), calories = kcal, created_at = at)

    @Test fun weekStartsOnMonday() = assertEquals(LocalDate.of(2026, 12, 7), HomeMath.weekStart(today))

    @Test fun weekCountsOnlyCurrentWeek() {
        val s = HomeMath.week(listOf(
            act("running", "2026-12-08T10:00:00Z", 5.0), act("running", "2026-12-11T06:00:00Z", 3.5),
            act("gym", "2026-12-09T20:00:00Z"), act("running", "2026-12-06T10:00:00Z", 10.0), // domingo anterior: fora
        ), today, utc)
        assertEquals(8.5, s.runKm, 0.001); assertEquals(2, s.runs); assertEquals(1, s.workouts); assertEquals(300, s.kcalBurned)
    }

    @Test fun usesDeviceTimezoneForDay() {
        // 02:00 UTC de sábado = 23:00 de sexta em Brasília
        val d = HomeMath.localDate("2026-12-12T02:00:00Z", ZoneId.of("America/Sao_Paulo"))
        assertEquals(LocalDate.of(2026, 12, 11), d)
    }

    @Test fun greetingByHour() { assertEquals("Bom dia", HomeMath.greeting(8)); assertEquals("Boa tarde", HomeMath.greeting(15)); assertEquals("Boa noite", HomeMath.greeting(22)) }
}
