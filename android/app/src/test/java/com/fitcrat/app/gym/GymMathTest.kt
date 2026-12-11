package com.fitcrat.app.gym

import org.junit.Assert.assertEquals
import org.junit.Test

class GymMathTest {
    private val draft = WorkoutDraft(
        startedAt = 0,
        exercises = listOf(
            WorkoutExercise("a", "Supino reto", listOf(WorkoutSet(80.0, 10, true), WorkoutSet(80.0, 8, true), WorkoutSet(80.0, 6, false))),
            WorkoutExercise("b", "Agachamento", listOf(WorkoutSet(100.0, 5, true))),
            WorkoutExercise("c", "Rosca", listOf(WorkoutSet(10.0, 12, false))),
        ),
    )

    @Test fun volumeCountsOnlyDoneSets() = assertEquals(80.0 * 10 + 80.0 * 8 + 100.0 * 5, GymMath.volumeKg(draft), 0.001)

    @Test fun doneSets() = assertEquals(3, GymMath.doneSets(draft))

    @Test fun caloriesOneHourAt70kg() = assertEquals(350, GymMath.calories(3600))

    @Test fun parseKgAcceptsCommaAndGarbage() {
        assertEquals(22.5, GymMath.parseKg("22,5"), 0.0)
        assertEquals(0.0, GymMath.parseKg("abc"), 0.0)
        assertEquals(999.0, GymMath.parseKg("5000"), 0.0)
    }

    @Test fun notesSkipExercisesWithoutDoneSets() {
        assertEquals("Supino reto: 10x80kg, 8x80kg\nAgachamento: 5x100kg", GymMath.notes(draft))
    }

    @Test fun titleSummarisesDoneExercises() = assertEquals("Treino: Supino reto e Agachamento", GymMath.title(draft))
}
