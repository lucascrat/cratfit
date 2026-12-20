package com.fitcrat.app.monetization

import com.fitcrat.app.i18n.tr
import android.app.Activity
import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.fitcrat.app.BuildConfig
import com.fitcrat.app.data.ClaimResult
import com.fitcrat.app.data.WalletDto
import com.fitcrat.app.data.WalletRepository
import com.fitcrat.app.data.WalletSignals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.time.LocalDate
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

    /** Pausa com saldo baixo: aviso antes do vídeo curto que dá moedas (o usuário pode recusar). */
    private val _shortOffer = MutableStateFlow(false)
    val shortOffer: StateFlow<Boolean> = _shortOffer.asStateFlow()

    private val prefs = app.getSharedPreferences("ads", Context.MODE_PRIVATE)
    private val openedAt = System.currentTimeMillis()

    val billing = BillingManager(app) { token -> verifyPurchase(token) }

    val isPremium: Boolean get() = _wallet.value?.premium == true
    fun rewardAmount(kind: RewardKind): Int {
        val w = _wallet.value ?: WalletDto()
        return if (kind == RewardKind.Full) w.reward_amount_full else w.reward_amount
    }

    private var startedFor: String? = null

    /** Ao entrar no app logado: saldo, loja e anúncios pré-carregados. */
    fun start(forUser: String) {
        if (startedFor == forUser) return
        startedFor = forUser
        _wallet.value = null
        scope.launch {
            repo.wallet().onSuccess { _wallet.value = it }
            billing.start()
            billing.syncOwned()
        }
        scope.launch {
            Ads.ready.first { it }
            if (isPremium) return@launch
            Ads.preloadReward(app, RewardKind.Full)
            Ads.preloadInterstitial(app)
            if (lowOnCoins()) Ads.preloadReward(app, RewardKind.Short)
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

    private fun lowOnCoins() = _wallet.value?.let { !it.free_ai && !it.premium && it.coins < AdPacing.LOW_COINS } ?: false

    /**
     * Pausa natural (fechou uma atividade, salvou o treino): no plano grátis pode aparecer um anúncio de tela cheia.
     * Com poucas moedas, oferece o vídeo curto premiado no lugar. Respeita [AdPacing] e só com o app na frente.
     */
    fun naturalBreak(activity: Activity) {
        val w = _wallet.value ?: return
        if (!BuildConfig.ADS_ENABLED || w.premium || _prompt.value != null || _premiumOpen.value || _shortOffer.value) return
        if ((activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) != true) return
        val today = LocalDate.now().toString()
        val count = if (prefs.getString("day", null) == today) prefs.getInt("count", 0) else 0
        if (!AdPacing.canInterrupt(System.currentTimeMillis(), openedAt, prefs.getLong("last_at", 0L), count)) return
        val low = lowOnCoins()
        val shown = if (low && Ads.hasShortReward()) { _shortOffer.value = true; true } else Ads.showInterstitial(activity)
        if (low) Ads.preloadReward(app, RewardKind.Short)
        if (shown) prefs.edit().putString("day", today).putInt("count", count + 1).putLong("last_at", System.currentTimeMillis()).apply()
    }

    fun dismissShortOffer() { _shortOffer.value = false }

    /** Abre o convite para ganhar moedas mesmo tendo saldo (pelo chip de moedas). */
    fun openEarn() { _prompt.value = CoinPrompt(null, null, outOfCoins = (_wallet.value?.coins ?: 0) <= 0) }

    fun dismissPrompt() { _prompt.value = null }

    fun openPremium() { _premiumOpen.value = true }
    fun closePremium() { _premiumOpen.value = false }

    /** Mostra o vídeo premiado e credita as moedas no servidor, mesmo que a tela que pediu tenha sido recriada. */
    suspend fun watchRewarded(activity: Activity, kind: RewardKind): RewardOutcome = scope.async { watch(activity, kind) }.await()

    private suspend fun watch(activity: Activity, kind: RewardKind): RewardOutcome {
        val uid = userId() ?: return RewardOutcome.Failed(tr("Entre na sua conta."))
        val nonce = UUID.randomUUID().toString().replace("-", "")
        when (val shown = Ads.showReward(activity, kind, uid, nonce)) {
            Ads.Shown.NotEarned -> { Ads.preloadReward(app, kind); return RewardOutcome.NotWatched }
            is Ads.Shown.Error -> return RewardOutcome.Failed(shown.message)
            Ads.Shown.Earned -> Unit
        }
        prefs.edit().putLong("last_at", System.currentTimeMillis()).apply() // não emenda outro anúncio logo depois
        Ads.preloadReward(app, kind)
        // Com verificação do AdMob ligada, o crédito chega pelo servidor do Google: tenta por ~15 s.
        repeat(10) { attempt ->
            when (val r = repo.claim(nonce, kind.api)) {
                is ClaimResult.Done -> {
                    _wallet.value = r.wallet
                    return RewardOutcome.Earned(r.wallet.coins, r.wallet.earned ?: rewardAmount(kind))
                }
                is ClaimResult.Pending -> delay(if (attempt < 3) 1000L else 2000L)
                is ClaimResult.Failed -> return RewardOutcome.Failed(r.message)
            }
        }
        refresh()
        return RewardOutcome.Failed(tr("O vídeo ainda não foi confirmado. Suas moedas aparecem em instantes."))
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
