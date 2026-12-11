package com.fitcrat.app.nutrition

import com.fitcrat.app.data.MealDto
import kotlin.math.max
import kotlin.math.roundToInt

enum class FitnessGoal(val label: String) {
    WeightLoss("Emagrecer"), Maintenance("Manter"), MuscleGain("Ganhar massa"),
}

data class Goals(
    val calories: Int = 2000,
    val protein: Int = 150,
    val carbs: Int = 200,
    val fats: Int = 60,
    val waterMl: Int = 2000,
)

data class Totals(
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fats: Double = 0.0,
)

/** Regras portadas de app/src/pages/nutrition/Nutrition.jsx (calcGoalsFromProfile). */
object NutritionMath {

    /** Mifflin-St Jeor + fator de atividade pelos dias de treino + ajuste pelo objetivo. */
    fun goalsFor(
        weightKg: Double,
        heightCm: Double,
        age: Int,
        male: Boolean,
        trainingDays: Int,
        goal: FitnessGoal,
    ): Goals {
        val bmr = 10 * weightKg + 6.25 * heightCm - 5 * age + if (male) 5 else -161
        val mult = when {
            trainingDays <= 1 -> 1.2
            trainingDays <= 3 -> 1.375
            trainingDays <= 5 -> 1.55
            else -> 1.725
        }
        val tdee = (bmr * mult).roundToInt()
        val calories = when (goal) {
            FitnessGoal.WeightLoss -> (tdee * 0.80).roundToInt()
            FitnessGoal.MuscleGain -> (tdee * 1.10).roundToInt()
            FitnessGoal.Maintenance -> tdee
        }
        val protein = (weightKg * when (goal) {
            FitnessGoal.WeightLoss -> 2.4
            FitnessGoal.MuscleGain -> 2.2
            FitnessGoal.Maintenance -> 1.8
        }).roundToInt()
        val fats = (calories * (if (goal == FitnessGoal.WeightLoss) 0.25 else 0.30) / 9).roundToInt()
        val carbs = max(50, ((calories - protein * 4 - fats * 9) / 4.0).roundToInt())
        val water = (weightKg * 35).roundToInt() + if (trainingDays >= 4) 500 else 0
        return Goals(calories, protein, carbs, fats, water)
    }

    fun totals(meals: List<MealDto>): Totals {
        var t = Totals()
        for (item in meals.flatMap { it.items }) {
            t = Totals(
                t.calories + (item.calories ?: 0.0),
                t.protein + (item.protein_g ?: 0.0),
                t.carbs + (item.carbs_g ?: 0.0),
                t.fats + (item.fats_g ?: 0.0),
            )
        }
        return t
    }

    /** Refeição sugerida pelo horário. */
    fun mealForHour(hour: Int): String = when {
        hour < 10 -> "Café da manhã"
        hour < 14 -> "Almoço"
        hour < 17 -> "Lanche"
        hour < 21 -> "Jantar"
        else -> "Ceia"
    }

    val MEAL_ORDER = listOf("Café da manhã", "Almoço", "Lanche", "Jantar", "Ceia")

    /** Troca vírgula por ponto e aceita vazio. */
    fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
}
