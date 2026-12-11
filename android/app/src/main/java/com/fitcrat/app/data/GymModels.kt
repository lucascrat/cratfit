package com.fitcrat.app.data

import kotlinx.serialization.Serializable

@Serializable
data class MuscleGroupDto(
    val id: String,
    val name: String,
)

/** Exercício da biblioteca (GET /exercises). media_url é um GIF no R2. */
@Serializable
data class ExerciseDto(
    val id: String,
    val name: String,
    val muscle_group_id: String? = null,
    val equipment: String? = null,
    val difficulty: String? = null,
    val primary_muscle: String? = null,
    val secondary_muscles: List<String>? = null,
    val description: String? = null,
    val tips: String? = null,
    val media_url: String? = null,
)
