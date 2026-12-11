package com.fitcrat.app.ui.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.FoodDto
import com.fitcrat.app.data.GoalsRequest
import com.fitcrat.app.data.MealDto
import com.fitcrat.app.data.MealItemRequest
import com.fitcrat.app.data.NutritionRepository
import com.fitcrat.app.nutrition.Goals
import com.fitcrat.app.nutrition.NutritionMath
import com.fitcrat.app.nutrition.Totals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

data class NutritionUi(
    val date: LocalDate = LocalDate.now(),
    val meals: List<MealDto> = emptyList(),
    val waterMl: Int = 0,
    val goals: Goals = Goals(),
    val goalsSaved: Boolean = false,
    val loading: Boolean = false,
) {
    val totals: Totals get() = NutritionMath.totals(meals)
    val isToday: Boolean get() = date == LocalDate.now()
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class NutritionViewModel(private val repo: NutritionRepository) : ViewModel() {

    private val _ui = MutableStateFlow(NutritionUi())
    val ui: StateFlow<NutritionUi> = _ui.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()

    // ---- busca de alimentos (com debounce) ----
    private val query = MutableStateFlow("")
    private val _searching = MutableStateFlow(false)
    val searching = _searching.asStateFlow()
    fun setQuery(q: String) { query.value = q }

    val searchResults: StateFlow<List<FoodDto>> = query
        .debounce(300)
        .distinctUntilChanged()
        .mapLatest { q ->
            val text = q.trim()
            if (text.length < 2) {
                _searching.value = false
                emptyList()
            } else {
                _searching.value = true
                val result = repo.search(text)
                _searching.value = false
                result.getOrElse { _message.value = it.message; emptyList() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _popular = MutableStateFlow<List<FoodDto>>(emptyList())
    val popular = _popular.asStateFlow()
    fun loadPopular() {
        viewModelScope.launch { repo.popular().onSuccess { _popular.value = it } }
    }

    // ---- diário ----
    fun load() {
        val day = _ui.value.date
        viewModelScope.launch {
            _ui.update { it.copy(loading = true) }
            val daily = async { repo.daily(day) }
            val goals = async { repo.goals() }

            val d = daily.await()
            val g = goals.await()
            if (_ui.value.date != day) return@launch // o usuário já trocou de dia

            d.onSuccess { r -> _ui.update { it.copy(meals = r.data, waterMl = r.water) } }
                .onFailure { _message.value = it.message }
            g.onSuccess { dto ->
                if (dto != null) _ui.update {
                    it.copy(
                        goalsSaved = true,
                        goals = Goals(
                            calories = dto.daily_calories_target ?: it.goals.calories,
                            protein = dto.daily_protein_g?.roundToInt() ?: it.goals.protein,
                            carbs = dto.daily_carbs_g?.roundToInt() ?: it.goals.carbs,
                            fats = dto.daily_fats_g?.roundToInt() ?: it.goals.fats,
                            waterMl = dto.water_target_ml ?: it.goals.waterMl,
                        ),
                    )
                }
            }
            _ui.update { it.copy(loading = false) }
        }
    }

    fun changeDay(delta: Long) {
        val next = _ui.value.date.plusDays(delta)
        if (next.isAfter(LocalDate.now())) return
        _ui.update { it.copy(date = next, meals = emptyList(), waterMl = 0) }
        load()
    }

    fun goToday() {
        if (_ui.value.isToday) return
        _ui.update { it.copy(date = LocalDate.now(), meals = emptyList(), waterMl = 0) }
        load()
    }

    // ---- água (otimista; grava 500 ms depois do último toque) ----
    private var waterJob: Job? = null
    fun addWater(deltaMl: Int) {
        val day = _ui.value.date
        val value = max(0, _ui.value.waterMl + deltaMl)
        _ui.update { it.copy(waterMl = value) }
        waterJob?.cancel()
        waterJob = viewModelScope.launch {
            delay(500)
            repo.saveWater(value, day).onFailure { _message.value = "Não foi possível salvar a água: ${it.message}" }
        }
    }

    // ---- adicionar / remover ----
    fun addFood(mealName: String, food: FoodDto, portions: Double, onDone: () -> Unit) {
        fun scaled(v: Double?) = Math.round((v ?: 0.0) * portions * 10) / 10.0
        val label = food.serving_desc ?: "porção"
        val item = MealItemRequest(
            name = food.name,
            calories = ((food.calories ?: 0.0) * portions).roundToInt(),
            protein = scaled(food.protein_g),
            carbs = scaled(food.carbs_g),
            fats = scaled(food.fats_g),
            portion = if (portions == 1.0) label else "${formatPortions(portions)}x $label",
            fiber = food.fiber_g?.let { scaled(it) },
            food_id = food.id,
        )
        log(mealName, item, onDone)
    }

    fun addManual(mealName: String, name: String, kcal: Int, protein: Double, carbs: Double, fats: Double, onDone: () -> Unit) {
        log(mealName, MealItemRequest(name.trim(), kcal, protein, carbs, fats, portion = "1 porção"), onDone)
    }

    private fun log(mealName: String, item: MealItemRequest, onDone: () -> Unit) {
        if (_saving.value) return
        val day = _ui.value.date
        viewModelScope.launch {
            _saving.value = true
            repo.logMeal(mealName, listOf(item), day)
                .onSuccess { _message.value = "${item.name} adicionado em $mealName"; onDone(); load() }
                .onFailure { _message.value = "Não foi possível adicionar: ${it.message}" }
            _saving.value = false
        }
    }

    fun deleteItem(id: String) {
        viewModelScope.launch {
            repo.deleteItem(id)
                .onSuccess { load() }
                .onFailure { _message.value = "Não foi possível remover: ${it.message}" }
        }
    }

    fun saveGoals(g: Goals, onDone: () -> Unit) {
        viewModelScope.launch {
            _saving.value = true
            repo.saveGoals(GoalsRequest(g.calories, g.protein.toDouble(), g.carbs.toDouble(), g.fats.toDouble(), g.waterMl))
                .onSuccess { _ui.update { it.copy(goals = g, goalsSaved = true) }; _message.value = "Metas salvas"; onDone() }
                .onFailure { _message.value = "Não foi possível salvar as metas: ${it.message}" }
            _saving.value = false
        }
    }

    companion object {
        fun formatPortions(p: Double): String = if (p % 1.0 == 0.0) p.toInt().toString() else "%.1f".format(java.util.Locale.US, p)

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                NutritionViewModel(app.container.nutrition)
            }
        }
    }
}
