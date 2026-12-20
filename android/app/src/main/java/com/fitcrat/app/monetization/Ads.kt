package com.fitcrat.app.monetization

import com.fitcrat.app.i18n.tr
import android.app.Activity
import android.content.Context
import android.util.Log
import com.fitcrat.app.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** Formatos que dão moedas. [api] é o nome que o servidor usa para saber quanto pagar. */
enum class RewardKind(val api: String) { Full("rewarded"), Short("rewarded_interstitial") }

/** AdMob: consentimento, carregamento antecipado e exibição de todos os formatos. Usar só na thread principal. */
object Ads {
    private const val TAG = "Ads"
    private const val MAX_AGE_MS = 55 * 60_000L // o AdMob descarta anúncios carregados há mais de 1 hora
    private const val RETRY_MS = 60_000L

    private val _ready = MutableStateFlow(false)
    /** SDK iniciado e consentimento resolvido: só então se pede anúncio. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()
    private var starting = false

    sealed interface Shown {
        data object Earned : Shown
        data object NotEarned : Shown
        data class Error(val message: String) : Shown
    }

    // ---------------------------------------------------------------- início e consentimento

    /** Consentimento (UMP) e início do SDK. Chamado ao abrir o app. */
    fun init(activity: Activity) {
        if (!BuildConfig.ADS_ENABLED) return
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { if (info.canRequestAds()) startSdk(activity) } },
            { err ->
                // Sem internet ou sem mensagem criada no AdMob: só segue sem consentimento onde ele não é exigido.
                Log.w(TAG, "consentimento: ${err.message}")
                if (info.canRequestAds() || !consentRegion()) startSdk(activity)
            },
        )
        if (info.canRequestAds()) startSdk(activity)
    }

    private fun startSdk(context: Context) {
        if (starting) return
        starting = true
        MobileAds.initialize(context.applicationContext) { _ready.value = true }
    }

    /** Espaço Econômico Europeu, Reino Unido e Suíça. */
    private fun consentRegion(): Boolean = android.content.res.Resources.getSystem().configuration.locales[0].country.uppercase(Locale.ROOT) in setOf(
        "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IS", "IE", "IT", "LV", "LI", "LT",
        "LU", "MT", "NL", "NO", "PL", "PT", "RO", "SK", "SI", "ES", "SE", "GB", "CH",
    )

    /** Na UE/Reino Unido o AdMob exige um jeito de rever o consentimento. */
    fun needsPrivacyOptions(context: Context): Boolean = BuildConfig.ADS_ENABLED &&
        UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) = UserMessagingPlatform.showPrivacyOptionsForm(activity) { err ->
        if (err != null) Log.w(TAG, "privacidade: ${err.message}")
    }

    // ---------------------------------------------------------------- tela cheia

    /** Guarda um anúncio carregado por formato; descarta o vencido e junta pedidos simultâneos. */
    private class Slot<T : Any>(private val load: (Context, (T?) -> Unit) -> Unit) {
        private var ad: T? = null
        private var loadedAt = 0L
        private var loading: CompletableDeferred<T?>? = null

        fun peek(): T? = ad?.takeIf { System.currentTimeMillis() - loadedAt < MAX_AGE_MS }
        fun take(): T? = peek().also { ad = null }

        fun preload(context: Context): CompletableDeferred<T?>? {
            if (!BuildConfig.ADS_ENABLED || !ready.value || peek() != null) return null
            loading?.let { return it }
            val done = CompletableDeferred<T?>()
            loading = done
            load(context.applicationContext) { loaded ->
                if (loaded != null) { ad = loaded; loadedAt = System.currentTimeMillis() }
                loading = null
                done.complete(loaded)
            }
            return done
        }

        suspend fun obtain(context: Context): T? {
            take()?.let { return it }
            withTimeoutOrNull(15_000) { ready.first { it }; preload(context)?.await() }
            return take()
        }
    }

    private fun request() = AdRequest.Builder().build()
    private fun logFail(what: String, e: LoadAdError) { Log.w(TAG, "$what não carregou: ${e.code} ${e.message}") }

    private val full = Slot<RewardedAd> { ctx, done ->
        RewardedAd.load(ctx, BuildConfig.ADMOB_REWARDED_ID, request(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) = done(ad)
            override fun onAdFailedToLoad(e: LoadAdError) { logFail("premiado", e); done(null) }
        })
    }

    private val short = Slot<RewardedInterstitialAd> { ctx, done ->
        RewardedInterstitialAd.load(ctx, BuildConfig.ADMOB_REWARDED_INTERSTITIAL_ID, request(), object : RewardedInterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedInterstitialAd) = done(ad)
            override fun onAdFailedToLoad(e: LoadAdError) { logFail("intersticial premiado", e); done(null) }
        })
    }

    private val interstitial = Slot<InterstitialAd> { ctx, done ->
        InterstitialAd.load(ctx, BuildConfig.ADMOB_INTERSTITIAL_ID, request(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) = done(ad)
            override fun onAdFailedToLoad(e: LoadAdError) { logFail("intersticial", e); done(null) }
        })
    }

    fun preloadReward(context: Context, kind: RewardKind) {
        if (kind == RewardKind.Full) full.preload(context) else short.preload(context)
    }

    fun preloadInterstitial(context: Context) { interstitial.preload(context) }

    fun hasShortReward(): Boolean = short.peek() != null

    /** Mostra o intersticial se já estiver carregado (nunca faz o usuário esperar por ele). */
    fun showInterstitial(activity: Activity): Boolean {
        val ad = interstitial.take() ?: run { interstitial.preload(activity); return false }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = preloadInterstitial(activity.applicationContext)
            override fun onAdFailedToShowFullScreenContent(e: AdError) {
                Log.w(TAG, "intersticial: ${e.message}")
                preloadInterstitial(activity.applicationContext)
            }
        }
        ad.show(activity)
        return true
    }

    /** userId e nonce vão para a verificação do AdMob no servidor (user_id / custom_data). */
    suspend fun showReward(activity: Activity, kind: RewardKind, userId: String, nonce: String): Shown {
        val ssv = ServerSideVerificationOptions.Builder().setUserId(userId).setCustomData(nonce).build()
        if (!ready.value) init(activity) // app aberto sem internet: tenta de novo agora
        val none = Shown.Error(tr("Nenhum vídeo disponível agora. Tente de novo em instantes."))
        return when (kind) {
            RewardKind.Full -> {
                val ad = full.obtain(activity) ?: return none
                ad.setServerSideVerificationOptions(ssv)
                present { cb, earned -> ad.fullScreenContentCallback = cb; ad.show(activity) { earned() } }
            }
            RewardKind.Short -> {
                val ad = short.obtain(activity) ?: return none
                ad.setServerSideVerificationOptions(ssv)
                present { cb, earned -> ad.fullScreenContentCallback = cb; ad.show(activity) { earned() } }
            }
        }
    }

    private suspend fun present(show: (FullScreenContentCallback, () -> Unit) -> Unit): Shown = suspendCancellableCoroutine { cont ->
        var earned = false
        show(object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (cont.isActive) cont.resume(if (earned) Shown.Earned else Shown.NotEarned)
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                Log.w(TAG, "premiado: ${error.message}")
                if (cont.isActive) cont.resume(Shown.Error(tr("Não foi possível mostrar o vídeo.")))
            }
        }) { earned = true }
    }

    // ---------------------------------------------------------------- nativo

    private class NativeEntry(val ad: NativeAd, val at: Long)
    private val natives = HashMap<String, NativeEntry>()
    private val nativeLoading = HashMap<String, CompletableDeferred<NativeAd?>>()
    private val nativeFailedAt = HashMap<String, Long>()

    /** Anúncio já carregado para esta posição (rolar a lista não pede outro). */
    fun cachedNative(slot: String): NativeAd? = natives[slot]?.takeIf { System.currentTimeMillis() - it.at < MAX_AGE_MS }?.ad

    suspend fun native(context: Context, slot: String): NativeAd? {
        cachedNative(slot)?.let { return it }
        if (!BuildConfig.ADS_ENABLED || !ready.value) return null
        nativeLoading[slot]?.let { return it.await() }
        if (System.currentTimeMillis() - (nativeFailedAt[slot] ?: 0L) < RETRY_MS) return null
        val done = CompletableDeferred<NativeAd?>()
        nativeLoading[slot] = done
        AdLoader.Builder(context.applicationContext, BuildConfig.ADMOB_NATIVE_ID)
            .forNativeAd { ad ->
                natives.remove(slot)?.ad?.destroy()
                natives[slot] = NativeEntry(ad, System.currentTimeMillis())
                nativeLoading.remove(slot)
                done.complete(ad)
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(e: LoadAdError) {
                    logFail("nativo", e)
                    nativeFailedAt[slot] = System.currentTimeMillis()
                    nativeLoading.remove(slot)
                    done.complete(null)
                }
            })
            .withNativeAdOptions(NativeAdOptions.Builder().setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT).build())
            .build()
            .loadAd(request())
        return done.await()
    }
}
