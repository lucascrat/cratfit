package com.fitcrat.app.monetization

import com.fitcrat.app.i18n.tr
import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.fitcrat.app.BuildConfig
import com.fitcrat.app.data.WalletDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Assinatura Premium pelo Google Play Billing. O preço (R$ 22,99/mês) vem do Play Console;
 * a compra só vale depois que o servidor confere o token no Google (e ele mesmo faz o acknowledge).
 */
class BillingManager(context: Context, private val verify: suspend (String) -> Result<WalletDto>) : PurchasesUpdatedListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    private val _product = MutableStateFlow<ProductDetails?>(null)
    val product: StateFlow<ProductDetails?> = _product.asStateFlow()

    /** Preço formatado pelo Google ("R$ 22,99"), ou null se a loja não respondeu. */
    private val _price = MutableStateFlow<String?>(null)
    val price: StateFlow<String?> = _price.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** Última mensagem para o usuário (sucesso ou erro). */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _available = MutableStateFlow(false)
    /** false quando a loja não está disponível (app fora do Play, produto não criado...). */
    val available: StateFlow<Boolean> = _available.asStateFlow()

    fun clearMessage() { _message.value = null }

    private suspend fun connect(): Boolean {
        if (client.isReady) return true
        return suspendCancellableCoroutine { cont ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                }
                override fun onBillingServiceDisconnected() {
                    if (cont.isActive) cont.resume(false)
                }
            })
        }
    }

    /** Conecta e busca o produto da assinatura. */
    suspend fun start() {
        if (!connect()) { _available.value = false; return }
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(BuildConfig.PREMIUM_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )).build()
        val result = client.queryProductDetails(params)
        val details = result.productDetailsList?.firstOrNull()
        _product.value = details
        _available.value = details != null
        _price.value = details?.subscriptionOfferDetails?.firstOrNull()
            ?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
        if (details == null) Log.w(TAG, "produto ${BuildConfig.PREMIUM_PRODUCT_ID} indisponível: ${result.billingResult.debugMessage}")
    }

    /** Assinaturas que o Google diz que esta conta tem: confere no servidor (renovações, reinstalação). */
    suspend fun syncOwned(): Int {
        if (!connect()) return 0
        val owned = client.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ).purchasesList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        owned.forEach { verify(it.purchaseToken) }
        return owned.size
    }

    fun restore() {
        scope.launch {
            _busy.value = true
            val n = syncOwned()
            _busy.value = false
            if (n == 0) _message.value = tr("Nenhuma assinatura encontrada nesta conta do Google.")
        }
    }

    fun launch(activity: Activity, accountHash: String) {
        val details = _product.value
        val offer = details?.subscriptionOfferDetails?.firstOrNull()
        if (details == null || offer == null) {
            _message.value = tr("A assinatura fica disponível quando o app estiver publicado na Play Store.")
            scope.launch { start() }
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(
                BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(details)
                    .setOfferToken(offer.offerToken)
                    .build()
            ))
            .setObfuscatedAccountId(accountHash)
            .build()
        val r = client.launchBillingFlow(activity, params)
        if (r.responseCode != BillingClient.BillingResponseCode.OK) _message.value = tr("Não foi possível abrir a compra ({0}).", r.responseCode)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach { handle(it) }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> restore()
            else -> _message.value = tr("A compra não foi concluída ({0}).", result.responseCode)
        }
    }

    private fun handle(p: Purchase) {
        when (p.purchaseState) {
            Purchase.PurchaseState.PENDING -> _message.value = tr("Pagamento pendente. O Premium é liberado assim que o Google confirmar.")
            Purchase.PurchaseState.PURCHASED -> scope.launch {
                _busy.value = true
                verify(p.purchaseToken)
                    .onSuccess { _message.value = if (it.premium) tr("Premium ativado! Aproveite sem anúncios.") else tr("Compra recebida, aguardando confirmação.") }
                    .onFailure { _message.value = it.message ?: tr("Não foi possível confirmar a assinatura.") }
                _busy.value = false
            }
            else -> Unit
        }
    }

    companion object { private const val TAG = "Billing" }
}
