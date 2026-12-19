package com.fitcrat.app.run.coach

import com.fitcrat.app.run.Effort
import com.fitcrat.app.run.StatActivity
import java.time.LocalDate
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Retrato das corridas recentes: de onde o plano parte. */
data class Fitness(val vdot: Double?, val weeklyM: Double, val longest30M: Double, val longest90M: Double, val runs30: Int)

/** Faixas de ritmo em s/km (rápido..lento). */
data class Zones(val easy: IntRange, val steady: IntRange, val tempo: IntRange, val interval: IntRange, val rep: IntRange)

/**
 * Condicionamento pelo índice VDOT (Daniels & Gilbert, 1979): junta o custo de oxigênio da velocidade
 * com a fração do VO2máx que dá para sustentar naquele tempo.
 */
object FitnessMath {
    const val MIN_VDOT = 18.0
    const val MAX_VDOT = 80.0
    /** Sem nenhuma corrida registrada. */
    const val DEFAULT_VDOT = 26.0

    private fun cost(v: Double) = -4.60 + 0.182258 * v + 0.000104 * v * v
    private fun fraction(min: Double) = 0.8 + 0.1894393 * exp(-0.012778 * min) + 0.2989558 * exp(-0.1932605 * min)

    fun vdot(sec: Double, meters: Double): Double = cost(meters / (sec / 60)) / fraction(sec / 60)

    /** Ritmo (s/km) que custa [pct] do VDOT. */
    fun pace(vdot: Double, pct: Double): Int {
        val vo2 = vdot * pct + 4.60
        val v = (-0.182258 + sqrt(0.182258 * 0.182258 + 4 * 0.000104 * vo2)) / (2 * 0.000104)
        return (60_000 / v).roundToInt()
    }

    fun zones(vdot: Double) = Zones(
        easy = pace(vdot, 0.73)..pace(vdot, 0.62),
        steady = pace(vdot, 0.83)..pace(vdot, 0.78),
        tempo = pace(vdot, 0.89)..pace(vdot, 0.85),
        interval = pace(vdot, 1.00)..pace(vdot, 0.95),
        rep = pace(vdot, 1.12)..pace(vdot, 1.04),
    )

    /** Tempo previsto (s) para uma distância. */
    fun predict(vdot: Double, meters: Double): Int {
        var lo = meters / 1000 * 120; var hi = meters / 1000 * 1200
        repeat(40) { val mid = (lo + hi) / 2; if (vdot(mid, meters) > vdot) lo = mid else hi = mid }
        return hi.roundToInt()
    }

    private val SOURCES = listOf(Effort.Mile, Effort.K5, Effort.K10, Effort.Half, Effort.Marathon)

    /** Melhor desempenho de uma corrida. Ritmo mais rápido que 2:40/km é falha de GPS ou carro. */
    private fun best(a: StatActivity): Double? = buildList {
        SOURCES.forEach { e -> a.efforts[e]?.let { add(it.toDouble() to e.meters) } }
        if (a.distanceM >= 1500) add(a.durationSec.toDouble() to a.distanceM)
    }.filter { (sec, m) -> sec > 0 && sec / (m / 1000) >= 160 }.maxOfOrNull { (sec, m) -> vdot(sec, m) }

    fun assess(acts: List<StatActivity>, today: LocalDate): Fitness {
        val past = acts.filter { !it.date.isAfter(today) }
        fun last(days: Long) = past.filter { it.date.isAfter(today.minusDays(days)) }
        val m = last(30)
        return Fitness(
            vdot = last(90).mapNotNull(::best).maxOrNull()?.coerceIn(MIN_VDOT, MAX_VDOT),
            weeklyM = last(28).sumOf { it.distanceM } / 4,
            longest30M = m.maxOfOrNull { it.distanceM } ?: 0.0,
            longest90M = last(90).maxOfOrNull { it.distanceM } ?: 0.0,
            runs30 = m.size,
        )
    }

    fun suggestLevel(f: Fitness): Int = when {
        f.longest30M < 3_000 || f.weeklyM < 10_000 -> 1
        f.weeklyM < 22_000 -> 2
        f.weeklyM < 38_000 -> 3
        f.weeklyM < 58_000 -> 4
        else -> 5
    }
}
