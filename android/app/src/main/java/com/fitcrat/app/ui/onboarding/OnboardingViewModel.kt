package com.fitcrat.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.AuthRepository
import com.fitcrat.app.data.GoalsRequest
import com.fitcrat.app.data.NutritionRepository
import com.fitcrat.app.data.ProfileRepository
import com.fitcrat.app.data.ProfileRequest
import com.fitcrat.app.nutrition.NutritionMath
import com.fitcrat.app.nutrition.OnboardingData
import com.fitcrat.app.nutrition.OnboardingMath
import com.fitcrat.app.nutrition.OnboardingStep
import com.fitcrat.app.nutrition.ProfileMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUi(
    val step: OnboardingStep = OnboardingStep.Gender,
    val data: OnboardingData = OnboardingData(),
    val saving: Boolean = false,
    val error: String? = null,
) {
    val canAdvance get() = OnboardingMath.canAdvance(step, data)
    val isLast get() = step == OnboardingStep.entries.last()
    val progress get() = (step.ordinal + 1f) / OnboardingStep.entries.size
}

class OnboardingViewModel(
    private val auth: AuthRepository,
    private val profiles: ProfileRepository,
    private val nutrition: NutritionRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(OnboardingUi())
    val ui: StateFlow<OnboardingUi> = _ui.asStateFlow()

    fun edit(block: (OnboardingData) -> OnboardingData) = _ui.update { it.copy(data = block(it.data), error = null) }

    fun back() = _ui.update { s -> if (s.step.ordinal == 0 || s.saving) s else s.copy(step = OnboardingStep.entries[s.step.ordinal - 1], error = null) }

    fun next() {
        val s = _ui.value
        if (!s.canAdvance || s.saving) return
        if (!s.isLast) _ui.update { it.copy(step = OnboardingStep.entries[s.step.ordinal + 1], error = null) } else finish()
    }

    /** Grava perfil, metas de nutrição e marca como concluído. Para no primeiro erro (pode tentar de novo). */
    private fun finish() {
        val d = _ui.value.data
        val weight = NutritionMath.parseDecimal(d.weight) ?: return
        val height = NutritionMath.parseDecimal(d.height) ?: return
        val age = d.age.toIntOrNull() ?: return
        val goal = d.goal ?: return
        val days = d.days ?: return
        val male = d.male ?: return

        viewModelScope.launch {
            _ui.update { it.copy(saving = true, error = null) }
            val goals = NutritionMath.goalsFor(weight, height, age, male, days, goal)

            val result = profiles.save(
                ProfileRequest(
                    d.level ?: "beginner", ProfileMath.goalToApi(goal), weight, height,
                    OnboardingMath.birthDateFromAge(age).toString(), if (male) "male" else "female", days,
                ),
            ).mapCatching {
                nutrition.saveGoals(
                    GoalsRequest(goals.calories, goals.protein.toDouble(), goals.carbs.toDouble(), goals.fats.toDouble(), goals.waterMl),
                ).getOrThrow()
            }.mapCatching { auth.completeOnboarding().getOrThrow() }

            // Em sucesso o usuário muda e a tela é trocada pelo app; em erro, fica aqui para tentar de novo.
            _ui.update { it.copy(saving = false, error = result.exceptionOrNull()?.message) }
        }
    }

    /** Pula sem preencher (o Início continua lembrando de completar o perfil). */
    fun skip() {
        if (_ui.value.saving) return
        viewModelScope.launch {
            _ui.update { it.copy(saving = true, error = null) }
            val r = auth.completeOnboarding()
            _ui.update { it.copy(saving = false, error = r.exceptionOrNull()?.message) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                OnboardingViewModel(app.container.auth, app.container.profile, app.container.nutrition)
            }
        }
    }
}
