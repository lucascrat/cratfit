package com.fitcrat.app.data

import android.content.Context
import com.fitcrat.app.run.ActivitySummary
import com.fitcrat.app.run.NewRecord
import com.fitcrat.app.run.RecordsMath
import com.fitcrat.app.run.TypeRecords
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Recordes pessoais guardados no aparelho (a API ainda não tem tabela para isso).
 * Também guarda a preferência de pausa automática e de avisos por voz.
 */
class RecordsStore(context: Context, private val json: Json) {
    private val prefs = context.getSharedPreferences("run_records", Context.MODE_PRIVATE)
    private val serializer = MapSerializer(String.serializer(), TypeRecords.serializer())

    private val _records = MutableStateFlow(load())
    val records: StateFlow<Map<String, TypeRecords>> = _records.asStateFlow()

    var autoPause: Boolean
        get() = prefs.getBoolean("auto_pause", true)
        set(v) = prefs.edit().putBoolean("auto_pause", v).apply()

    var voiceCues: Boolean
        get() = prefs.getBoolean("voice_cues", true)
        set(v) = prefs.edit().putBoolean("voice_cues", v).apply()

    /** Meta semanal: quantas atividades por semana (1 a 7), por tipo. */
    fun weeklyGoal(type: String): Int = prefs.getInt("weekly_goal_$type", 3).coerceIn(1, 7)
    fun setWeeklyGoal(type: String, v: Int) = prefs.edit().putInt("weekly_goal_$type", v.coerceIn(1, 7)).apply()

    /** Distância das parciais escolhida pelo usuário (50 m a 1 km). */
    var splitDistanceM: Int
        get() = com.fitcrat.app.run.RunMath.clampSplit(prefs.getInt("split_m", 1000))
        set(v) = prefs.edit().putInt("split_m", com.fitcrat.app.run.RunMath.clampSplit(v)).apply()

    private fun load(): Map<String, TypeRecords> = runCatching {
        prefs.getString("records", null)?.let { json.decodeFromString(serializer, it) }
    }.getOrNull() ?: emptyMap()

    /** Registra uma atividade salva e devolve os recordes quebrados. */
    fun register(a: ActivitySummary): List<NewRecord> {
        val current = _records.value
        val (updated, broken) = RecordsMath.merge(current[a.type] ?: TypeRecords(), a)
        val all = current + (a.type to updated)
        prefs.edit().putString("records", json.encodeToString(serializer, all)).apply()
        _records.value = all
        return broken
    }

    /** Preenche distância/duração mais longas com o histórico do servidor (sem comemorar). */
    fun seed(history: List<ActivitySummary>) {
        var all = _records.value
        for (a in history) {
            val old = all[a.type] ?: TypeRecords()
            val merged = RecordsMath.merge(old, a).first
            all = all + (a.type to merged)
        }
        if (all != _records.value) {
            prefs.edit().putString("records", json.encodeToString(serializer, all)).apply()
            _records.value = all
        }
    }
}
