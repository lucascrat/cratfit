package com.fitcrat.app.monetization

import android.app.Activity
import android.content.Context
import com.fitcrat.app.data.ClaimResult
import com.fitcrat.app.data.WalletDto
import com.fitcrat.app.data.WalletRepository
import com.fitcrat.app.data.WalletSignals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.UUID

/** Pedido de moedas aberto na tela: [onReady] roda o recurso depois que o usuário ganhar moedas. */
data class CoinPrompt(val feature: String?, val onReady: (() -> Unit)?, val outOfCoins: Boolean = true)

/** Resultado de assistir um vídeo premiado. */
sealed interface RewardOutcome {
    data class Earned(val coins: Int, val amount: Int) : RewardOutcome
    data object NotWatched : RewardOutcome
    data class Failed(val message: String) : RewardOutcome
}

/**
 * Freemium: no plano grátis cada recurso de IA custa 1 moeda; vídeo premiado dá moedas;
 * o Premium (assinatura do Google Play) libera tudo e tira os anúncios.
 * O servidor é quem cobra e credita; aqui só acompanhamos o saldo e guiamos o usuário.
 */
class Monetization(context: Context, private val repo: WalletRepository, private val userId: () -> String?) : WalletSignals {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _wallet = MutableStateFlow<WalletDto?>(null)
    val wallet: StateFlow<WalletDto?> = _wallet.asStateFlow()

    private val _prompt = MutableStateFlow<CoinPrompt?>(null)
    val prompt: StateFlow<CoinPrompt?> = _prompt.asStateFlow()

    private val _premiumOpen = MutableStateFlow(false)
    val premiumOpen: StateFlow<Boolean> = _premiumOpen.asStateFlow()

    val billing = BillingManager(app) { token -> verifyPurchase(token) }

    val isPremium: Boolean get() = _wallet.value?.premium == true
    val rewardAmount: Int get() = _wallet.value?.reward_amount ?: 3

    private var startedFor: String? = null

    /** Ao entrar no app logado: saldo, loja e vídeo pré-carregado. */
    fun start(forUser: String) {
        if (startedFor == forUser) return
        startedFor = forUser
        _wallet.value = null
        scope.launch {
            repo.wallet().onSuccess { _wallet.value = it }
            billing.start()
            billing.syncOwned()
            if (!isPremium) RewardedAds.preload(app)
        }
    }

    fun refresh() { scope.launch { repo.wallet().onSuccess { _wallet.value = it } } }

    override fun onWalletHeaders(coins: Int, premium: Boolean) {
        _wallet.update { (it ?: WalletDto()).copy(coins = coins, premium = premium) }
    }

    override fun onNoCoins() {
        _wallet.update { it?.copy(coins = 0) }
        if (_prompt.value == null) _prompt.value = CoinPrompt(null, null)
    }

    override fun onAiFailed() = refresh()

    /**
     * Antes de um recurso de IA: Premium ou com moedas, segue direto (o servidor desconta);
     * sem moedas, abre o convite do vídeo premiado e roda [action] depois que ganhar.
     */
    fun requireCoin(feature: String, action: () -> Unit) {
        val w = _wallet.value
        if (w == null || w.premium || w.free_ai || w.coins > 0) action()
        else _prompt.value = CoinPrompt(feature, action)
    }

    /** Abre o convite para ganhar moedas mesmo tendo saldo (pelo chip de moedas). */
    fun openEarn() { _prompt.value = CoinPrompt(null, null, outOfCoins = (_wallet.value?.coins ?: 0) <= 0) }

    fun dismissPrompt() { _prompt.value = null }

    fun openPremium() { _premiumOpen.value = true }
    fun closePremium() { _premiumOpen.value = false }

    /** Mostra o vídeo premiado e credita as moedas no servidor. */
    suspend fun watchRewarded(activity: Activity): RewardOutcome {
        val uid = userId() ?: return RewardOutcome.Failed("Entre na sua conta.")
        val nonce = UUID.randomUUID().toString().replace("-", "")
        when (val shown = RewardedAds.show(activity, uid, nonce)) {
            RewardedAds.Shown.NotEarned -> return RewardOutcome.NotWatched
            is RewardedAds.Shown.Error -> return RewardOutcome.Failed(shown.message)
            RewardedAds.Shown.Earned -> Unit
        }
        RewardedAds.preload(app)
        // Com verificação do AdMob ligada, o crédito chega pelo servidor do Google: tenta por ~15 s.
        repeat(10) { attempt ->
            when (val r = repo.claim(nonce)) {
                is ClaimResult.Done -> {
                    _wallet.value = r.wallet
                    return RewardOutcome.Earned(r.wallet.coins, r.wallet.reward_amount)
                }
                is ClaimResult.Pending -> delay(if (attempt < 3) 1000L else 2000L)
                is ClaimResult.Failed -> return RewardOutcome.Failed(r.message)
            }
        }
        refresh()
        return RewardOutcome.Failed("O vídeo ainda não foi confirmado. Suas moedas aparecem em instantes.")
    }

    /** Roda o recurso que estava esperando moedas e fecha o convite. */
    fun completePrompt() {
        val action = _prompt.value?.onReady
        _prompt.value = null
        action?.invoke()
    }

    fun subscribe(activity: Activity) {
        val uid = userId() ?: return
        billing.launch(activity, accountHash(uid))
    }

    private suspend fun verifyPurchase(token: String): Result<WalletDto> =
        repo.verifySubscription(token).onSuccess { _wallet.value = it }

    companion object {
        /** Mesmo cálculo do servidor (obfuscatedAccountId): liga a compra a esta conta. */
        fun accountHash(userId: String): String =
            MessageDigest.getInstance("SHA-256").digest(userId.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
