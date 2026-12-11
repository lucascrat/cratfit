package com.fitcrat.app.nutrition

import com.fitcrat.app.data.MealDto
import com.fitcrat.app.data.MealItemDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NutritionMathTest {

    @Test fun `metas de manutencao batem com o app web`() {
        // Mesmo caso calculado à mão a partir do JS: 70 kg, 170 cm, 25 anos, homem, 3 dias.
        val g = NutritionMath.goalsFor(70.0, 170.0, 25, true, 3, FitnessGoal.Maintenance)
        assertEquals(2258, g.calories)
        assertEquals(126, g.protein)
        assertEquals(75, g.fats)
        assertEquals(270, g.carbs)
        assertEquals(2450, g.waterMl)
    }

    @Test fun `emagrecer reduz 20 por cento e sobe proteina`() {
        val m = NutritionMath.goalsFor(70.0, 170.0, 25, true, 3, FitnessGoal.Maintenance)
        val l = NutritionMath.goalsFor(70.0, 170.0, 25, true, 3, FitnessGoal.WeightLoss)
        assertEquals(m.calories * 0.8, l.calories.toDouble(), 1.0)
        assertEquals(168, l.protein)
    }

    @Test fun `agua ganha 500 ml com 4 ou mais dias de treino`() {
        val a = NutritionMath.goalsFor(80.0, 180.0, 30, false, 3, FitnessGoal.Maintenance)
        val b = NutritionMath.goalsFor(80.0, 180.0, 30, false, 4, FitnessGoal.Maintenance)
        assertEquals(a.waterMl + 500, b.waterMl)
    }

    @Test fun `totais somam itens e ignoram valores ausentes`() {
        val meals = listOf(
            MealDto("1", "Almoço", meal_items = listOf(
                MealItemDto("a", "Arroz", calories = 128.0, protein_g = 2.5, carbs_g = 28.1, fats_g = 0.2),
                MealItemDto("b", "Feijão", calories = 77.0, protein_g = 4.8),
            )),
            MealDto("2", "Ceia"), // sem itens (json_agg devolve null)
        )
        val t = NutritionMath.totals(meals)
        assertEquals(205.0, t.calories, 0.001)
        assertEquals(7.3, t.protein, 0.001)
        assertEquals(28.1, t.carbs, 0.001)
    }

    @Test fun `refeicao sugerida por horario`() {
        assertEquals("Café da manhã", NutritionMath.mealForHour(7))
        assertEquals("Almoço", NutritionMath.mealForHour(12))
        assertEquals("Ceia", NutritionMath.mealForHour(23))
    }

    @Test fun `decimal aceita virgula`() {
        assertEquals(12.5, NutritionMath.parseDecimal("12,5")!!, 0.0)
        assertNull(NutritionMath.parseDecimal("abc"))
    }
}
