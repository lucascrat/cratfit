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
    /** Quando a atividade foi feita (ISO-8601); pode ser enviada bem depois. */
    val performed_at: String? = null,
    /** UUID criado no aparelho: se o envio se repetir, o servidor devolve a mesma atividade. */
    val client_id: String? = null,
)

/** Uma conquista da atividade: posição (1 = recorde) do melhor esforço numa distância, até aquele dia. */
@Serializable
data class AchievementDto(val effort: String, val sec: Int, val rank: Int)

/** Parcial calculada no servidor (atividade de outra pessoa, que vem sem as pontas da rota). */
@Serializable
data class SplitDto(val m: Double, val sec: Int)

/** GET /activities/{id}/detail: tudo da página da atividade. */
@Serializable
data class ActivityDetailDto(
    val id: String,
    val user_id: String? = null,
    val user_name: String? = null,
    val user_avatar_url: String? = null,
    val title: String? = null,
    val type: String = "running",
    val distance_km: JsonPrimitive? = null,
    val duration_seconds: Int = 0,
    val pace: String? = null,
    val calories: Int? = null,
    val elevation_gain_m: JsonPrimitive? = null,
    val route_data: List<RoutePointDto>? = null,
    val map_image_url: String? = null,
    val video_url: String? = null,
    val photo_urls: List<String> = emptyList(),
    val is_public: Boolean = true,
    val description: String? = null,
    val effort_level: Int? = null,
    val notes: String? = null,
    val created_at: String? = null,
    val best_efforts: Map<String, Int>? = null,
    val ai_analysis: String? = null,
    val likes_count: Int = 0,
    val comments_count: Int = 0,
    val liked_by_me: Boolean = false,
    val is_mine: Boolean = false,
    val achievements: List<AchievementDto> = emptyList(),
    val splits: List<SplitDto>? = null,
) {
    val distanceM: Double get() = (distance_km?.content?.toDoubleOrNull() ?: 0.0) * 1000
    val elevationM: Double get() = elevation_gain_m?.content?.toDoubleOrNull() ?: 0.0
    val route: List<com.fitcrat.app.run.RoutePoint>
        get() = route_data.orEmpty().map { com.fitcrat.app.run.RoutePoint(it.lat, it.lng, it.timestamp, it.speed, it.altitude, elapsedMs = it.elapsedMs) }
}

@Serializable
data class ActivityAnalysisDto(val analysis: String)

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
