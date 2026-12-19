package com.fitcrat.app.data

import android.content.Context
import com.fitcrat.app.run.RunState
import com.fitcrat.app.run.StatActivity
import com.fitcrat.app.run.coach.CoachGuide
import com.fitcrat.app.run.coach.CoachPlan
import com.fitcrat.app.run.coach.CoachPlanner
import com.fitcrat.app.run.coach.CoachSession
import com.fitcrat.app.run.coach.Goal
import com.fitcrat.app.run.coach.GuideState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Plano do Treinador: guardado no aparelho (funciona sem internet) e na conta. Também conduz o treino guiado.
 * [userId] separa as contas que usam o mesmo celular.
 */
class CoachRepository(
    context: Context,
    private val json: Json,
    private val client: ApiClient,
    private val activities: ActivityRepository,
    private val userId: () -> String?,
) {
    private val prefs = context.getSharedPreferences("coach", Context.MODE_PRIVATE)
    private val lock = Mutex()

    data class State(val user: String? = null, val loading: Boolean = false, val plan: CoachPlan? = null, val acts: List<StatActivity>? = null, val error: String? = null)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Treino escolhido na tela do Treinador, esperando a tela de Corrida começar a gravar. */
    val armed = MutableStateFlow<CoachSession?>(null)

    val guide = CoachGuide(
        save = { g -> prefs.edit().putString("guide", g?.let { json.encodeToString(GuideState.serializer(), it) }).apply() },
        initial = prefs.getString("guide", null)?.let { runCatching { json.decodeFromString(GuideState.serializer(), it) }.getOrNull() },
    )

    private fun local(u: String): CoachPlan? =
        prefs.getString("plan_$u", null)?.let { runCatching { json.decodeFromString(CoachPlan.serializer(), it) }.getOrNull() }

    private fun dirty(u: String) = prefs.getBoolean("dirty_$u", false)

    private fun store(u: String, plan: CoachPlan?, dirty: Boolean) {
        prefs.edit().putString("plan_$u", plan?.let { json.encodeToString(CoachPlan.serializer(), it) }).putBoolean("dirty_$u", dirty).apply()
        if (userId() == u) _state.value = _state.value.copy(user = u, plan = plan)
    }

    /** Traz o plano e as corridas, liga umas às outras e avança a semana quando ela acaba. */
    suspend fun load() {
        val u = userId() ?: return
        lock.withLock {
            if (_state.value.user != u) _state.value = State(user = u, plan = local(u))
            _state.value = _state.value.copy(loading = true, error = null)
            if (!dirty(u)) runCatching { client.api.coachPlan() }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                .getOrNull()?.takeIf { it.isSuccessful }?.let { store(u, it.body()?.data, false) }
            val stats = activities.stats("running")
            stats.onSuccess { acts ->
                if (userId() != u) return@withLock
                _state.value = _state.value.copy(acts = acts)
                _state.value.plan?.let { p -> CoachPlanner.sync(p, acts, LocalDate.now()).let { if (it != p) store(u, it, true) } }
            }
            _state.value = _state.value.copy(loading = false, error = stats.exceptionOrNull()?.message)
            push(u)
        }
    }

    private suspend fun push(u: String) {
        if (!dirty(u) || userId() != u) return
        val plan = local(u)
        val ok = runCatching { (if (plan == null) client.api.deleteCoachPlan() else client.api.saveCoachPlan(plan)).isSuccessful }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrDefault(false)
        if (ok) prefs.edit().putBoolean("dirty_$u", false).apply()
    }

    private suspend fun change(block: (CoachPlan?, List<StatActivity>) -> CoachPlan?) {
        val u = userId() ?: return
        lock.withLock {
            if (_state.value.user != u) _state.value = State(user = u, plan = local(u))
            store(u, block(_state.value.plan, _state.value.acts.orEmpty()), true)
            push(u)
        }
    }

    suspend fun create(goal: Goal, level: Int, days: List<Int>) = change { _, acts -> CoachPlanner.create(goal, level, days, acts, LocalDate.now()) }
    suspend fun setLevel(level: Int) = change { p, acts -> p?.let { CoachPlanner.setLevel(it, level, acts, LocalDate.now()) } }
    suspend fun ease() = change { p, _ -> p?.let { CoachPlanner.ease(it, LocalDate.now()) } }
    suspend fun remove() = change { _, _ -> null }

    /** Corrida salva: se era um treino guiado, marca como feito. Devolve o treino concluído. */
    suspend fun onRunSaved(run: RunState, effort: Int?, activityId: String?): CoachSession? {
        val g = guide.close(run)
        guide.clear()
        if (g != null && g.counts(run)) {
            change { p, _ -> p?.let { CoachPlanner.complete(it, g.session.id, run.distanceM.roundToInt(), g.hit(), effort, activityId) } }
            return g.session
        }
        return null
    }
}
