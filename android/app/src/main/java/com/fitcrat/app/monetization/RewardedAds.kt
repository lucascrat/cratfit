package com.fitcrat.app.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import com.fitcrat.app.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Vídeo premiado do AdMob: carrega um por vez, mostra e avisa se o usuário ganhou a recompensa. */
object RewardedAds {
    private const val TAG = "RewardedAds"
    private var initialized = false
    private var ad: RewardedAd? = null
    private var loading: CompletableDeferred<RewardedAd?>? = null

    sealed interface Shown {
        data object Earned : Shown
        data object NotEarned : Shown
        data class Error(val message: String) : Shown
    }

    /** Consentimento (UMP) e início do SDK. Chamado ao abrir o app. */
    fun init(activity: Activity) {
        if (!BuildConfig.ADS_ENABLED) return
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val startSdk = {
            if (!initialized) {
                initialized = true
                MobileAds.initialize(activity.applicationContext) {}
            }
        }
        info.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { startSdk() } },
            { err -> Log.w(TAG, "consentimento: ${err.message}"); startSdk() },
        )
        if (info.canRequestAds()) startSdk()
    }

    fun preload(context: Context) {
        if (!BuildConfig.ADS_ENABLED || ad != null || loading != null) return
        val done = CompletableDeferred<RewardedAd?>()
        loading = done
        RewardedAd.load(context.applicationContext, BuildConfig.ADMOB_REWARDED_ID, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(loaded: RewardedAd) { ad = loaded; loading = null; done.complete(loaded) }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.w(TAG, "falhou ao carregar: ${error.code} ${error.message}")
                    loading = null; done.complete(null)
                }
            })
    }

    private suspend fun obtain(context: Context): RewardedAd? {
        ad?.let { return it }
        preload(context)
        return withTimeoutOrNull(15_000) { loading?.await() } ?: ad
    }

    /** Na UE/Reino Unido o AdMob exige um jeito de rever o consentimento. */
    fun needsPrivacyOptions(context: Context): Boolean = BuildConfig.ADS_ENABLED &&
        UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
        com.google.android.ump.ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) = UserMessagingPlatform.showPrivacyOptionsForm(activity) { err ->
        if (err != null) Log.w(TAG, "privacidade: ${err.message}")
    }

    /** userId e nonce vão para a verificação do AdMob no servidor (user_id / custom_data). */
    suspend fun show(activity: Activity, userId: String, nonce: String): Shown {
        val current = obtain(activity) ?: return Shown.Error("Nenhum vídeo disponível agora. Tente de novo em instantes.")
        ad = null
        current.setServerSideVerificationOptions(
            ServerSideVerificationOptions.Builder().setUserId(userId).setCustomData(nonce).build()
        )
        return suspendCancellableCoroutine { cont ->
            var earned = false
            current.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    if (cont.isActive) cont.resume(if (earned) Shown.Earned else Shown.NotEarned)
                }
                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    if (cont.isActive) cont.resume(Shown.Error("Não foi possível mostrar o vídeo."))
                }
            }
            current.show(activity) { earned = true }
        }
    }
}
