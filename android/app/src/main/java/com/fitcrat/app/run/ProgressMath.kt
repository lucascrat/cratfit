package com.fitcrat.app.run

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.pow
import kotlin.math.roundToInt

/** Atividade resumida usada na tela de Progresso (vem de GET /activities/stats). */
data class StatActivity(
    val id: String,
    val title: String?,
    val date: LocalDate, // dia local em que a atividade aconteceu
    val distanceM: Double,
    val durationSec: Long,
    val elevationM: Double,
    val efforts: Map<Effort, Int> = emptyMap(),
)

/** Totais de uma semana (segunda a domingo). */
data class WeekSummary(
    val start: LocalDate,
    val distanceM: Double,
    val durationSec: Long,
    val elevationM: Double,
    val count: Int,
    /** Distância de cada dia, de segunda (0) a domingo (6). */
    val dayDistanceM: List<Double>,
    /** Se houve atividade no dia (mesmo com distância zero), de segunda a domingo. */
    val dayActive: List<Boolean>,
)

/** Uma marca do ranking: tempo, quando e em qual atividade. */
data class Mark(val sec: Int, val date: LocalDate, val activityId: String)

/** Tempo previsto para uma distância e a variação em relação a 4 semanas atrás (negativo = melhorou). */
data class Prediction(val target: Effort, val sec: Int, val paceSecPerKm: Int, val deltaSec: Int?)

object ProgressMath {

    /** Distâncias com previsão de desempenho. */
    val PREDICTION_TARGETS = listOf(Effort.K5, Effort.K10, Effort.Half)

    /** Esforços usados como base da previsão (curtos demais distorcem a fórmula). */
    private val PREDICTION_SOURCES = listOf(Effort.K1, Effort.Mile, Effort.K5, Effort.K10, Effort.Half, Effort.Marathon)

    /** Janela de esforços considerados "recentes" para a previsão. */
    const val PREDICTION_WINDOW_DAYS = 90L

    /** Comparação da previsão: como estava há 4 semanas. */
    const val PREDICTION_COMPARE_DAYS = 28L

    fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun week(acts: List<StatActivity>, anyDayOfWeek: LocalDate): WeekSummary {
        val start = weekStart(anyDayOfWeek)
        val end = start.plusDays(6)
        val inWeek = acts.filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
        val days = DoubleArray(7)
        val active = BooleanArray(7)
        inWeek.forEach {
            val i = ChronoUnit.DAYS.between(start, it.date).toInt()
            days[i] += it.distanceM
            active[i] = true
        }
        return WeekSummary(
            start = start,
            distanceM = inWeek.sumOf { it.distanceM },
            durationSec = inWeek.sumOf { it.durationSec },
            elevationM = inWeek.sumOf { it.elevationM },
            count = inWeek.size,
            dayDistanceM = days.toList(),
            dayActive = active.toList(),
        )
    }

    /** As últimas `weeks` semanas, da mais antiga para a atual. */
    fun lastWeeks(acts: List<StatActivity>, today: LocalDate, weeks: Int = 12): List<WeekSummary> {
        val current = weekStart(today)
        return (weeks - 1 downTo 0).map { week(acts, current.minusWeeks(it.toLong())) }
    }

    /**
     * Semanas seguidas com pelo menos uma atividade. A semana atual ainda não acabou:
     * se estiver vazia, a sequência conta a partir da semana passada (como no Strava).
     */
    fun streakWeeks(acts: List<StatActivity>, today: LocalDate): Int {
        val weeksWithActivity = acts.map { weekStart(it.date) }.toSet()
        var w = weekStart(today)
        if (w !in weeksWithActivity) w = w.minusWeeks(1)
        var n = 0
        while (w in weeksWithActivity) { n++; w = w.minusWeeks(1) }
        return n
    }

    /** Dias do mês de `today` com atividade (1..31). */
    fun monthActiveDays(acts: List<StatActivity>, today: LocalDate): Set<Int> =
        acts.filter { it.date.year == today.year && it.date.month == today.month }.map { it.date.dayOfMonth }.toSet()

    /** Ranking de uma distância: as `top` melhores, uma por atividade, da mais rápida para a mais lenta. */
    fun bestMarks(acts: List<StatActivity>, effort: Effort, top: Int = 3): List<Mark> =
        acts.mapNotNull { a -> a.efforts[effort]?.let { Mark(it, a.date, a.id) } }
            .sortedWith(compareBy<Mark> { it.sec }.thenBy { it.date })
            .take(top)

    /** Posição (1 = melhor) que um tempo teria no ranking dessa distância entre as atividades. */
    fun rank(acts: List<StatActivity>, effort: Effort, sec: Int, excludeId: String? = null): Int =
        1 + acts.count { it.id != excludeId && (it.efforts[effort] ?: Int.MAX_VALUE) < sec }

    /** Fórmula de Riegel: T2 = T1 × (D2/D1)^1,06. */
    fun riegel(sec: Int, fromM: Double, toM: Double): Double = sec * (toM / fromM).pow(1.06)

    /** Melhor previsão para `target` usando os esforços de atividades entre `from` e `to` (inclusive). */
    private fun predictAt(acts: List<StatActivity>, target: Effort, from: LocalDate, to: LocalDate): Double? =
        acts.asSequence()
            .filter { !it.date.isBefore(from) && !it.date.isAfter(to) }
            .flatMap { a -> PREDICTION_SOURCES.mapNotNull { e -> a.efforts[e]?.let { e to it } } }
            .map { (e, sec) -> riegel(sec, e.meters, target.meters) }
            .minOrNull()

    fun predictions(acts: List<StatActivity>, today: LocalDate): List<Prediction> =
        PREDICTION_TARGETS.mapNotNull { target ->
            val now = predictAt(acts, target, today.minusDays(PREDICTION_WINDOW_DAYS), today) ?: return@mapNotNull null
            val thenEnd = today.minusDays(PREDICTION_COMPARE_DAYS)
            val before = predictAt(acts, target, thenEnd.minusDays(PREDICTION_WINDOW_DAYS), thenEnd)
            val sec = now.roundToInt()
            Prediction(
                target = target,
                sec = sec,
                paceSecPerKm = (now / (target.meters / 1000)).roundToInt(),
                deltaSec = before?.let { sec - it.roundToInt() }?.takeIf { it != 0 },
            )
        }

    /** "1 min 40 s", "45 s", "1 h 2 min" (para variações). */
    fun formatDelta(sec: Int): String {
        val s = kotlin.math.abs(sec)
        return when {
            s >= 3600 -> "${s / 3600} h ${(s % 3600) / 60} min"
            s >= 60 -> if (s % 60 == 0) "${s / 60} min" else "${s / 60} min ${s % 60} s"
            else -> "$s s"
        }
    }

    /** "11,81 km" / "850 m". */
    fun formatKm(m: Double): String =
        if (m < 1000 && m > 0) "${m.roundToInt()} m" else "%.2f km".format(com.fitcrat.app.i18n.I18n.locale, m / 1000)

    /** "1h 19min" / "42min". */
    fun formatHoursMin(sec: Long): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        return if (h > 0) "${h}h ${m}min" else "${m}min"
    }
}
