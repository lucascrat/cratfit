package com.fitcrat.app.ui.social

import com.fitcrat.app.i18n.tr
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.AuthRepository
import com.fitcrat.app.data.FeedItemDto
import com.fitcrat.app.data.PersonDto
import com.fitcrat.app.data.PublicUserDto
import com.fitcrat.app.data.SocialRepository
import com.fitcrat.app.nutrition.ImageEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UserProfileUi(
    val user: PublicUserDto? = null,
    val posts: List<FeedItemDto> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val uploading: Boolean = false,
)

/** Lista de seguidores / seguindo aberta no perfil. */
data class PeopleUi(val title: String, val items: List<PersonDto> = emptyList(), val loading: Boolean = true)

class UserProfileViewModel(
    private val repo: SocialRepository,
    private val auth: AuthRepository,
    private val appContext: Context,
    val userId: String,
) : ViewModel() {
    val myId: String? get() = auth.user.value?.id

    private val _ui = MutableStateFlow(UserProfileUi())
    val ui: StateFlow<UserProfileUi> = _ui.asStateFlow()
    private val _people = MutableStateFlow<PeopleUi?>(null)
    val people: StateFlow<PeopleUi?> = _people.asStateFlow()
    private val _comments = MutableStateFlow<CommentsUi?>(null)
    val comments: StateFlow<CommentsUi?> = _comments.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    private var busy = false

    init { load() }

    fun load() = viewModelScope.launch {
        _ui.update { it.copy(loading = it.user == null, error = null) }
        val user = repo.user(userId)
        val posts = repo.userPosts(userId)
        user.onSuccess { u -> _ui.update { it.copy(user = u, posts = posts.getOrDefault(it.posts), loading = false) } }
            .onFailure { e -> _ui.update { it.copy(loading = false, error = e.message) } }
    }

    fun toggleFollow() {
        val u = _ui.value.user ?: return
        if (busy) return
        busy = true
        // otimista
        _ui.update { it.copy(user = u.copy(is_following = !u.is_following, followers_count = (u.followers + if (u.is_following) -1 else 1).toDouble())) }
        viewModelScope.launch {
            repo.toggleFollow(userId)
                .onSuccess { r -> _ui.update { s -> s.copy(user = s.user?.copy(is_following = r.following, followers_count = r.followers_count.toDouble())) } }
                .onFailure { e -> _ui.update { it.copy(user = u) }; _message.value = e.message }
            busy = false
        }
    }

    fun openPeople(followers: Boolean) {
        _people.value = PeopleUi(if (followers) tr("Seguidores") else tr("Seguindo"))
        viewModelScope.launch {
            (if (followers) repo.followers(userId) else repo.following(userId))
                .onSuccess { l -> _people.update { it?.copy(items = l, loading = false) } }
                .onFailure { e -> _people.value = null; _message.value = e.message }
        }
    }

    fun closePeople() { _people.value = null }

    fun followFromList(id: String) = viewModelScope.launch {
        repo.toggleFollow(id)
            .onSuccess { r -> _people.update { p -> p?.copy(items = p.items.map { if (it.id == id) it.copy(is_following = r.following) else it }) } }
            .onFailure { e -> _message.value = e.message }
    }

    // ---- foto e bio (só no meu perfil) ----
    fun changeAvatar(uri: Uri) {
        if (_ui.value.uploading) return
        _ui.update { it.copy(uploading = true) }
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) { ImageEncoder.toJpegBytes(appContext, uri, 640, square = true, quality = 85) }
            if (bytes == null) {
                _ui.update { it.copy(uploading = false) }; _message.value = tr("Não foi possível ler a foto."); return@launch
            }
            repo.setAvatar(bytes)
                .onSuccess { u ->
                    auth.user.value?.let { cur -> auth.updateUser(cur.copy(avatar_url = u.avatar_url, bio = u.bio)) }
                    _ui.update { s -> s.copy(uploading = false, user = s.user?.copy(avatar_url = u.avatar_url)) }
                    _message.value = tr("Foto de perfil atualizada!")
                }
                .onFailure { e -> _ui.update { it.copy(uploading = false) }; _message.value = e.message }
        }
    }

    fun saveBio(bio: String) = viewModelScope.launch {
        repo.setBio(bio)
            .onSuccess { u ->
                auth.user.value?.let { cur -> auth.updateUser(cur.copy(bio = u.bio)) }
                _ui.update { s -> s.copy(user = s.user?.copy(bio = u.bio)) }
                _message.value = tr("Perfil atualizado.")
            }
            .onFailure { e -> _message.value = e.message }
    }

    // ---- posts ----
    fun toggleLike(item: FeedItemDto) {
        setLike(item.id, !item.liked_by_me)
        viewModelScope.launch {
            repo.toggleLike(item.id)
                .onSuccess { setLike(item.id, it) }
                .onFailure { e -> setLike(item.id, item.liked_by_me); _message.value = e.message }
        }
    }

    private fun setLike(id: String, liked: Boolean) = _ui.update { s ->
        s.copy(posts = s.posts.map { f ->
            if (f.id != id || f.liked_by_me == liked) f
            else f.copy(liked_by_me = liked, likes_count = ((f.likes_count ?: 0.0) + if (liked) 1 else -1).coerceAtLeast(0.0))
        })
    }

    fun unpublish(item: FeedItemDto) = viewModelScope.launch {
        repo.unpublish(item.id)
            .onSuccess {
                _ui.update { s -> s.copy(posts = s.posts.filterNot { it.id == item.id }, user = s.user?.copy(posts_count = ((s.user.posts_count ?: 1.0) - 1).coerceAtLeast(0.0))) }
                _message.value = tr("Atividade retirada do feed.")
            }
            .onFailure { e -> _message.value = e.message }
    }

    fun openComments(item: FeedItemDto) {
        _comments.value = CommentsUi(item)
        viewModelScope.launch {
            repo.comments(item.id)
                .onSuccess { l -> _comments.update { c -> c?.copy(items = l, loading = false) } }
                .onFailure { e -> _comments.value = null; _message.value = e.message }
        }
    }

    fun closeComments() { _comments.value = null }

    fun sendComment(text: String) {
        val c = _comments.value ?: return
        if (text.isBlank() || c.sending) return
        _comments.value = c.copy(sending = true)
        viewModelScope.launch {
            repo.addComment(c.activity.id, text.trim())
                .onSuccess {
                    repo.comments(c.activity.id).onSuccess { l -> _comments.update { it?.copy(items = l) } }
                    _ui.update { s -> s.copy(posts = s.posts.map { if (it.id == c.activity.id) it.copy(comments_count = (it.comments_count ?: 0.0) + 1) else it }) }
                }
                .onFailure { e -> _message.value = e.message }
            _comments.update { it?.copy(sending = false) }
        }
    }

    companion object {
        fun factory(userId: String) = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                UserProfileViewModel(app.container.social, app.container.auth, app.applicationContext, userId)
            }
        }
    }
}
