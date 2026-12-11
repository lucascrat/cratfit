package com.fitcrat.app.ui.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.CommentDto
import com.fitcrat.app.data.CommunityDto
import com.fitcrat.app.data.EventDto
import com.fitcrat.app.data.FeedItemDto
import com.fitcrat.app.data.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Section<T>(val items: List<T> = emptyList(), val loading: Boolean = false, val error: String? = null)

data class CommentsUi(val activity: FeedItemDto, val items: List<CommentDto> = emptyList(), val loading: Boolean = true, val sending: Boolean = false)

class SocialViewModel(private val repo: SocialRepository) : ViewModel() {

    private val _feed = MutableStateFlow(Section<FeedItemDto>())
    val feed: StateFlow<Section<FeedItemDto>> = _feed.asStateFlow()

    private val _communities = MutableStateFlow(Section<CommunityDto>())
    val communities: StateFlow<Section<CommunityDto>> = _communities.asStateFlow()
    private val _mine = MutableStateFlow<Set<String>>(emptySet())
    val mine: StateFlow<Set<String>> = _mine.asStateFlow()

    private val _events = MutableStateFlow(Section<EventDto>())
    val events: StateFlow<Section<EventDto>> = _events.asStateFlow()

    private val _comments = MutableStateFlow<CommentsUi?>(null)
    val comments: StateFlow<CommentsUi?> = _comments.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun messageShown() { _message.value = null }

    /** ids com uma ação em andamento (evita duplo toque em curtir/entrar). */
    private val busy = mutableSetOf<String>()

    init { loadFeed(); loadCommunities(); loadEvents() }

    // ---- feed ----
    fun loadFeed() = viewModelScope.launch {
        _feed.update { it.copy(loading = true, error = null) }
        repo.feed()
            .onSuccess { l -> _feed.value = Section(l) }
            .onFailure { e -> _feed.update { it.copy(loading = false, error = e.message) } }
    }

    fun toggleLike(item: FeedItemDto) {
        if (!busy.add("like:${item.id}")) return
        // otimista: muda na hora e desfaz se o servidor recusar
        setLike(item.id, !item.liked_by_me)
        viewModelScope.launch {
            repo.toggleLike(item.id)
                .onSuccess { liked -> setLike(item.id, liked) }
                .onFailure { e -> setLike(item.id, item.liked_by_me); _message.value = e.message }
            busy.remove("like:${item.id}")
        }
    }

    private fun setLike(id: String, liked: Boolean) = _feed.update { s ->
        s.copy(items = s.items.map { f ->
            if (f.id != id || f.liked_by_me == liked) f
            else f.copy(liked_by_me = liked, likes_count = ((f.likes_count ?: 0.0) + if (liked) 1 else -1).coerceAtLeast(0.0))
        })
    }

    // ---- comentários ----
    fun openComments(item: FeedItemDto) {
        _comments.value = CommentsUi(item)
        viewModelScope.launch {
            repo.comments(item.id)
                .onSuccess { l -> _comments.update { c -> c?.takeIf { it.activity.id == item.id }?.copy(items = l, loading = false) } }
                .onFailure { e -> _comments.value = null; _message.value = e.message }
        }
    }

    fun closeComments() { _comments.value = null }

    fun sendComment(text: String) {
        val c = _comments.value ?: return
        val t = text.trim()
        if (t.isEmpty() || c.sending) return
        _comments.value = c.copy(sending = true)
        viewModelScope.launch {
            repo.addComment(c.activity.id, t)
                .onSuccess {
                    repo.comments(c.activity.id).onSuccess { l ->
                        _comments.update { cur -> cur?.takeIf { it.activity.id == c.activity.id }?.copy(items = l, sending = false) }
                    }
                    _feed.update { s -> s.copy(items = s.items.map { f -> if (f.id == c.activity.id) f.copy(comments_count = (f.comments_count ?: 0.0) + 1) else f }) }
                }
                .onFailure { e -> _comments.update { it?.copy(sending = false) }; _message.value = e.message }
            _comments.update { it?.copy(sending = false) }
        }
    }

    // ---- comunidades ----
    fun loadCommunities() = viewModelScope.launch {
        _communities.update { it.copy(loading = true, error = null) }
        repo.myCommunityIds().onSuccess { _mine.value = it }
        repo.communities()
            .onSuccess { l -> _communities.value = Section(l) }
            .onFailure { e -> _communities.update { it.copy(loading = false, error = e.message) } }
    }

    fun toggleCommunity(c: CommunityDto) {
        if (!busy.add("c:${c.id}")) return
        val joined = c.id in _mine.value
        viewModelScope.launch {
            (if (joined) repo.leaveCommunity(c.id) else repo.joinCommunity(c.id))
                .onSuccess {
                    _mine.update { if (joined) it - c.id else it + c.id }
                    _communities.update { s -> s.copy(items = s.items.map { x -> if (x.id == c.id) x.copy(members_count = (x.members_count + if (joined) -1 else 1).coerceAtLeast(0)) else x }) }
                }
                .onFailure { e -> _message.value = e.message }
            busy.remove("c:${c.id}")
        }
    }

    // ---- eventos ----
    fun loadEvents() = viewModelScope.launch {
        _events.update { it.copy(loading = true, error = null) }
        repo.events()
            .onSuccess { l -> _events.value = Section(l) }
            .onFailure { e -> _events.update { it.copy(loading = false, error = e.message) } }
    }

    fun toggleEvent(ev: EventDto) {
        if (!busy.add("e:${ev.id}")) return
        viewModelScope.launch {
            (if (ev.joined_by_me) repo.leaveEvent(ev.id) else repo.joinEvent(ev.id))
                .onSuccess {
                    val nowJoined = !ev.joined_by_me
                    _events.update { s ->
                        s.copy(items = s.items.map { x ->
                            if (x.id == ev.id) x.copy(joined_by_me = nowJoined, participants_count = ((x.participants_count ?: 0.0) + if (nowJoined) 1 else -1).coerceAtLeast(0.0)) else x
                        })
                    }
                }
                .onFailure { e -> _message.value = e.message }
            busy.remove("e:${ev.id}")
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                SocialViewModel(app.container.social)
            }
        }
    }
}
