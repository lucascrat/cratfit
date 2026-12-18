package com.fitcrat.app.nutrition

import com.fitcrat.app.data.HistoryDayDto
import com.fitcrat.app.data.ProfileDto
import java.time.LocalDate
import java.time.Period
import kotlin.math.roundToInt

/** Um dia do histórico já com o gasto estimado. */
data class DayBalance(
    val date: LocalDate,
    val eaten: Int,
    val exercise: Int,
    /** Gasto do dia (metabolismo + exercício); null sem perfil completo. */
    val spent: Int?,
    /** Entra na tendência: dia encerrado e com o diário preenchido. */
    val counts: Boolean,
) {
    /** Comido menos gasto: negativo = déficit (emagrecendo). */
    val balance: Int? get() = if (spent == null || eaten == 0) null else eaten - spent
}

enum class WeightTrend { Losing, Gaining, Stable, NotEnoughData }

data class TrendSummary(val trend: WeightTrend, val countedDays: Int, val avgBalance: Int, val kgPerWeek: Double)

/**
 * Estimativa de emagrecimento pelo balanço calórico. O exercício registrado é somado à parte,
 * por isso o metabolismo usa o fator sedentário (1,2) e não conta o treino duas vezes.
 */
object HistoryMath {
    const val KCAL_PER_KG = 7700.0
    const val MIN_DAYS = 3
    private const val STABLE_KCAL = 100

    /** Gasto de um dia sem exercício; null se faltar peso, altura, nascimento ou sexo. */
    fun restingSpend(p: ProfileDto?, today: LocalDate = LocalDate.now()): Int? {
        val weight = p?.weight_kg ?: return null
        val height = p.height_cm ?: return null
        val birth = p.birth_date?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        val male = when (p.gender) { "male" -> true; "female" -> false; else -> return null }
        val bmr = 10 * weight + 6.25 * height - 5 * Period.between(birth, today).years + if (male) 5 else -161
        return (bmr * 1.2).roundToInt()
    }

    /** Todos os dias do período, do mais recente ao mais antigo, inclusive os vazios. */
    fun days(data: List<HistoryDayDto>, resting: Int?, today: LocalDate, count: Int): List<DayBalance> {
        val byDate = data.associateBy { it.date }
        return (0 until count).map { i ->
            val date = today.minusDays(i.toLong())
            val d = byDate[date.toString()]
            val eaten = d?.calories_in ?: 0
            val exercise = d?.exercise_kcal ?: 0
            // menos de metade do metabolismo é quase sempre diário incompleto, não dieta
            val complete = resting != null && eaten >= resting / 2
            DayBalance(date, eaten, exercise, resting?.let { it + exercise }, counts = i > 0 && complete)
        }
    }

    fun summary(days: List<DayBalance>): TrendSummary {
        val balances = days.filter { it.counts }.mapNotNull { it.balance }
        if (balances.size < MIN_DAYS) return TrendSummary(WeightTrend.NotEnoughData, balances.size, 0, 0.0)
        val avg = balances.average().roundToInt()
        val trend = when {
            avg < -STABLE_KCAL -> WeightTrend.Losing
            avg > STABLE_KCAL -> WeightTrend.Gaining
            else -> WeightTrend.Stable
        }
        return TrendSummary(trend, balances.size, avg, avg * 7 / KCAL_PER_KG)
    }
}
