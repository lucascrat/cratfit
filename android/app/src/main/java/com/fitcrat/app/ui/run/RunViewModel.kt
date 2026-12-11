package com.fitcrat.app.ui.run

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
import com.fitcrat.app.data.RoutePointDto
import com.fitcrat.app.data.SaveResult
import com.fitcrat.app.run.RunMath
import com.fitcrat.app.run.RunState
import com.fitcrat.app.run.RunTracker
import com.fitcrat.app.run.RunTrackingService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.ceil
import kotlin.math.roundToInt

class RunViewModel(
    private val appContext: Context,
    private val tracker: RunTracker,
    private val repo: ActivityRepository,
) : ViewModel() {

    val state: StateFlow<RunState> = tracker.state
    val pendingCount = repo.pending.count

    private val _type = MutableStateFlow("running")
    val selectedType = _type.asStateFlow()

    private val _history = MutableStateFlow<List<ActivityDto>>(emptyList())
    val history = _history.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun selectType(type: String) { _type.value = type }
    fun showMessage(text: String) { _message.value = text }
    fun clearMessage() { _message.value = null }

    fun start() {
        tracker.start(_type.value)
        RunTrackingService.start(appContext)
    }

    fun pause() = tracker.pause()
    fun resume() = tracker.resume()
    fun finish() = tracker.finish()
    fun discard() = tracker.reset()

    /** Título sugerido: "Corrida da manhã", etc. */
    fun defaultTitle(type: String): String {
        val hour = LocalTime.now().hour
        val period = when {
            hour < 5 -> "da madrugada"
            hour < 12 -> "da manhã"
            hour < 18 -> "da tarde"
            else -> "da noite"
        }
        return "${typeLabel(type)} $period"
    }

    /** Reenvia pendentes e recarrega o histórico. */
    fun refresh() {
        viewModelScope.launch {
            _loading.value = true
            val synced = repo.syncPending()
            if (synced > 0) _message.value = "$synced atividade(s) pendente(s) enviada(s)."
            repo.recent().onSuccess { _history.value = it }
            _loading.value = false
        }
    }

    fun save(title: String, effort: Int?, isPublic: Boolean, notes: String) {
        if (_saving.value) return
        val req = buildRequest(tracker.state.value, title, effort, isPublic, notes)
        viewModelScope.launch {
            _saving.value = true
            when (val r = repo.save(req)) {
                SaveResult.Sent -> { tracker.reset(); _message.value = "Atividade salva!"; refresh() }
                SaveResult.Queued -> { tracker.reset(); _message.value = "Sem internet: a atividade será enviada quando houver conexão." }
                is SaveResult.Failed -> _message.value = "Não foi possível salvar: ${r.message}"
            }
            _saving.value = false
        }
    }

    private fun buildRequest(s: RunState, title: String, effort: Int?, isPublic: Boolean, notes: String): CreateActivityRequest {
        // No máximo ~500 pontos na rota enviada (o app web também simplificava).
        val step = ceil(s.route.size / 500.0).toInt().coerceAtLeast(1)
        val points = s.route.filterIndexed { i, _ -> i % step == 0 || i == s.route.lastIndex }
            .map { RoutePointDto(it.lat, it.lng, it.timestamp, it.speed, it.altitude) }
        return CreateActivityRequest(
            title = title.trim().ifEmpty { defaultTitle(s.type) },
            type = s.type,
            distance_km = (s.distanceM / 1000.0 * 100).roundToInt() / 100.0,
            duration_seconds = s.elapsedSec.toInt(),
            pace = RunMath.formatPace(s.averagePaceSecPerKm),
            calories = s.calories,
            elevation_gain_m = (s.elevationGainM * 10).roundToInt() / 10.0,
            route_data = points,
            is_public = isPublic,
            effort_level = effort,
            notes = notes.trim().ifEmpty { null },
        )
    }

    companion object {
        fun typeLabel(type: String) = when (type) {
            "walking" -> "Caminhada"
            "cycling" -> "Ciclismo"
            else -> "Corrida"
        }

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                RunViewModel(app.applicationContext, app.container.runTracker, app.container.activities)
            }
        }
    }
}
