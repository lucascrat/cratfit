package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import java.io.IOException

/** Biblioteca de exercícios (API). O treino em si é salvo como atividade tipo "gym" via [ActivityRepository]. */
class GymRepository(private val client: ApiClient) {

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

    suspend fun muscleGroups(): Result<List<MuscleGroupDto>> = api { client.api.muscleGroups() }.map { it.data.orEmpty() }

    suspend fun exercises(group: String?, search: String?): Result<List<ExerciseDto>> =
        api { client.api.exercises(group, search?.trim()?.takeIf { it.isNotEmpty() }) }.map { it.data.orEmpty() }
}
