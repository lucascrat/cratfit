package com.fitcrat.app.gym

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class WorkoutSet(val kg: Double = 0.0, val reps: Int = 0, val done: Boolean = false)

@Serializable
data class WorkoutExercise(val id: String, val name: String, val sets: List<WorkoutSet> = listOf(WorkoutSet()))

/** Treino em andamento. Guardado no aparelho para sobreviver se o app for fechado. */
@Serializable
data class WorkoutDraft(val startedAt: Long, val exercises: List<WorkoutExercise> = emptyList())

object GymMath {
    /** Séries marcadas como feitas. */
    fun doneSets(d: WorkoutDraft) = d.exercises.sumOf { e -> e.sets.count { it.done } }

    /** Volume = soma de kg × repetições das séries feitas. */
    fun volumeKg(d: WorkoutDraft): Double =
        d.exercises.sumOf { e -> e.sets.filter { it.done }.sumOf { it.kg * it.reps } }

    /** Musculação ≈ 5 MET. Sem peso do usuário conhecido, assume 70 kg. */
    fun calories(durationSeconds: Int, weightKg: Double = 70.0): Int =
        (5.0 * weightKg * durationSeconds / 3600.0).roundToInt()

    fun parseKg(text: String): Double = text.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 999.0) ?: 0.0

    fun fmtKg(kg: Double): String = if (kg == kg.toLong().toDouble()) kg.toLong().toString() else "%.1f".format(kg)

    /** Texto guardado em activities.notes (limite de 1000 caracteres na API). */
    fun notes(d: WorkoutDraft): String {
        val sb = StringBuilder()
        for (e in d.exercises) {
            val sets = e.sets.filter { it.done }
            if (sets.isEmpty()) continue
            sb.append(e.name).append(": ")
                .append(sets.joinToString(", ") { "${it.reps}x${fmtKg(it.kg)}kg" })
                .append('\n')
        }
        return sb.toString().trim().take(1000)
    }

    fun title(d: WorkoutDraft): String {
        val names = d.exercises.filter { e -> e.sets.any { it.done } }.map { it.name }
        return when {
            names.isEmpty() -> tr("Treino")
            names.size <= 2 -> tr("Treino: ") + names.joinToString(tr(" e "))
            else -> tr("Treino: {0}, {1} +{2}", names[0], names[1], names.size - 2)
        }.take(255)
    }
}
