package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.io.IOException

/** GET/PUT /training/profile. Valores: gender male|female; goal weight_loss|maintenance|muscle_gain; level beginner|intermediate|advanced. */
@Serializable
data class ProfileDto(
    val fitness_level: String? = null,
    val primary_goal: String? = null,
    @Serializable(with = FlexDoubleSerializer::class) val weight_kg: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val height_cm: Double? = null,
    val birth_date: String? = null,
    val gender: String? = null,
    val weekly_training_days: Int? = null,
)

@Serializable
data class ProfileRequest(
    val fitness_level: String,
    val primary_goal: String,
    val weight_kg: Double,
    val height_cm: Double,
    val birth_date: String,
    val gender: String,
    val weekly_training_days: Int,
)

class ProfileRepository(private val client: ApiClient) {
    private val _profile = MutableStateFlow<ProfileDto?>(null)
    /** Último perfil conhecido (usado, por exemplo, no peso para calorias do treino). */
    val profile: StateFlow<ProfileDto?> = _profile.asStateFlow()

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

    suspend fun load(): Result<ProfileDto?> =
        api { client.api.profile() }.map { it.data }.onSuccess { _profile.value = it }

    suspend fun save(req: ProfileRequest): Result<ProfileDto?> =
        api { client.api.saveProfile(req) }.map { it.data }.onSuccess { _profile.value = it ?: _profile.value }
}
