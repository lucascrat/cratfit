package com.fitcrat.app.ui.profile

import com.fitcrat.app.i18n.tr
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.GoalsRequest
import com.fitcrat.app.data.NutritionRepository
import com.fitcrat.app.data.ProfileRepository
import com.fitcrat.app.data.ProfileRequest
import com.fitcrat.app.nutrition.FitnessGoal
import com.fitcrat.app.nutrition.Goals
import com.fitcrat.app.nutrition.NutritionMath
import com.fitcrat.app.nutrition.ProfileMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileForm(
    val weight: String = "",
    val height: String = "",
    val birth: String = "",
    val male: Boolean = true,
    val goal: FitnessGoal = FitnessGoal.Maintenance,
    val level: String = "beginner",
    val days: Int = 3,
)

data class ProfileUi(
    val form: ProfileForm = ProfileForm(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
) {
    /** Metas sugeridas com os dados atuais do formulário, ou null se ainda incompletos. */
    val suggestion: Goals?
        get() {
            val w = NutritionMath.parseDecimal(form.weight)
            val h = NutritionMath.parseDecimal(form.height)
            val b = ProfileMath.parseBirth(form.birth)
            if (!ProfileMath.validWeight(w) || !ProfileMath.validHeight(h) || b == null) return null
            return NutritionMath.goalsFor(w!!, h!!, ProfileMath.ageOn(b), form.male, form.days, form.goal)
        }
}

class ProfileViewModel(
    private val profiles: ProfileRepository,
    private val nutrition: NutritionRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(ProfileUi())
    val ui: StateFlow<ProfileUi> = _ui.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    init { load() }

    fun load() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            profiles.load()
                .onSuccess { p ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            form = if (p == null) it.form else ProfileForm(
                                weight = p.weight_kg?.let { w -> com.fitcrat.app.gym.GymMath.fmtKg(w) }.orEmpty(),
                                height = p.height_cm?.let { h -> com.fitcrat.app.gym.GymMath.fmtKg(h) }.orEmpty(),
                                birth = ProfileMath.birthToBr(p.birth_date),
                                male = p.gender != "female",
                                goal = ProfileMath.goalFromApi(p.primary_goal),
                                level = p.fitness_level ?: "beginner",
                                days = p.weekly_training_days ?: 3,
                            ),
                        )
                    }
                }
                .onFailure { e -> _ui.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun edit(block: (ProfileForm) -> ProfileForm) = _ui.update { it.copy(form = block(it.form)) }

    fun save() {
        val f = _ui.value.form
        val w = NutritionMath.parseDecimal(f.weight)
        val h = NutritionMath.parseDecimal(f.height)
        val b = ProfileMath.parseBirth(f.birth)
        when {
            !ProfileMath.validWeight(w) -> { _message.value = tr("Peso inválido (30 a 300 kg)"); return }
            !ProfileMath.validHeight(h) -> { _message.value = tr("Altura inválida (em cm, ex.: 175)"); return }
            b == null -> { _message.value = tr("Data de nascimento inválida (dd/mm/aaaa)"); return }
        }
        if (_ui.value.saving) return
        viewModelScope.launch {
            _ui.update { it.copy(saving = true) }
            profiles.save(
                ProfileRequest(f.level, ProfileMath.goalToApi(f.goal), w!!, h!!, b.toString(), if (f.male) "male" else "female", f.days),
            )
                .onSuccess { _message.value = tr("Perfil salvo") }
                .onFailure { _message.value = it.message ?: tr("Falha ao salvar") }
            _ui.update { it.copy(saving = false) }
        }
    }

    /** Grava as metas sugeridas como metas do diário de Nutrição. */
    fun applyGoals() {
        val g = _ui.value.suggestion ?: return
        viewModelScope.launch {
            nutrition.saveGoals(GoalsRequest(g.calories, g.protein.toDouble(), g.carbs.toDouble(), g.fats.toDouble(), g.waterMl))
                .onSuccess { _message.value = tr("Metas de nutrição atualizadas: {0} kcal/dia", g.calories) }
                .onFailure { _message.value = it.message ?: tr("Falha ao salvar metas") }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                ProfileViewModel(app.container.profile, app.container.nutrition)
            }
        }
    }
}
