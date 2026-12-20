package com.fitcrat.app.ui.monetization

import com.fitcrat.app.i18n.tr
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitcrat.app.BuildConfig
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.R
import com.fitcrat.app.monetization.Ads
import com.fitcrat.app.monetization.Monetization
import com.fitcrat.app.monetization.RewardKind
import com.fitcrat.app.monetization.RewardOutcome
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

private val Gold = Color(0xFFF5B301)
private val GoldDark = Color(0xFFB7791F)
private const val FALLBACK_PRICE = "R$ 22,99"

/** Preço da loja na moeda da pessoa. Sem resposta da loja, o preço do Brasil só aparece em português; nos outros idiomas, null. */
@Composable
private fun premiumPrice(mon: Monetization): String? =
    mon.billing.price.collectAsStateWithLifecycle().value ?: FALLBACK_PRICE.takeIf { com.fitcrat.app.i18n.I18n.locale.language == "pt" }

@Composable
fun rememberMonetization(): Monetization {
    val app = LocalContext.current.applicationContext as FitCratApp
    return app.container.monetization
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/** Saldo de moedas (ou selo Premium). Toque: ganhar moedas / ver o plano. */
@Composable
fun CoinChip(modifier: Modifier = Modifier, dark: Boolean = false) {
    val mon = rememberMonetization()
    val wallet by mon.wallet.collectAsStateWithLifecycle()
    val w = wallet ?: return
    if (w.free_ai && !w.premium) return
    Surface(
        onClick = { if (w.premium) mon.openPremium() else mon.openEarn() },
        shape = RoundedCornerShape(50),
        color = if (dark) Color.Black.copy(alpha = 0.35f) else Gold.copy(alpha = 0.16f),
        contentColor = if (dark) Color.White else GoldDark,
        modifier = modifier,
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (w.premium) {
                Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(16.dp), tint = Gold)
                Spacer(Modifier.width(4.dp))
                Text(tr("Premium"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            } else {
                CoinDot(16)
                Spacer(Modifier.width(5.dp))
                Text("${w.coins}", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CoinDot(sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).background(Brush.radialGradient(listOf(Color(0xFFFFE27A), Gold, GoldDark)), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text("$", color = Color(0xFF7A4B00), fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelSmall) }
}

/** Cartão do plano no Perfil. */
@Composable
fun PlanCard() {
    val mon = rememberMonetization()
    val wallet by mon.wallet.collectAsStateWithLifecycle()
    val w = wallet
    Card(
        onClick = mon::openPremium,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1A10), contentColor = Color.White),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(36.dp), tint = Gold)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (w?.premium == true) {
                    Text(tr("FitCrat Premium ativo"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(tr("IA ilimitada e sem anúncios") + (formatDate(w.premium_until)?.let { tr(" • renova em {0}", it) } ?: ""), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                } else {
                    Text(tr("Plano grátis • {0} moedas", w?.coins ?: "–"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(premiumPrice(mon)?.let { tr("Seja Premium: IA ilimitada e sem anúncios por {0}/mês", it) } ?: tr("IA ilimitada e sem anúncios"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = Gold)
        }
    }
}

/** Política de privacidade (exigida pela Play Store e pelo AdMob) e consentimento de anúncios. */
@Composable
fun PrivacyLinks() {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = {
            val url = BuildConfig.API_BASE_URL.substringBefore("/api/") + "/privacidade"
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }) { Text(tr("Política de privacidade")) }
        TextButton(onClick = {
            val url = BuildConfig.API_BASE_URL.substringBefore("/api/") + "/termos"
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }) { Text(tr("Termos de uso")) }
        if (Ads.needsPrivacyOptions(context)) {
            TextButton(onClick = { context.findActivity()?.let(Ads::showPrivacyOptions) }) {
                Text(tr("Opções de privacidade dos anúncios"))
            }
        }
    }
}

/** Diálogos do freemium (convite do vídeo e tela do Premium). Fica uma vez no MainShell. */
@Composable
fun MonetizationHost() {
    val mon = rememberMonetization()
    val prompt by mon.prompt.collectAsStateWithLifecycle()
    val premiumOpen by mon.premiumOpen.collectAsStateWithLifecycle()
    val billingMsg by mon.billing.message.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(billingMsg) {
        billingMsg?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); mon.billing.clearMessage() }
    }
    val shortOffer by mon.shortOffer.collectAsStateWithLifecycle()
    prompt?.let { CoinPromptDialog(mon, it.feature, it.outOfCoins) }
    if (shortOffer) ShortOfferDialog(mon)
    if (premiumOpen) PremiumDialog(mon)
}

@Composable
private fun CoinPromptDialog(mon: Monetization, feature: String?, outOfCoins: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wallet by mon.wallet.collectAsStateWithLifecycle()
    var watching by remember { mutableStateOf<RewardKind?>(null) }
    val loading = watching != null
    var error by remember { mutableStateOf<String?>(null) }
    val full = mon.rewardAmount(RewardKind.Full)
    val short = mon.rewardAmount(RewardKind.Short)
    LaunchedEffect(Unit) { RewardKind.entries.forEach { Ads.preloadReward(context, it) } }
    val watch: (RewardKind) -> Unit = { kind ->
        context.findActivity()?.let { activity ->
            watching = kind; error = null
            scope.launch {
                when (val r = mon.watchRewarded(activity, kind)) {
                    is RewardOutcome.Earned -> { toastEarned(context, r); mon.completePrompt() }
                    RewardOutcome.NotWatched -> error = tr("Assista o vídeo até o fim para ganhar as moedas.")
                    is RewardOutcome.Failed -> error = r.message
                }
                watching = null
            }
        }
    }

    Dialog(onDismissRequest = { if (!loading) mon.dismissPrompt() }) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CoinDot(64)
                Spacer(Modifier.height(14.dp))
                Text(
                    if (outOfCoins) tr("Suas moedas acabaram") else tr("Ganhe moedas grátis"),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    buildString {
                        if (!BuildConfig.ADS_ENABLED) {
                            append(tr("Cada uso da IA custa 1 moeda. Os vídeos que dão moedas chegam em breve."))
                            return@buildString
                        }
                        if (feature != null) append(tr("Para usar {0}, ", feature))
                        append(if (feature != null) tr("assista") else tr("Assista"))
                        append(tr(" um vídeo e ganhe até {0} moedas. Cada uso da IA custa 1 moeda.", full))
                    },
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                wallet?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(tr("Saldo: {0} moeda{1}", it.coins, if (it.coins == 1) "" else "s"), fontWeight = FontWeight.Bold, color = GoldDark)
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(18.dp))
                if (BuildConfig.ADS_ENABLED) {
                    Button(
                        onClick = { watch(RewardKind.Full) },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF3D2A00)),
                    ) {
                        if (watching == RewardKind.Full) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color(0xFF3D2A00))
                        else {
                            Icon(Icons.Filled.PlayCircle, null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Assistir vídeo: +{0} moedas", full), fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { watch(RewardKind.Short) },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (watching == RewardKind.Short) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = GoldDark)
                        else {
                            CoinDot(18)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Anúncio curto: +{0} moedas", short))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { mon.dismissPrompt(); mon.openPremium() },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.WorkspacePremium, null, tint = GoldDark)
                    Spacer(Modifier.width(8.dp))
                    Text(premiumPrice(mon)?.let { tr("Premium sem anúncios • {0}/mês", it) } ?: tr("FitCrat Premium"))
                }
                TextButton(onClick = mon::dismissPrompt, enabled = !loading) { Text(tr("Agora não")) }
            }
        }
    }
}

private fun toastEarned(context: Context, r: RewardOutcome.Earned) =
    Toast.makeText(context, tr("+{0} moedas! Saldo: {1}", r.amount, r.coins), Toast.LENGTH_SHORT).show()

/** Aviso exigido pelo AdMob antes do intersticial premiado: diz o prêmio, conta 5 s e deixa recusar. */
@Composable
private fun ShortOfferDialog(mon: Monetization) {
    val context = LocalContext.current
    val amount = mon.rewardAmount(RewardKind.Short)
    var left by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        while (left > 0) { delay(1000); left-- }
        val activity = context.findActivity()
        if (activity != null) when (val r = mon.watchRewarded(activity, RewardKind.Short)) {
            is RewardOutcome.Earned -> toastEarned(context, r)
            is RewardOutcome.Failed -> Toast.makeText(context, r.message, Toast.LENGTH_SHORT).show()
            RewardOutcome.NotWatched -> Unit
        }
        mon.dismissShortOffer()
    }
    Dialog(onDismissRequest = { if (left > 0) mon.dismissShortOffer() }) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CoinDot(56)
                Spacer(Modifier.height(12.dp))
                Text(tr("Ganhe +{0} moedas", amount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(6.dp))
                Text(tr("Assista um anúncio curto até o fim e use as moedas na IA."), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                if (left > 0) {
                    Text(tr("O anúncio começa em {0}s", left), fontWeight = FontWeight.Bold, color = GoldDark)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = mon::dismissShortOffer, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(tr("Não, obrigado")) }
                } else CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp, color = Gold)
            }
        }
    }
}

@Composable
private fun PremiumDialog(mon: Monetization) {
    val context = LocalContext.current
    val wallet by mon.wallet.collectAsStateWithLifecycle()
    val busy by mon.billing.busy.collectAsStateWithLifecycle()
    val price = premiumPrice(mon)
    val premium = wallet?.premium == true

    Dialog(onDismissRequest = mon::closePremium, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2B210B), Color(0xFF0E0E10), Color(0xFF0E0E10))))) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(40.dp))
                Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(84.dp), tint = Gold)
                Spacer(Modifier.height(10.dp))
                Text(tr("FitCrat Premium"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color.White)
                Text(
                    if (premium) tr("Você é Premium. Obrigado por apoiar o FitCrat!") else tr("Treine sem limites e sem interrupções"),
                    color = Color.White.copy(alpha = 0.75f), textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                Benefit(Icons.Filled.RestaurantMenu, tr("Foto do prato ilimitada"), tr("Calorias e macros de todas as refeições, sem moedas"))
                Benefit(Icons.Filled.Psychology, tr("Personal IA e análises do Crati"), tr("Converse e analise treinos à vontade"))
                Benefit(Icons.Filled.Block, tr("Zero anúncios"), tr("Sem vídeos premiados e sem banners"))
                Spacer(Modifier.height(28.dp))

                if (premium) {
                    formatDate(wallet?.premium_until)?.let {
                        Text(tr("Assinatura válida até {0}", it), color = Gold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                    }
                    OutlinedButton(
                        onClick = {
                            val url = "https://play.google.com/store/account/subscriptions?sku=${BuildConfig.PREMIUM_PRODUCT_ID}&package=${context.packageName}"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) { Text(tr("Gerenciar assinatura no Google Play"), color = Color.White) }
                } else {
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.06f), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Plano mensal"), color = Color.White.copy(alpha = 0.7f))
                            if (price != null) Row(verticalAlignment = Alignment.Bottom) {
                                Text(price, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Color.White)
                                Text(tr("/mês"), color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { context.findActivity()?.let(mon::subscribe) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF3D2A00)),
                    ) {
                        if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color(0xFF3D2A00))
                        else Text(price?.let { tr("Assinar por {0}/mês", it) } ?: tr("Assinar"), fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(onClick = mon.billing::restore, enabled = !busy) { Text(tr("Já assinei: restaurar compra"), color = Color.White.copy(alpha = 0.8f)) }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("Cobrança mensal pelo Google Play. Renova automaticamente; cancele quando quiser em Google Play › Assinaturas."),
                        style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.55f), textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("No plano grátis: cada uso da IA custa 1 moeda; vídeo premiado dá até {0} moedas.", mon.rewardAmount(RewardKind.Full)),
                        style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.55f), textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(80.dp))
            }
            IconButton(onClick = mon::closePremium, modifier = Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 8.dp)) {
                Icon(Icons.Filled.Close, tr("Fechar"), tint = Color.White)
            }
        }
    }
}

@Composable
private fun Benefit(icon: ImageVector, title: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).background(Gold.copy(alpha = 0.15f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Gold)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            Text(text, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Banner adaptativo do AdMob; não aparece para Premium. */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    val mon = rememberMonetization()
    val wallet by mon.wallet.collectAsStateWithLifecycle()
    val ready by Ads.ready.collectAsStateWithLifecycle()
    if (!BuildConfig.ADS_ENABLED || !ready || wallet == null || wallet?.premium == true) return
    // respiro embaixo: o banner não pode ficar colado nos botões das abas
    BoxWithConstraints(modifier.fillMaxWidth().background(Color.White).padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
        val widthDp = maxWidth.value.toInt()
        AndroidView(
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, widthDp))
                    adUnitId = BuildConfig.ADMOB_BANNER_ID
                    loadAd(AdRequest.Builder().build())
                }
            },
            onRelease = { it.destroy() },
        )
    }
}

/** Anúncio nativo no meio de uma lista. [slot] identifica a posição; sem anúncio disponível, não ocupa espaço. */
@Composable
fun NativeAdCard(slot: String, modifier: Modifier = Modifier) {
    val mon = rememberMonetization()
    val wallet by mon.wallet.collectAsStateWithLifecycle()
    val ready by Ads.ready.collectAsStateWithLifecycle()
    if (!BuildConfig.ADS_ENABLED || wallet == null || wallet?.premium == true) return
    val context = LocalContext.current
    var ad by remember(slot) { mutableStateOf(Ads.cachedNative(slot)) }
    LaunchedEffect(slot, ready) { if (ready && ad == null) ad = Ads.native(context, slot) }
    val current = ad ?: return
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { LayoutInflater.from(it).inflate(R.layout.ad_native, null) as NativeAdView },
        update = { if (it.tag !== current) { it.tag = current; bindNative(it, current) } },
        onRelease = { it.destroy() },
    )
}

private fun bindNative(view: NativeAdView, ad: NativeAd) {
    fun text(id: Int, value: String?): TextView = view.findViewById<TextView>(id).apply {
        text = value.orEmpty()
        visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
    }
    view.headlineView = text(R.id.ad_headline, ad.headline)
    view.advertiserView = text(R.id.ad_advertiser, ad.advertiser ?: ad.store)
    view.bodyView = text(R.id.ad_body, ad.body)
    view.callToActionView = text(R.id.ad_cta, ad.callToAction)
    view.iconView = view.findViewById<ImageView>(R.id.ad_icon).apply {
        setImageDrawable(ad.icon?.drawable)
        visibility = if (ad.icon?.drawable == null) View.GONE else View.VISIBLE
    }
    view.mediaView = view.findViewById<MediaView>(R.id.ad_media).apply { mediaContent = ad.mediaContent }
    view.setNativeAd(ad)
}

private fun formatDate(iso: String?): String? = runCatching {
    OffsetDateTime.parse(iso).format(DateTimeFormatter.ofPattern(tr("dd/MM/yyyy")))
}.getOrNull()
