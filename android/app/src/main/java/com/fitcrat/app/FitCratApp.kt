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
import com.fitcrat.app.run.RunTracker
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
}

class FitCratApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
