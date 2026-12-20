package com.fitcrat.app

import android.app.Application
import android.content.Context
import com.fitcrat.app.data.ActivityRepository
import com.fitcrat.app.data.ApiClient
import com.fitcrat.app.data.AuthRepository
import com.fitcrat.app.data.FastingStore
import com.fitcrat.app.data.GymRepository
import com.fitcrat.app.data.NutritionRepository
import com.fitcrat.app.data.PersonalRepository
import com.fitcrat.app.data.ProfileRepository
import com.fitcrat.app.data.SocialRepository
import com.fitcrat.app.data.PendingActivityStore
import com.fitcrat.app.data.TokenStore
import com.fitcrat.app.run.RunPhase
import com.fitcrat.app.run.RunTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Container de dependências simples (sem framework de DI por enquanto). */
class AppContainer(context: Context) {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true          // a API devolve NUMERIC do Postgres como string
        coerceInputValues = true
        explicitNulls = false
    }
    val tokens = TokenStore(context, json)
    val apiClient = ApiClient(tokens, json)
    val auth = AuthRepository(apiClient, tokens)
    val activities = ActivityRepository(apiClient, PendingActivityStore(context, json))
    val runTracker = RunTracker()
    val coach = com.fitcrat.app.data.CoachRepository(context, json, apiClient, activities) { auth.user.value?.id }
    private val runCheckpoint = com.fitcrat.app.data.RunCheckpointStore(java.io.File(context.filesDir, "run"), json)
    /** Havia uma atividade interrompida (app fechado no meio): a tela principal avisa. */
    val runRecovered = kotlinx.coroutines.flow.MutableStateFlow(false)
    val nutrition = NutritionRepository(apiClient)
    val gym = GymRepository(apiClient)
    val profile = ProfileRepository(apiClient)
    val personal = PersonalRepository(apiClient)
    val fasting = FastingStore(context, json)
    val social = SocialRepository(apiClient)
    val records = com.fitcrat.app.data.RecordsStore(context, json)
    val voice = com.fitcrat.app.voice.VoiceService(context)
    /** Pedido da Home para abrir a câmera do prato na Nutrição. */
    val openSnap = kotlinx.coroutines.flow.MutableStateFlow(false)
    val safety = com.fitcrat.app.data.SafetyRepository(apiClient)
    /** Freemium: moedas, vídeo premiado e assinatura Premium. */
    val monetization = com.fitcrat.app.monetization.Monetization(
        context, com.fitcrat.app.data.WalletRepository(apiClient),
    ) { auth.user.value?.id }.also { apiClient.walletSignals = it }

    /** Recupera a atividade interrompida e passa a gravar a atual em disco a cada 5 s e a cada mudança de fase. */
    fun keepRunSafe(scope: kotlinx.coroutines.CoroutineScope) {
        runCatching { runCheckpoint.load() }.getOrNull()?.let { (s, route) -> runRecovered.value = runTracker.restore(s, route) }
        scope.launch {
            var savedPhase = RunPhase.Idle
            var savedAt = 0L
            runTracker.state.collect { st ->
                val now = android.os.SystemClock.elapsedRealtime()
                if (st.phase == savedPhase && (st.phase == RunPhase.Idle || now - savedAt < 5_000)) return@collect
                savedPhase = st.phase
                savedAt = now
                val snap = runTracker.snapshot()
                withContext(Dispatchers.IO) {
                    runCatching { if (snap.phase == RunPhase.Idle) runCheckpoint.clear() else runCheckpoint.save(snap, st.route) }
                }
            }
        }
    }
}

class FitCratApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        com.fitcrat.app.i18n.I18n.load(this)
        container = AppContainer(this)
        container.keepRunSafe(CoroutineScope(SupervisorJob() + Dispatchers.Main))
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        com.fitcrat.app.i18n.I18n.load(this, newConfig) // a pessoa trocou o idioma do celular
        container.voice.languageChanged()
    }

    /** Emite quando há internet: logo ao começar a observar (se houver) e a cada vez que ela volta. */
    fun networkAvailable(): kotlinx.coroutines.flow.Flow<Unit> = kotlinx.coroutines.flow.callbackFlow {
        val cm = getSystemService(android.net.ConnectivityManager::class.java)
        val cb = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) { trySend(Unit) }
        }
        cm.registerDefaultNetworkCallback(cb)
        awaitClose { cm.unregisterNetworkCallback(cb) }
    }
}
