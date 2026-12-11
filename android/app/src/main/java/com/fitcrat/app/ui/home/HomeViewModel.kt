package com.fitcrat.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.ActivityDto
import com.fitcrat.app.data.ActivityRepository
import com.fitcrat.app.data.NutritionRepository
import com.fitcrat.app.data.ProfileDto
import com.fitcrat.app.data.ProfileRepository
import com.fitcrat.app.nutrition.Goals
import com.fitcrat.app.nutrition.HomeMath
import com.fitcrat.app.nutrition.NutritionMath
import com.fitcrat.app.nutrition.Totals
import com.fitcrat.app.nutrition.WeekStats
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

data class HomeUi(
    val loading: Boolean = true,
    val error: String? = null,
    val totals: Totals = Totals(),
    val goals: Goals = Goals(),
    val waterMl: Int = 0,
    val week: WeekStats = WeekStats(0.0, 0, 0, 0),
    val lastRun: ActivityDto? = null,
    val lastWorkout: ActivityDto? = null,
    val profile: ProfileDto? = null,
    val profileLoaded: Boolean = false,
)

class HomeViewModel(
    private val nutrition: NutritionRepository,
    private val activities: ActivityRepository,
    private val profiles: ProfileRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(HomeUi())
    val ui: StateFlow<HomeUi> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            val today = LocalDate.now()
            val meals = async { nutrition.daily(today) }
            val goals = async { nutrition.goals() }
            val acts = async { activities.recent(50) }
            val prof = async { profiles.load() }

            val m = meals.await(); val g = goals.await(); val a = acts.await(); val p = prof.await()
            _ui.update { s ->
                var n = s.copy(loading = false)
                m.onSuccess { r -> n = n.copy(totals = NutritionMath.totals(r.data), waterMl = r.water) }
                g.onSuccess { dto ->
                    if (dto != null) n = n.copy(
                        goals = Goals(
                            dto.daily_calories_target ?: n.goals.calories,
                            dto.daily_protein_g?.roundToInt() ?: n.goals.protein,
                            dto.daily_carbs_g?.roundToInt() ?: n.goals.carbs,
                            dto.daily_fats_g?.roundToInt() ?: n.goals.fats,
                            dto.water_target_ml ?: n.goals.waterMl,
                        ),
                    )
                }
                a.onSuccess { list ->
                    n = n.copy(
                        week = HomeMath.week(list, today),
                        lastRun = list.firstOrNull { it.type != "gym" },
                        lastWorkout = list.firstOrNull { it.type == "gym" },
                    )
                }
                p.onSuccess { n = n.copy(profile = it, profileLoaded = true) }
                // só mostra erro se NADA carregou (provável falta de conexão)
                if (m.isFailure && a.isFailure) n = n.copy(error = m.exceptionOrNull()?.message)
                n
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                HomeViewModel(app.container.nutrition, app.container.activities, app.container.profile)
            }
        }
    }
}
