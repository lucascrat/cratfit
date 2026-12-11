package com.fitcrat.app.data

import kotlinx.serialization.Serializable
import java.io.IOException

// ---- feed de atividades públicas ----

@Serializable
data class FeedItemDto(
    val id: String,
    val user_id: String? = null,
    val user_name: String? = null,
    val user_level: String? = null,
    val title: String? = null,
    val type: String = "running",
    @Serializable(with = FlexDoubleSerializer::class) val distance_km: Double? = null,
    val duration_seconds: Int = 0,
    val pace: String? = null,
    val calories: Int = 0,
    val created_at: String? = null,
    // COUNT(*) do Postgres chega como string
    @Serializable(with = FlexDoubleSerializer::class) val likes_count: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val comments_count: Double? = null,
    val liked_by_me: Boolean = false,
) {
    val likes: Int get() = likes_count?.toInt() ?: 0
    val comments: Int get() = comments_count?.toInt() ?: 0
}

@Serializable
data class LikeResult(val liked: Boolean)

@Serializable
data class CommentUser(val id: String? = null, val name: String? = null)

@Serializable
data class CommentDto(
    val id: String,
    val content: String,
    val created_at: String? = null,
    val users: CommentUser? = null,
)

@Serializable
data class CommentRequest(val content: String)

// ---- comunidades ----

@Serializable
data class CommunityDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val members_count: Int = 0,
    val is_private: Boolean = false,
)

@Serializable
data class MyCommunityDto(val community_id: String)

// ---- eventos ----

@Serializable
data class EventDto(
    val id: String,
    val title: String,
    val description: String? = null,
    val event_date: String? = null,
    val location: String? = null,
    val max_participants: Int? = null,
    @Serializable(with = FlexDoubleSerializer::class) val participants_count: Double? = null,
    val joined_by_me: Boolean = false,
) {
    val participants: Int get() = participants_count?.toInt() ?: 0
}

class SocialRepository(private val client: ApiClient) {

    private suspend fun <T> api(block: suspend () -> retrofit2.Response<T>): Result<T> = try {
        val r = block()
        val body = r.body()
        if (r.isSuccessful && body != null) Result.success(body)
        else Result.failure(Exception(client.errorMessage(r)))
    } catch (_: IOException) {
        Result.failure(Exception("Sem conexão com o servidor."))
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: "Erro inesperado"))
    }

    suspend fun feed(): Result<List<FeedItemDto>> = api { client.api.feed() }.map { it.data.orEmpty() }
    suspend fun toggleLike(id: String): Result<Boolean> =
        api { client.api.like(id) }.mapCatching { it.data?.liked ?: error("Resposta vazia") }
    suspend fun comments(id: String): Result<List<CommentDto>> = api { client.api.comments(id) }.map { it.data.orEmpty() }
    suspend fun addComment(id: String, text: String): Result<Unit> = api { client.api.addComment(id, CommentRequest(text)) }.map { }

    suspend fun communities(): Result<List<CommunityDto>> = api { client.api.communities() }.map { it.data.orEmpty() }
    suspend fun myCommunityIds(): Result<Set<String>> = api { client.api.myCommunities() }.map { r -> r.data.orEmpty().map { it.community_id }.toSet() }
    suspend fun joinCommunity(id: String): Result<Unit> = api { client.api.joinCommunity(id) }.map { }
    suspend fun leaveCommunity(id: String): Result<Unit> = api { client.api.leaveCommunity(id) }.map { }

    suspend fun events(): Result<List<EventDto>> = api { client.api.events() }.map { it.data.orEmpty() }
    suspend fun joinEvent(id: String): Result<Unit> = api { client.api.joinEvent(id) }.map { }
    suspend fun leaveEvent(id: String): Result<Unit> = api { client.api.leaveEvent(id) }.map { }
}
