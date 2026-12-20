package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable
import java.io.IOException

@Serializable
data class WalletDto(
    val coins: Int = 0,
    val premium: Boolean = false,
    val premium_until: String? = null,
    val reward_amount: Int = 3,
    val reward_amount_full: Int = 5,
    val product_id: String? = null,
    val require_ssv: Boolean = false,
    /** IA liberada sem moedas (fase antes de os anuncios estarem ativos). */
    val free_ai: Boolean = false,
    val granted: Boolean? = null,
    val pending: Boolean? = null,
    /** Moedas que este vídeo pagou. */
    val earned: Int? = null,
)

@Serializable
data class RewardClaimRequest(val nonce: String, val kind: String)

@Serializable
data class VerifySubscriptionRequest(val purchase_token: String)

/** Resposta de um pedido de moedas: creditou, ainda esperando o AdMob confirmar, ou erro. */
sealed interface ClaimResult {
    data class Done(val wallet: WalletDto) : ClaimResult
    data class Pending(val wallet: WalletDto) : ClaimResult
    data class Failed(val message: String) : ClaimResult
}

class WalletRepository(private val client: ApiClient) {

    suspend fun wallet(): Result<WalletDto> = call { client.api.wallet() }

    suspend fun claim(nonce: String, kind: String): ClaimResult = try {
        val r = client.api.claimReward(RewardClaimRequest(nonce, kind))
        val body = r.body()?.data
        when {
            r.code() == 202 && body != null -> ClaimResult.Pending(body)
            r.isSuccessful && body != null -> ClaimResult.Done(body)
            else -> ClaimResult.Failed(client.errorMessage(r))
        }
    } catch (_: IOException) {
        ClaimResult.Failed(tr("Sem conexão com o servidor."))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        ClaimResult.Failed(e.message ?: tr("Erro"))
    }

    suspend fun verifySubscription(token: String): Result<WalletDto> =
        call { client.api.verifySubscription(VerifySubscriptionRequest(token)) }

    private suspend fun call(block: suspend () -> retrofit2.Response<Envelope<WalletDto>>): Result<WalletDto> = try {
        val r = block()
        val body = r.body()?.data
        if (r.isSuccessful && body != null) Result.success(body) else Result.failure(Exception(client.errorMessage(r)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão com o servidor.")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
