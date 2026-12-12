package com.fitcrat.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class RoutePointDto(
    val lat: Double,
    val lng: Double,
    val timestamp: Long,
    val speed: Double? = null,
    val altitude: Double? = null,
    /** Tempo em movimento (ms) no ponto: a API usa para calcular melhores esforços sem contar pausas. */
    val elapsedMs: Long? = null,
)

/** Corpo de POST /activities (api/src/routes/activities.js). Sem defaults: todos os campos sempre vão no JSON. */
@Serializable
data class CreateActivityRequest(
    val title: String,
    val type: String, // running | walking | cycling | gym (CHECK do banco)
    val distance_km: Double,
    val duration_seconds: Int,
    val pace: String,
    val calories: Int,
    val elevation_gain_m: Double,
    val route_data: List<RoutePointDto>,
    val is_public: Boolean,
    val effort_level: Int? = null,
    val notes: String? = null,
    /** Melhores esforços desta atividade: Effort.name -> segundos. */
    val best_efforts: Map<String, Int>? = null,
)

/** Atividade resumida de GET /activities/stats (sem a rota), para a tela de Progresso. */
@Serializable
data class StatsActivityDto(
    val id: String,
    val title: String? = null,
    val type: String = "running",
    val distance_km: JsonPrimitive? = null,
    val duration_seconds: Int = 0,
    val elevation_gain_m: JsonPrimitive? = null,
    val created_at: String? = null,
    val best_efforts: Map<String, Int>? = null,
) {
    /** Converte para o modelo de cálculo, no fuso do aparelho. Null se a data vier inválida. */
    fun toStat(zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): com.fitcrat.app.run.StatActivity? {
        val date = runCatching { java.time.OffsetDateTime.parse(created_at).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
            ?: runCatching { java.time.Instant.parse(created_at).atZone(zone).toLocalDate() }.getOrNull()
            ?: return null
        return com.fitcrat.app.run.StatActivity(
            id = id,
            title = title,
            date = date,
            distanceM = (distance_km?.content?.toDoubleOrNull() ?: 0.0) * 1000,
            durationSec = duration_seconds.toLong(),
            elevationM = elevation_gain_m?.content?.toDoubleOrNull() ?: 0.0,
            efforts = best_efforts.orEmpty().mapNotNull { (k, v) -> com.fitcrat.app.run.Effort.byKey(k)?.let { it to v } }.toMap(),
        )
    }
}

/** Atividade vinda da API. NUMERIC do Postgres chega como string, por isso JsonPrimitive. */
@Serializable
data class ActivityDto(
    val id: String,
    val title: String? = null,
    val type: String = "running",
    val distance_km: JsonPrimitive? = null,
    val duration_seconds: Int = 0,
    val pace: String? = null,
    val calories: Int = 0,
    val created_at: String? = null,
) {
    val distanceKm: Double get() = distance_km?.content?.toDoubleOrNull() ?: 0.0
}
