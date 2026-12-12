package com.fitcrat.app.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.ActivityRepository
import com.fitcrat.app.data.RecordsStore
import com.fitcrat.app.run.StatActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProgressUi(
    val type: String = "running",
    val acts: List<StatActivity> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val weeklyGoal: Int = 3,
)

class ProgressViewModel(
    private val repo: ActivityRepository,
    private val store: RecordsStore,
    initialType: String,
) : ViewModel() {

    private val _ui = MutableStateFlow(ProgressUi(type = initialType, weeklyGoal = store.weeklyGoal(initialType)))
    val ui: StateFlow<ProgressUi> = _ui.asStateFlow()

    /** Cache por tipo: trocar de aba não refaz a busca. */
    private val cache = HashMap<String, List<StatActivity>>()

    init { load() }

    fun selectType(type: String) {
        if (type == _ui.value.type) return
        _ui.update { it.copy(type = type, weeklyGoal = store.weeklyGoal(type), acts = cache[type].orEmpty(), error = null) }
        if (cache[type] == null) load() else _ui.update { it.copy(loading = false) }
    }

    fun load() {
        val type = _ui.value.type
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            repo.stats(type)
                .onSuccess { list ->
                    cache[type] = list
                    if (_ui.value.type == type) _ui.update { it.copy(acts = list, loading = false) }
                }
                .onFailure { e -> if (_ui.value.type == type) _ui.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun setWeeklyGoal(n: Int) {
        store.setWeeklyGoal(_ui.value.type, n)
        _ui.update { it.copy(weeklyGoal = store.weeklyGoal(it.type)) }
    }

    companion object {
        fun factory(type: String) = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                ProgressViewModel(app.container.activities, app.container.records, type)
            }
        }
    }
}
