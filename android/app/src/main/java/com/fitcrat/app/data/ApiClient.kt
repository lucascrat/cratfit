package com.fitcrat.app.data

import com.fitcrat.app.i18n.I18n
import com.fitcrat.app.i18n.tr
import com.fitcrat.app.BuildConfig
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface FitcratApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): retrofit2.Response<Envelope<AuthData>>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): retrofit2.Response<Envelope<AuthData>>

    @POST("auth/google")
    suspend fun google(@Body body: GoogleRequest): retrofit2.Response<Envelope<AuthData>>

    @POST("activities")
    suspend fun createActivity(@Body body: CreateActivityRequest): retrofit2.Response<Envelope<ActivityDto>>

    @GET("activities/mine")
    suspend fun myActivities(@Query("limit") limit: Int = 20): retrofit2.Response<Envelope<List<ActivityDto>>>

    @GET("activities/{id}/detail")
    suspend fun activityDetail(@Path("id") id: String): retrofit2.Response<Envelope<ActivityDetailDto>>

    @POST("activities/{id}/analysis")
    suspend fun activityAnalysis(@Path("id") id: String, @Query("refresh") refresh: Int? = null): retrofit2.Response<Envelope<ActivityAnalysisDto>>

    @GET("activities/stats")
    suspend fun activityStats(@Query("type") type: String): retrofit2.Response<Envelope<List<StatsActivityDto>>>

    // ---- nutrição ----
    @GET("nutrition/meals/daily")
    suspend fun dailyMeals(@Query("date") date: String): retrofit2.Response<DailyMealsResponse>

    @POST("nutrition/meals")
    suspend fun logMeal(@Body body: LogMealRequest): retrofit2.Response<Envelope<JsonElement>>

    @DELETE("nutrition/meals/items/{id}")
    suspend fun deleteMealItem(@Path("id") id: String): retrofit2.Response<Envelope<JsonElement>>

    @GET("nutrition/history")
    suspend fun nutritionHistory(@Query("start") start: String, @Query("end") end: String, @Query("tz") tz: Int): retrofit2.Response<Envelope<List<HistoryDayDto>>>

    @GET("nutrition/goals")
    suspend fun goals(): retrofit2.Response<Envelope<GoalsDto>>

    @PUT("nutrition/goals")
    suspend fun saveGoals(@Body body: GoalsRequest): retrofit2.Response<Envelope<GoalsDto>>

    @PUT("nutrition/water")
    suspend fun saveWater(@Body body: WaterRequest): retrofit2.Response<Envelope<JsonElement>>

    @GET("nutrition/foods/search")
    suspend fun searchFoods(@Query("q") q: String, @Query("limit") limit: Int = 20): retrofit2.Response<Envelope<List<FoodDto>>>

    @GET("nutrition/foods/popular")
    suspend fun popularFoods(@Query("limit") limit: Int = 12): retrofit2.Response<Envelope<List<FoodDto>>>

    @GET("activities/feed")
    suspend fun feed(
        @Query("limit") limit: Int = 15,
        @Query("scope") scope: String? = null,
        @Query("before") before: String? = null,
    ): retrofit2.Response<Envelope<List<FeedItemDto>>>

    @PATCH("activities/{id}")
    suspend fun patchActivity(@Path("id") id: String, @Body body: PatchActivityRequest): retrofit2.Response<Envelope<JsonElement>>

    @DELETE("activities/{id}")
    suspend fun deleteActivity(@Path("id") id: String): retrofit2.Response<Envelope<JsonElement>>

    // ---- perfis e seguidores ----
    @GET("users/me")
    suspend fun me(): retrofit2.Response<Envelope<User>>

    @PUT("users/me")
    suspend fun editMe(@Body body: ProfileEditRequest): retrofit2.Response<Envelope<User>>

    @GET("users/search")
    suspend fun searchUsers(@Query("q") q: String): retrofit2.Response<Envelope<List<PersonDto>>>

    @GET("users/{id}")
    suspend fun publicUser(@Path("id") id: String): retrofit2.Response<Envelope<PublicUserDto>>

    @GET("users/{id}/activities")
    suspend fun userPosts(@Path("id") id: String, @Query("limit") limit: Int = 30, @Query("before") before: String? = null): retrofit2.Response<Envelope<List<FeedItemDto>>>

    @POST("users/{id}/follow")
    suspend fun follow(@Path("id") id: String): retrofit2.Response<Envelope<FollowResult>>

    @GET("users/{id}/followers")
    suspend fun followers(@Path("id") id: String): retrofit2.Response<Envelope<List<PersonDto>>>

    @GET("users/{id}/following")
    suspend fun following(@Path("id") id: String): retrofit2.Response<Envelope<List<PersonDto>>>

    @Multipart
    @POST("upload/avatar")
    suspend fun uploadAvatar(@Part file: okhttp3.MultipartBody.Part): retrofit2.Response<UploadResponse>

    @Multipart
    @POST("upload/activity-image")
    suspend fun uploadActivityImage(@Part file: okhttp3.MultipartBody.Part): retrofit2.Response<UploadResponse>

    @Multipart
    @POST("upload/meal-photo")
    suspend fun uploadMealPhoto(@Part file: okhttp3.MultipartBody.Part): retrofit2.Response<UploadResponse>

    @Multipart
    @POST("upload/activity-video")
    suspend fun uploadActivityVideo(@Part file: okhttp3.MultipartBody.Part): retrofit2.Response<UploadResponse>

    @POST("activities/{id}/like")
    suspend fun like(@Path("id") id: String): retrofit2.Response<Envelope<LikeResult>>

    @GET("activities/{id}/comments")
    suspend fun comments(@Path("id") id: String): retrofit2.Response<Envelope<List<CommentDto>>>

    @POST("activities/{id}/comments")
    suspend fun addComment(@Path("id") id: String, @Body body: CommentRequest): retrofit2.Response<Envelope<JsonElement>>

    @GET("communities")
    suspend fun communities(): retrofit2.Response<Envelope<List<CommunityDto>>>

    @GET("communities/mine")
    suspend fun myCommunities(): retrofit2.Response<Envelope<List<MyCommunityDto>>>

    @POST("communities/{id}/join")
    suspend fun joinCommunity(@Path("id") id: String): retrofit2.Response<Envelope<JsonElement>>

    @DELETE("communities/{id}/leave")
    suspend fun leaveCommunity(@Path("id") id: String): retrofit2.Response<Envelope<JsonElement>>

    @GET("events")
    suspend fun events(): retrofit2.Response<Envelope<List<EventDto>>>

    @POST("events/{id}/join")
    suspend fun joinEvent(@Path("id") id: String): retrofit2.Response<Envelope<JsonElement>>

    @DELETE("events/{id}/leave")
    suspend fun leaveEvent(@Path("id") id: String): retrofit2.Response<Envelope<JsonElement>>

    @POST("ai/personal/chat")
    suspend fun personalChat(@Body body: ChatRequest): retrofit2.Response<Envelope<ChatReply>>

    @PUT("users/me")
    suspend fun updateMe(@Body body: UpdateMeRequest): retrofit2.Response<Envelope<User>>

    @GET("training/coach")
    suspend fun coachPlan(): retrofit2.Response<Envelope<com.fitcrat.app.run.coach.CoachPlan>>

    @PUT("training/coach")
    suspend fun saveCoachPlan(@Body body: com.fitcrat.app.run.coach.CoachPlan): retrofit2.Response<Envelope<JsonElement>>

    @DELETE("training/coach")
    suspend fun deleteCoachPlan(): retrofit2.Response<Envelope<JsonElement>>

    @GET("training/profile")
    suspend fun profile(): retrofit2.Response<Envelope<ProfileDto>>

    @PUT("training/profile")
    suspend fun saveProfile(@Body body: ProfileRequest): retrofit2.Response<Envelope<ProfileDto>>

    @GET("exercises/muscle-groups")
    suspend fun muscleGroups(): retrofit2.Response<Envelope<List<MuscleGroupDto>>>

    @GET("exercises")
    suspend fun exercises(
        @Query("muscle_group_id") group: String? = null,
        @Query("search") search: String? = null,
        @Query("limit") limit: Int = 60,
    ): retrofit2.Response<Envelope<List<ExerciseDto>>>

    @POST("nutrition/analyze/text")
    suspend fun analyzeText(@Body body: AnalyzeTextRequest): retrofit2.Response<Envelope<AnalysisDto>>

    @POST("nutrition/analyze/image")
    suspend fun analyzeImage(@Body body: AnalyzeImageRequest): retrofit2.Response<Envelope<AnalysisDto>>

    // ---- segurança: denunciar, bloquear e excluir conta ----
    @POST("safety/report")
    suspend fun report(@Body body: ReportRequest): retrofit2.Response<Envelope<JsonElement>>

    @POST("safety/block/{id}")
    suspend fun block(@Path("id") id: String): retrofit2.Response<Envelope<BlockResult>>

    @POST("users/me/delete")
    suspend fun deleteAccount(@Body body: DeleteAccountRequest): retrofit2.Response<Envelope<JsonElement>>

    // ---- freemium: moedas e assinatura ----
    @GET("wallet")
    suspend fun wallet(): retrofit2.Response<Envelope<WalletDto>>

    @POST("wallet/reward/claim")
    suspend fun claimReward(@Body body: RewardClaimRequest): retrofit2.Response<Envelope<WalletDto>>

    @POST("wallet/subscription/verify")
    suspend fun verifySubscription(@Body body: VerifySubscriptionRequest): retrofit2.Response<Envelope<WalletDto>>
}

/** Recebe o saldo que a API manda nos cabeçalhos X-Coins / X-Premium e o aviso de "sem moedas" (402). */
interface WalletSignals {
    fun onWalletHeaders(coins: Int, premium: Boolean)
    fun onNoCoins()
    fun onAiFailed()
}

class ApiClient(private val tokens: TokenStore, val json: Json) {

    private val baseUrl = BuildConfig.API_BASE_URL

    /** Cliente simples (sem authenticator) usado só para renovar o token. */
    private val refreshClient = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val authInterceptor = Interceptor { chain ->
        val token = tokens.accessToken
        val request = chain.request().newBuilder()
            .header("X-App-Language", I18n.locale.language) // mensagens, IA, alimentos e exercícios no idioma do app
        if (token != null) request.header("Authorization", "Bearer $token")
        chain.proceed(request.build())
    }

    /** Em 401 tenta renovar o token uma vez e repete a requisição. */
    private val authenticator = object : Authenticator {
        override fun authenticate(route: Route?, response: Response): Request? {
            if (response.request.url.encodedPath.contains("/auth/")) return null
            if (responseCount(response) >= 2) return null

            synchronized(this) {
                val sent = response.request.header("Authorization")?.removePrefix("Bearer ")
                val current = tokens.accessToken
                // Outra requisição já renovou o token enquanto esta esperava.
                if (current != null && current != sent) return withToken(response.request, current)

                val renewed = refresh() ?: return null
                return withToken(response.request, renewed)
            }
        }

        private fun withToken(request: Request, token: String) =
            request.newBuilder().header("Authorization", "Bearer $token").build()

        private fun responseCount(response: Response): Int {
            var r: Response? = response
            var n = 1
            while (r?.priorResponse != null) { n++; r = r.priorResponse }
            return n
        }
    }

    /** Retorna o novo access token, ou null se o refresh falhou. Só limpa a sessão se o servidor recusar. */
    private fun refresh(): String? {
        val refreshToken = tokens.refreshToken ?: return null
        val body = """{"refresh_token":${json.encodeToString(kotlinx.serialization.serializer<String>(), refreshToken)}}"""
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(baseUrl + "auth/refresh").post(body).build()
        return try {
            refreshClient.newCall(request).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) { tokens.clear(); return null }
                if (!resp.isSuccessful) return null
                val data = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject["data"]?.jsonObject
                    ?: return null
                val access = data["access_token"]?.jsonPrimitive?.content ?: return null
                val newRefresh = data["refresh_token"]?.jsonPrimitive?.content ?: refreshToken
                tokens.saveTokens(access, newRefresh)
                access
            }
        } catch (_: Exception) {
            null // sem rede: mantém a sessão
        }
    }

    /** Quem acompanha as moedas (Monetization); ligado depois de criado. */
    @Volatile var walletSignals: WalletSignals? = null

    private val walletInterceptor = Interceptor { chain ->
        val resp = chain.proceed(chain.request())
        val signals = walletSignals
        if (signals != null) {
            val coins = resp.header("X-Coins")?.toIntOrNull()
            if (coins != null) signals.onWalletHeaders(coins, resp.header("X-Premium") == "1")
            val path = chain.request().url.encodedPath
            val ai = path.contains("/analyze/") || path.contains("/personal/chat") || path.endsWith("/analysis")
            if (resp.code == 402) signals.onNoCoins()
            else if (ai && resp.code >= 400) signals.onAiFailed() // a moeda foi devolvida: atualiza o saldo
        }
        resp
    }

    private val okHttp = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(walletInterceptor)
        .authenticator(authenticator)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                    redactHeader("Authorization")
                })
            }
        }
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(75, TimeUnit.SECONDS) // análise por IA (foto) pode levar dezenas de segundos
        .build()

    val api: FitcratApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttp)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(FitcratApi::class.java)

    /** Extrai a mensagem { "error": "..." } de uma resposta de erro da API. */
    fun errorMessage(resp: retrofit2.Response<*>): String {
        val raw = resp.errorBody()?.string().orEmpty()
        val msg = runCatching {
            (json.parseToJsonElement(raw) as? JsonObject)?.get("error")?.jsonPrimitive?.content
        }.getOrNull()
        return msg ?: tr("Erro {0}", resp.code())
    }
}
