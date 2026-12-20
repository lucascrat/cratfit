package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable

// Modelos da API de nutrição (api/src/routes/nutrition.js).

/** Alimento do banco (porção de referência = serving_desc; macros são POR PORÇÃO, não por 100 g). */
@Serializable
data class FoodDto(
    val id: String,
    val name: String,
    val category: String? = null,
    @Serializable(with = FlexDoubleSerializer::class) val serving_g: Double? = null,
    val serving_desc: String? = null,
    @Serializable(with = FlexDoubleSerializer::class) val calories: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val protein_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val carbs_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val fats_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val fiber_g: Double? = null,
    val source: String? = null,
)

@Serializable
data class MealItemDto(
    val id: String,
    val name: String? = null,
    @Serializable(with = FlexDoubleSerializer::class) val calories: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val protein_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val carbs_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val fats_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val fiber_g: Double? = null,
    val portion_desc: String? = null,
    val food_id: String? = null,
    val image_url: String? = null,
)

@Serializable
data class MealDto(
    val id: String,
    val name: String? = null,
    val date: String? = null,
    val meal_items: List<MealItemDto>? = null,
) {
    val items: List<MealItemDto> get() = meal_items.orEmpty()
}

/** GET /nutrition/meals/daily: a água vem ao lado de `data`, fora do envelope padrão. */
@Serializable
data class DailyMealsResponse(
    val data: List<MealDto> = emptyList(),
    val water: Int = 0,
)

/** Um dia do histórico (GET /nutrition/history). */
@Serializable
data class HistoryDayDto(
    val date: String,
    val calories_in: Int = 0,
    val exercise_kcal: Int = 0,
    val workouts: Int = 0,
)

@Serializable
data class GoalsDto(
    val daily_calories_target: Int? = null,
    @Serializable(with = FlexDoubleSerializer::class) val daily_protein_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val daily_carbs_g: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val daily_fats_g: Double? = null,
    val water_target_ml: Int? = null,
)

// ---- requisições (sem defaults nos obrigatórios; nulos são omitidos do JSON) ----

@Serializable
data class MealItemRequest(
    val name: String,
    val calories: Int,
    val protein: Double,
    val carbs: Double,
    val fats: Double,
    val portion: String? = null,
    val fiber: Double? = null,
    val food_id: String? = null,
    /** Link da foto do prato no R2 (análise por foto). */
    val image_url: String? = null,
)

@Serializable
data class LogMealRequest(val name: String, val items: List<MealItemRequest>, val date: String)

@Serializable
data class GoalsRequest(
    val daily_calories_target: Int,
    val daily_protein_g: Double,
    val daily_carbs_g: Double,
    val daily_fats_g: Double,
    val water_target_ml: Int,
)

@Serializable
data class WaterRequest(val amount_ml: Int, val date: String)

// ---- análise por IA (POST /nutrition/analyze/text e /analyze/image) ----

@Serializable
data class AnalyzeTextRequest(val description: String)

@Serializable
data class AnalyzeImageRequest(val imageBase64: String, val mimeType: String)

@Serializable
data class AnalysisItem(
    val name: String = tr("Alimento"),
    val portion: String = tr("1 porção"),
    val calories: Int = 0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fats: Double = 0.0,
    val fiber: Double = 0.0,
)

@Serializable
data class AnalysisDto(
    val items: List<AnalysisItem> = emptyList(),
    val analysis_comment: String? = null,
)
