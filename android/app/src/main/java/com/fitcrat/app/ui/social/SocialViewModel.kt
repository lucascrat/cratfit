package com.fitcrat.app.ui.social

import com.fitcrat.app.i18n.tr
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
import com.fitcrat.app.data.PersonDto
import com.fitcrat.app.data.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Section<T>(val items: List<T> = emptyList(), val loading: Boolean = false, val error: String? = null)

data class CommentsUi(val activity: FeedItemDto, val items: List<CommentDto> = emptyList(), val loading: Boolean = true, val sending: Boolean = false)

/** Uma lista do feed com rolagem infinita. */
data class FeedState(
    val items: List<FeedItemDto> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val end: Boolean = false,
    val error: String? = null,
)

class SocialViewModel(private val repo: SocialRepository, val myId: String?) : ViewModel() {

    private val _forYou = MutableStateFlow(FeedState())
    val forYou: StateFlow<FeedState> = _forYou.asStateFlow()
    private val _following = MutableStateFlow(FeedState())
    val following: StateFlow<FeedState> = _following.asStateFlow()
    private fun flow(f: Boolean) = if (f) _following else _forYou

    private val _suggested = MutableStateFlow<List<PersonDto>>(emptyList())
    val suggested: StateFlow<List<PersonDto>> = _suggested.asStateFlow()

    private val _search = MutableStateFlow(Section<PersonDto>())
    val search: StateFlow<Section<PersonDto>> = _search.asStateFlow()
    private var searchJob: kotlinx.coroutines.Job? = null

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

    init { refresh(false); loadSuggestions(); loadCommunities(); loadEvents() }

    // ---- feed ----
    fun refresh(following: Boolean, pull: Boolean = false) = viewModelScope.launch {
        val f = flow(following)
        f.update { it.copy(loading = it.items.isEmpty(), refreshing = pull, error = null) }
        repo.feed(following)
            .onSuccess { l -> f.value = FeedState(items = l, end = l.size < PAGE) }
            .onFailure { e -> f.update { it.copy(loading = false, refreshing = false, error = e.message) } }
    }

    /** Chamado quando a lista chega perto do fim. */
    fun loadMore(following: Boolean) {
        val f = flow(following)
        val s = f.value
        if (s.loading || s.loadingMore || s.end || s.items.isEmpty()) return
        f.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            repo.feed(following, before = s.items.last().created_at)
                .onSuccess { l -> f.update { cur -> cur.copy(items = (cur.items + l).distinctBy { it.id }, loadingMore = false, end = l.size < PAGE) } }
                .onFailure { e -> f.update { it.copy(loadingMore = false) }; _message.value = e.message }
        }
    }

    private fun editItems(transform: (FeedItemDto) -> FeedItemDto) {
        _forYou.update { it.copy(items = it.items.map(transform)) }
        _following.update { it.copy(items = it.items.map(transform)) }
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

    private fun setLike(id: String, liked: Boolean) = editItems { f ->
        if (f.id != id || f.liked_by_me == liked) f
        else f.copy(liked_by_me = liked, likes_count = ((f.likes_count ?: 0.0) + if (liked) 1 else -1).coerceAtLeast(0.0))
    }

    /** Seguir/deixar de seguir (do feed, da busca ou das sugestões). */
    fun toggleFollow(userId: String) {
        if (!busy.add("f:$userId")) return
        viewModelScope.launch {
            repo.toggleFollow(userId)
                .onSuccess { r ->
                    editItems { if (it.user_id == userId) it.copy(author_followed = r.following) else it }
                    _suggested.update { l -> l.map { if (it.id == userId) it.copy(is_following = r.following, followers_count = r.followers_count.toDouble()) else it } }
                    _search.update { s -> s.copy(items = s.items.map { if (it.id == userId) it.copy(is_following = r.following, followers_count = r.followers_count.toDouble()) else it }) }
                    if (r.following) _message.value = tr("Seguindo! As atividades aparecem na aba Seguindo.")
                    refresh(true)
                }
                .onFailure { e -> _message.value = e.message }
            busy.remove("f:$userId")
        }
    }

    fun unpublish(item: FeedItemDto) = viewModelScope.launch {
        repo.unpublish(item.id)
            .onSuccess {
                _forYou.update { s -> s.copy(items = s.items.filterNot { it.id == item.id }) }
                _following.update { s -> s.copy(items = s.items.filterNot { it.id == item.id }) }
                _message.value = tr("Atividade retirada do feed.")
            }
            .onFailure { e -> _message.value = e.message }
    }

    // ---- pessoas ----
    private fun loadSuggestions() = viewModelScope.launch {
        repo.search("").onSuccess { l -> _suggested.value = l.filterNot { it.is_following }.take(12) }
    }

    fun searchPeople(q: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(300)
            _search.update { it.copy(loading = true, error = null) }
            repo.search(q)
                .onSuccess { _search.value = Section(it) }
                .onFailure { e -> _search.update { it.copy(loading = false, error = e.message) } }
        }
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
                    editItems { f -> if (f.id == c.activity.id) f.copy(comments_count = (f.comments_count ?: 0.0) + 1) else f }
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
        const val PAGE = 15
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                SocialViewModel(app.container.social, app.container.auth.user.value?.id)
            }
        }
    }
}
