package com.fitcrat.app.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class OnboardingMathTest {
    private val full = OnboardingData(true, "30", "72,5", "175", "beginner", FitnessGoal.MuscleGain, 4)

    @Test fun everyStepAdvancesWhenFilled() = OnboardingStep.entries.forEach { assertEquals(it.name, true, OnboardingMath.canAdvance(it, full)) }

    @Test fun emptyDataBlocksEveryStep() = OnboardingStep.entries.forEach { assertEquals(it.name, false, OnboardingMath.canAdvance(it, OnboardingData())) }

    @Test fun rejectsOutOfRangeValues() {
        assertEquals(false, OnboardingMath.canAdvance(OnboardingStep.Age, full.copy(age = "5")))
        assertEquals(false, OnboardingMath.canAdvance(OnboardingStep.Age, full.copy(age = "101")))
        assertEquals(false, OnboardingMath.canAdvance(OnboardingStep.Weight, full.copy(weight = "15")))
        assertEquals(false, OnboardingMath.canAdvance(OnboardingStep.Height, full.copy(height = "1,75")))
        assertEquals(false, OnboardingMath.canAdvance(OnboardingStep.Days, full.copy(days = 8)))
    }

    @Test fun birthDateIsJulyFirst() = assertEquals(LocalDate.of(1996, 7, 1), OnboardingMath.birthDateFromAge(30, LocalDate.of(2026, 12, 11)))
}
