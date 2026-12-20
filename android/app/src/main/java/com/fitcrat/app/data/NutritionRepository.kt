package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import java.io.IOException
import java.time.LocalDate

class NutritionRepository(private val client: ApiClient) {

    private suspend fun <T> api(block: suspend () -> retrofit2.Response<T>): Result<T> = try {
        val r = block()
        val body = r.body()
        if (r.isSuccessful && body != null) Result.success(body)
        else Result.failure(Exception(client.errorMessage(r)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão com o servidor.")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }

    // Datas SEMPRE no fuso do aparelho (o app web usava UTC e errava o dia depois das 21h no Brasil).
    private fun iso(d: LocalDate) = d.toString()

    suspend fun daily(date: LocalDate): Result<DailyMealsResponse> = api { client.api.dailyMeals(iso(date)) }

    suspend fun logMeal(mealName: String, items: List<MealItemRequest>, date: LocalDate): Result<Unit> =
        api { client.api.logMeal(LogMealRequest(mealName, items, iso(date))) }.map { }

    suspend fun deleteItem(id: String): Result<Unit> = api { client.api.deleteMealItem(id) }.map { }

    suspend fun history(start: LocalDate, end: LocalDate): Result<List<HistoryDayDto>> = api {
        val tz = java.time.ZoneId.systemDefault().rules.getOffset(java.time.Instant.now()).totalSeconds / 60
        client.api.nutritionHistory(iso(start), iso(end), tz)
    }.map { it.data.orEmpty() }

    /** Metas salvas, ou null se o usuário ainda não definiu. */
    suspend fun goals(): Result<GoalsDto?> = api { client.api.goals() }.map { it.data }

    suspend fun saveGoals(g: GoalsRequest): Result<GoalsDto?> = api { client.api.saveGoals(g) }.map { it.data }

    suspend fun saveWater(ml: Int, date: LocalDate): Result<Unit> =
        api { client.api.saveWater(WaterRequest(ml, iso(date))) }.map { }

    suspend fun search(q: String): Result<List<FoodDto>> = api { client.api.searchFoods(q) }.map { it.data.orEmpty() }

    suspend fun popular(): Result<List<FoodDto>> = api { client.api.popularFoods() }.map { it.data.orEmpty() }

    suspend fun analyzeText(description: String): Result<AnalysisDto> =
        api { client.api.analyzeText(AnalyzeTextRequest(description)) }.mapCatching { it.data ?: error(tr("Resposta vazia da IA")) }

    suspend fun analyzeImage(base64Jpeg: String): Result<AnalysisDto> =
        api { client.api.analyzeImage(AnalyzeImageRequest(base64Jpeg, "image/jpeg")) }.mapCatching { it.data ?: error(tr("Resposta vazia da IA")) }
}
