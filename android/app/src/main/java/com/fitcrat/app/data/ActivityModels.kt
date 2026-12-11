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
)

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
