package com.fitcrat.app.data

import android.content.Context
import com.fitcrat.app.nutrition.FastingEntry
import com.fitcrat.app.nutrition.FastingMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class FastingState(
    val planId: String = FastingMath.DEFAULT_PLAN,
    val startedAt: Long? = null,
    val history: List<FastingEntry> = emptyList(),
) {
    val active get() = startedAt != null
}

/** O jejum fica só no aparelho (como no app web, que usava localStorage; a API não tem rota de jejum). */
class FastingStore(context: Context, private val json: Json) {
    private val prefs = context.getSharedPreferences("fasting", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<FastingState> = _state.asStateFlow()

    private fun read(): FastingState =
        prefs.getString("state", null)?.let { runCatching { json.decodeFromString(FastingState.serializer(), it) }.getOrNull() }
            ?: FastingState()

    private fun write(s: FastingState) {
        _state.value = s
        prefs.edit().putString("state", json.encodeToString(FastingState.serializer(), s)).apply()
    }

    @Synchronized
    fun start(now: Long = System.currentTimeMillis()) {
        if (_state.value.active) return
        write(_state.value.copy(startedAt = now))
    }

    /** Encerra e grava no histórico (máx. 100). Devolve a entrada criada. */
    @Synchronized
    fun end(now: Long = System.currentTimeMillis()): FastingEntry? {
        val s = _state.value
        val start = s.startedAt ?: return null
        val entry = FastingEntry(start, now, s.planId, FastingMath.isComplete(start, now, s.planId))
        write(s.copy(startedAt = null, history = (listOf(entry) + s.history).take(100)))
        return entry
    }

    @Synchronized
    fun setPlan(id: String) = write(_state.value.copy(planId = FastingMath.plan(id).id))

    @Synchronized
    fun deleteHistory(entry: FastingEntry) = write(_state.value.copy(history = _state.value.history - entry))
}
