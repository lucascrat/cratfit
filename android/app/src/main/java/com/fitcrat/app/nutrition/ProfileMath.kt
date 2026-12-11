package com.fitcrat.app.nutrition

import java.time.LocalDate
import java.time.format.DateTimeParseException

object ProfileMath {
    /** "25/12/1990" -> 1990-12-25, ou null se inválida/futura/absurda. */
    fun parseBirth(text: String, today: LocalDate = LocalDate.now()): LocalDate? {
        val p = text.trim().split('/')
        if (p.size != 3) return null
        return try {
            val d = LocalDate.of(p[2].toInt(), p[1].toInt(), p[0].toInt())
            if (d.isAfter(today) || d.year < 1900) null else d
        } catch (_: DateTimeParseException) { null } catch (_: NumberFormatException) { null } catch (_: java.time.DateTimeException) { null }
    }

    /** "1990-12-25" (ou com horário, como o Postgres devolve) -> "25/12/1990". */
    fun birthToBr(iso: String?): String {
        val d = iso?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return ""
        return "%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year)
    }

    fun ageOn(birth: LocalDate, today: LocalDate = LocalDate.now()): Int = java.time.Period.between(birth, today).years

    /** Só aceita peso/altura numa faixa plausível. */
    fun validWeight(kg: Double?) = kg != null && kg in 30.0..300.0
    fun validHeight(cm: Double?) = cm != null && cm in 100.0..250.0

    fun goalFromApi(v: String?) = when (v) {
        "weight_loss" -> FitnessGoal.WeightLoss
        "muscle_gain" -> FitnessGoal.MuscleGain
        else -> FitnessGoal.Maintenance
    }

    fun goalToApi(g: FitnessGoal) = when (g) {
        FitnessGoal.WeightLoss -> "weight_loss"
        FitnessGoal.MuscleGain -> "muscle_gain"
        FitnessGoal.Maintenance -> "maintenance"
    }
}
