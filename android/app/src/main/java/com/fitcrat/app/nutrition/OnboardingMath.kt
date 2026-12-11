package com.fitcrat.app.nutrition

import java.time.LocalDate

enum class OnboardingStep(val title: String, val hint: String) {
    Gender("Qual é o seu sexo?", "Usado no cálculo do seu gasto de calorias."),
    Age("Quantos anos você tem?", "Entre 10 e 100 anos."),
    Weight("Qual é o seu peso?", "Em quilos, ex.: 72,5"),
    Height("Qual é a sua altura?", "Em centímetros, ex.: 175"),
    Level("Qual é o seu nível de condicionamento?", "Seja sincero: isso ajusta a dificuldade."),
    Goal("Qual é o seu objetivo?", "Define sua meta diária de calorias."),
    Days("Quantos dias por semana você treina?", "De 1 a 7 dias."),
}

data class OnboardingData(
    val male: Boolean? = null,
    val age: String = "",
    val weight: String = "",
    val height: String = "",
    val level: String? = null,
    val goal: FitnessGoal? = null,
    val days: Int? = null,
)

object OnboardingMath {
    fun canAdvance(step: OnboardingStep, d: OnboardingData): Boolean = when (step) {
        OnboardingStep.Gender -> d.male != null
        OnboardingStep.Age -> d.age.toIntOrNull() in 10..100
        OnboardingStep.Weight -> ProfileMath.validWeight(NutritionMath.parseDecimal(d.weight))
        OnboardingStep.Height -> ProfileMath.validHeight(NutritionMath.parseDecimal(d.height))
        OnboardingStep.Level -> d.level != null
        OnboardingStep.Goal -> d.goal != null
        OnboardingStep.Days -> d.days in 1..7
    }

    /** O app web pergunta a idade e grava 1º de julho do ano de nascimento (data neutra, erra no máximo meio ano). */
    fun birthDateFromAge(age: Int, today: LocalDate = LocalDate.now()): LocalDate = LocalDate.of(today.year - age, 7, 1)
}
