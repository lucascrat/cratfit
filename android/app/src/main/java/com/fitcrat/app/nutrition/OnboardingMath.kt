package com.fitcrat.app.nutrition

import com.fitcrat.app.i18n.trKey

import com.fitcrat.app.i18n.tr
import java.time.LocalDate

enum class OnboardingStep(private val titlePt: String, private val hintPt: String) {
    Gender(trKey("Qual é o seu sexo?"), trKey("Usado no cálculo do seu gasto de calorias.")),
    Age(trKey("Quantos anos você tem?"), trKey("Entre 10 e 100 anos.")),
    Weight(trKey("Qual é o seu peso?"), trKey("Em quilos, ex.: 72,5")),
    Height(trKey("Qual é a sua altura?"), trKey("Em centímetros, ex.: 175")),
    Level(trKey("Qual é o seu nível de condicionamento?"), trKey("Seja sincero: isso ajusta a dificuldade.")),
    Goal(trKey("Qual é o seu objetivo?"), trKey("Define sua meta diária de calorias.")),
    Days(trKey("Quantos dias por semana você treina?"), trKey("De 1 a 7 dias."));

    val title get() = tr(titlePt)
    val hint get() = tr(hintPt)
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
