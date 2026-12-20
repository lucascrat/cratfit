package com.fitcrat.app.data

import com.fitcrat.app.i18n.tr
import kotlinx.serialization.Serializable
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

// ---- feed de atividades públicas ----

@Serializable
data class FeedItemDto(
    val id: String,
    val user_id: String? = null,
    val user_name: String? = null,
    val user_level: String? = null,
    val user_avatar_url: String? = null,
    val title: String? = null,
    val description: String? = null,
    val map_image_url: String? = null,
    @Serializable(with = FlexDoubleSerializer::class) val elevation_gain_m: Double? = null,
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
    val author_followed: Boolean = false,
    val video_url: String? = null,
    /** Fotos extras do carrossel (R2). */
    val photo_urls: List<String> = emptyList(),
    /** Selos: recordes e 2º/3º melhores tempos desta atividade. */
    val achievements: List<AchievementDto> = emptyList(),
) {
    val likes: Int get() = likes_count?.toInt() ?: 0
    val comments: Int get() = comments_count?.toInt() ?: 0
}

@Serializable
data class LikeResult(val liked: Boolean)

@Serializable
data class CommentUser(val id: String? = null, val name: String? = null, val avatar_url: String? = null)

@Serializable
data class CommentDto(
    val id: String,
    val content: String,
    val created_at: String? = null,
    val users: CommentUser? = null,
)

@Serializable
data class CommentRequest(val content: String)

// ---- perfis ----

@Serializable
data class PublicUserDto(
    val id: String,
    val name: String? = null,
    val avatar_url: String? = null,
    val bio: String? = null,
    val level: String? = null,
    @Serializable(with = FlexDoubleSerializer::class) val followers_count: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val following_count: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val posts_count: Double? = null,
    @Serializable(with = FlexDoubleSerializer::class) val posts_km: Double? = null,
    val is_following: Boolean = false,
    val is_me: Boolean = false,
    val is_blocked: Boolean = false,
) {
    val followers: Int get() = followers_count?.toInt() ?: 0
    val followingN: Int get() = following_count?.toInt() ?: 0
    val posts: Int get() = posts_count?.toInt() ?: 0
}

@Serializable
data class PersonDto(
    val id: String,
    val name: String? = null,
    val avatar_url: String? = null,
    val level: String? = null,
    @Serializable(with = FlexDoubleSerializer::class) val followers_count: Double? = null,
    val is_following: Boolean = false,
)

@Serializable
data class FollowResult(val following: Boolean, val followers_count: Int = 0)

@Serializable
data class PatchActivityRequest(
    val is_public: Boolean? = null, val description: String? = null, val map_image_url: String? = null,
    val video_url: String? = null, val photo_urls: List<String>? = null,
)

@Serializable
data class ProfileEditRequest(val name: String? = null, val bio: String? = null, val avatar_url: String? = null)

/** As rotas de upload devolvem { url, data, publicUrl } com o mesmo link do R2 (data/publicUrl: API antiga). */
@Serializable
data class UploadResponse(val url: String? = null, val data: String? = null, val publicUrl: String? = null) {
    val link: String? get() = (url ?: data ?: publicUrl)?.takeIf { it.startsWith("http") }
}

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

    companion object {
        /** Fotos extras por atividade (o servidor aceita até 6). */
        const val MAX_PHOTOS = 6
    }

    private suspend fun <T> api(block: suspend () -> retrofit2.Response<T>): Result<T> = try {
        val r = block()
        val body = r.body()
        if (r.isSuccessful && body != null) Result.success(body)
        else Result.failure(Exception(client.errorMessage(r)))
    } catch (_: IOException) {
        Result.failure(Exception(tr("Sem conexão com o servidor.")))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e // cancelado (ex.: novo toque): não é erro
    } catch (e: Exception) {
        Result.failure(Exception(e.message ?: tr("Erro inesperado")))
    }

    /** Página do feed. following = só de quem eu sigo; before = created_at do último item (rolagem infinita). */
    suspend fun feed(following: Boolean = false, before: String? = null, limit: Int = 15): Result<List<FeedItemDto>> =
        api { client.api.feed(limit, if (following) "following" else null, before) }.map { it.data.orEmpty() }

    suspend fun user(id: String): Result<PublicUserDto> =
        api { client.api.publicUser(id) }.mapCatching { it.data ?: error(tr("Perfil não encontrado")) }
    suspend fun userPosts(id: String, before: String? = null): Result<List<FeedItemDto>> =
        api { client.api.userPosts(id, 30, before) }.map { it.data.orEmpty() }
    suspend fun toggleFollow(id: String): Result<FollowResult> =
        api { client.api.follow(id) }.mapCatching { it.data ?: error(tr("Resposta vazia")) }
    suspend fun followers(id: String): Result<List<PersonDto>> = api { client.api.followers(id) }.map { it.data.orEmpty() }
    suspend fun following(id: String): Result<List<PersonDto>> = api { client.api.following(id) }.map { it.data.orEmpty() }
    suspend fun search(q: String): Result<List<PersonDto>> = api { client.api.searchUsers(q) }.map { it.data.orEmpty() }

    /**
     * Publica no feed uma atividade já salva, com legenda, imagem do post (opcional) e fotos
     * extras do carrossel. Se alguma foto não subir, posta com as que subiram.
     */
    suspend fun publish(activityId: String, caption: String, imageJpeg: ByteArray?, photos: List<ByteArray> = emptyList()): Result<Unit> {
        val url = imageJpeg?.let { bytes -> uploadPostPhoto(bytes).getOrNull() }
        val photoUrls = photos.take(MAX_PHOTOS).mapNotNull { uploadPostPhoto(it).getOrNull() }
        return api {
            client.api.patchActivity(
                activityId,
                PatchActivityRequest(is_public = true, description = caption.trim(), map_image_url = url, photo_urls = photoUrls.takeIf { it.isNotEmpty() }),
            )
        }.map { }
    }

    /** Guarda no R2 uma foto de post. Devolve o link público. */
    suspend fun uploadPostPhoto(jpeg: ByteArray): Result<String> =
        api { client.api.uploadActivityImage(part(jpeg, "foto.jpg")) }.mapCatching { it.link ?: error(tr("O servidor não guardou a foto.")) }

    /** Troca a lista de fotos do carrossel (as tiradas da lista saem do R2 no servidor). */
    suspend fun setPhotos(activityId: String, urls: List<String>): Result<List<String>> =
        api { client.api.patchActivity(activityId, PatchActivityRequest(photo_urls = urls.take(MAX_PHOTOS))) }.map { urls.take(MAX_PHOTOS) }

    suspend fun unpublish(activityId: String): Result<Unit> =
        api { client.api.patchActivity(activityId, PatchActivityRequest(is_public = false)) }.map { }

    suspend fun deleteActivity(activityId: String): Result<Unit> = api { client.api.deleteActivity(activityId) }.map { }

    /** Envia a foto de perfil e grava no usuário. Devolve o usuário atualizado. */
    suspend fun setAvatar(jpeg: ByteArray): Result<User> {
        val url = api { client.api.uploadAvatar(part(jpeg, "avatar.jpg")) }.getOrElse { return Result.failure(it) }.link
            ?: return Result.failure(Exception(tr("O servidor não guardou a foto. Tente de novo.")))
        return api { client.api.editMe(ProfileEditRequest(avatar_url = url)) }.mapCatching { it.data ?: error(tr("Resposta vazia")) }
    }

    /** Guarda no R2 a foto do prato analisada pela IA. Devolve o link público. */
    suspend fun uploadMealPhoto(jpeg: ByteArray): Result<String> =
        api { client.api.uploadMealPhoto(part(jpeg, "prato.jpg")) }.mapCatching { it.link ?: error(tr("Sem link")) }

    /** Guarda no R2 o vídeo da atividade e liga o link à atividade. */
    suspend fun attachVideo(activityId: String, mp4: java.io.File): Result<String> {
        val body = mp4.asRequestBody("video/mp4".toMediaType())
        val filePart = okhttp3.MultipartBody.Part.createFormData("file", "atividade.mp4", body)
        val url = api { client.api.uploadActivityVideo(filePart) }.getOrElse { return Result.failure(it) }.link
            ?: return Result.failure(Exception(tr("Sem link")))
        return api { client.api.patchActivity(activityId, PatchActivityRequest(video_url = url)) }.map { url }
    }

    suspend fun setBio(bio: String): Result<User> =
        api { client.api.editMe(ProfileEditRequest(bio = bio.trim().take(160))) }.mapCatching { it.data ?: error(tr("Resposta vazia")) }

    private fun part(bytes: ByteArray, name: String) = okhttp3.MultipartBody.Part.createFormData(
        "file", name, bytes.toRequestBody("image/jpeg".toMediaType()),
    )
    suspend fun toggleLike(id: String): Result<Boolean> =
        api { client.api.like(id) }.mapCatching { it.data?.liked ?: error(tr("Resposta vazia")) }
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
