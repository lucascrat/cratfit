package com.fitcrat.app.ui.gym

import com.fitcrat.app.i18n.I18n
import com.fitcrat.app.i18n.tr
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.ActivityDto
import com.fitcrat.app.data.ActivityRepository
import com.fitcrat.app.data.CreateActivityRequest
import com.fitcrat.app.data.ExerciseDto
import com.fitcrat.app.data.GymRepository
import com.fitcrat.app.data.MuscleGroupDto
import com.fitcrat.app.data.ProfileRepository
import com.fitcrat.app.data.SaveResult
import com.fitcrat.app.gym.GymMath
import com.fitcrat.app.gym.WorkoutDraft
import com.fitcrat.app.gym.WorkoutExercise
import com.fitcrat.app.gym.WorkoutSet
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

data class LibraryUi(
    val groups: List<MuscleGroupDto> = emptyList(),
    val group: String? = null,
    val query: String = "",
    val items: List<ExerciseDto> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

@OptIn(FlowPreview::class)
class GymViewModel(
    context: Context,
    private val gym: GymRepository,
    private val activities: ActivityRepository,
    private val profiles: ProfileRepository,
    private val json: Json,
) : ViewModel() {

    private val prefs = context.getSharedPreferences("gym_draft", Context.MODE_PRIVATE)

    // ---- treino em andamento (persistido a cada mudança) ----
    private val _draft = MutableStateFlow<WorkoutDraft?>(load())
    val draft: StateFlow<WorkoutDraft?> = _draft.asStateFlow()

    private fun load(): WorkoutDraft? =
        prefs.getString("draft", null)?.let { runCatching { json.decodeFromString(WorkoutDraft.serializer(), it) }.getOrNull() }

    private fun update(d: WorkoutDraft?) {
        _draft.value = d
        prefs.edit().apply {
            if (d == null) remove("draft") else putString("draft", json.encodeToString(WorkoutDraft.serializer(), d))
        }.apply()
    }

    private fun edit(block: (WorkoutDraft) -> WorkoutDraft) {
        val d = _draft.value ?: return
        update(block(d))
    }

    fun addExercise(e: ExerciseDto) {
        val d = _draft.value ?: WorkoutDraft(startedAt = System.currentTimeMillis())
        if (d.exercises.any { it.id == e.id }) { _message.value = tr("{0} já está no treino", e.name); return }
        update(d.copy(exercises = d.exercises + WorkoutExercise(e.id, e.name)))
        _message.value = tr("{0} adicionado ao treino", e.name)
    }

    fun removeExercise(index: Int) = edit { d -> d.copy(exercises = d.exercises.filterIndexed { i, _ -> i != index }) }

    private fun editExercise(ei: Int, block: (WorkoutExercise) -> WorkoutExercise) = edit { d ->
        d.copy(exercises = d.exercises.mapIndexed { i, e -> if (i == ei) block(e) else e })
    }

    fun addSet(ei: Int) = editExercise(ei) { e ->
        // nova série repete a anterior (carga e repetições), como no app de academia
        val last = e.sets.lastOrNull()
        e.copy(sets = e.sets + WorkoutSet(last?.kg ?: 0.0, last?.reps ?: 0))
    }

    fun removeSet(ei: Int, si: Int) = editExercise(ei) { e ->
        e.copy(sets = e.sets.filterIndexed { i, _ -> i != si }.ifEmpty { listOf(WorkoutSet()) })
    }

    fun updateSet(ei: Int, si: Int, block: (WorkoutSet) -> WorkoutSet) = editExercise(ei) { e ->
        e.copy(sets = e.sets.mapIndexed { i, s -> if (i == si) block(s) else s })
    }

    fun discard() = update(null)

    // ---- finalizar ----
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    fun finish(onSaved: () -> Unit) {
        val d = _draft.value ?: return
        if (_saving.value) return
        if (GymMath.doneSets(d) == 0) { _message.value = tr("Marque ao menos uma série como feita"); return }
        viewModelScope.launch {
            _saving.value = true
            val seconds = ((System.currentTimeMillis() - d.startedAt) / 1000).toInt().coerceAtLeast(60)
            val req = CreateActivityRequest(
                title = GymMath.title(d),
                type = "gym",
                distance_km = 0.0,
                duration_seconds = seconds,
                pace = "0:00",
                calories = GymMath.calories(seconds, profiles.profile.value?.weight_kg ?: 70.0),
                elevation_gain_m = 0.0,
                route_data = emptyList(),
                is_public = false,
                notes = GymMath.notes(d),
            )
            when (val r = activities.save(req)) {
                is SaveResult.Sent -> { update(null); _message.value = tr("Treino salvo!"); onSaved(); loadHistory() }
                SaveResult.Queued -> { update(null); _message.value = tr("Sem internet: treino guardado e será enviado depois"); onSaved() }
                is SaveResult.Failed -> _message.value = r.message
            }
            _saving.value = false
        }
    }

    // ---- biblioteca ----
    private val _lib = MutableStateFlow(LibraryUi())
    val lib: StateFlow<LibraryUi> = _lib.asStateFlow()
    private val queries = MutableStateFlow("")

    init {
        // a biblioteca vem do servidor já traduzida: busca de novo quando o idioma muda
        viewModelScope.launch {
            I18n.language.collect { gym.muscleGroups().onSuccess { g -> _lib.value = _lib.value.copy(groups = g) } }
        }
        viewModelScope.launch { I18n.language.drop(1).collect { reloadLibrary() } }
        viewModelScope.launch {
            queries.debounce(300).distinctUntilChanged().collect { reloadLibrary() }
        }
        viewModelScope.launch { if (profiles.profile.value == null) profiles.load() }
        loadHistory()
    }

    fun setQuery(q: String) { _lib.value = _lib.value.copy(query = q); queries.value = q }

    fun setGroup(id: String?) {
        _lib.value = _lib.value.copy(group = if (_lib.value.group == id) null else id)
        viewModelScope.launch { reloadLibrary() }
    }

    fun retryLibrary() { viewModelScope.launch { reloadLibrary() } }

    private suspend fun reloadLibrary() {
        val s = _lib.value
        _lib.value = s.copy(loading = true, error = null)
        gym.exercises(s.group, s.query)
            .onSuccess { _lib.value = _lib.value.copy(items = it, loading = false) }
            .onFailure { _lib.value = _lib.value.copy(loading = false, error = it.message) }
    }

    // ---- histórico (atividades tipo gym) ----
    private val _history = MutableStateFlow<List<ActivityDto>>(emptyList())
    val history: StateFlow<List<ActivityDto>> = _history.asStateFlow()

    fun loadHistory() {
        viewModelScope.launch {
            activities.recent(50).onSuccess { list -> _history.value = list.filter { it.type == "gym" } }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                GymViewModel(app.applicationContext, app.container.gym, app.container.activities, app.container.profile, app.container.json)
            }
        }
    }
}
