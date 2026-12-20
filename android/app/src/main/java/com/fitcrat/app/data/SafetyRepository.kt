package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable
import java.io.IOException

@Serializable
data class ReportRequest(val target_type: String, val target_id: String, val reason: String, val details: String? = null)

@Serializable
data class BlockResult(val blocked: Boolean = false)

@Serializable
data class DeleteAccountRequest(val confirm: String)

/** Denúncia, bloqueio e exclusão de conta (exigências da Play Store). */
class SafetyRepository(private val client: ApiClient) {
    suspend fun report(type: String, id: String, reason: String, details: String? = null): Result<Unit> =
        call { client.api.report(ReportRequest(type, id, reason, details?.take(2000))) }.map { }

    suspend fun toggleBlock(userId: String): Result<Boolean> =
        call { client.api.block(userId) }.map { it?.blocked == true }

    suspend fun deleteAccount(): Result<Unit> =
        call { client.api.deleteAccount(DeleteAccountRequest("EXCLUIR")) }.map { }

    private suspend fun <T> call(block: suspend () -> retrofit2.Response<Envelope<T>>): Result<T?> = try {
        val r = block()
        if (r.isSuccessful) Result.success(r.body()?.data) else Result.failure(Exception(client.errorMessage(r)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão com o servidor.")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
