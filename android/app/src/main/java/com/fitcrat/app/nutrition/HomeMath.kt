package com.fitcrat.app.nutrition

import com.fitcrat.app.i18n.tr
import com.fitcrat.app.data.ActivityDto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class WeekStats(val runKm: Double, val runs: Int, val workouts: Int, val kcalBurned: Int)

object HomeMath {
    /** Data local (fuso do aparelho) de uma atividade; created_at vem em UTC ISO. */
    fun localDate(createdAt: String?, zone: ZoneId = ZoneId.systemDefault()): LocalDate? =
        createdAt?.let { runCatching { Instant.parse(it).atZone(zone).toLocalDate() }.getOrNull() }

    /** Semana de segunda a domingo que contém [today]. */
    fun weekStart(today: LocalDate): LocalDate = today.minusDays((today.dayOfWeek.value - 1).toLong())

    fun week(activities: List<ActivityDto>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): WeekStats {
        val start = weekStart(today)
        val mine = activities.filter { a -> localDate(a.created_at, zone)?.let { !it.isBefore(start) && !it.isAfter(today) } == true }
        val runs = mine.filter { it.type != "gym" }
        return WeekStats(
            runKm = runs.sumOf { it.distanceKm },
            runs = runs.size,
            workouts = mine.count { it.type == "gym" },
            kcalBurned = mine.sumOf { it.calories },
        )
    }

    fun greeting(hour: Int) = when {
        hour < 12 -> tr("Bom dia")
        hour < 18 -> tr("Boa tarde")
        else -> tr("Boa noite")
    }
}
