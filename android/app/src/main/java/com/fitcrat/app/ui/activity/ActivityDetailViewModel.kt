package com.fitcrat.app.ui.activity

import com.fitcrat.app.i18n.tr
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.ActivityDetailDto
import com.fitcrat.app.data.ActivityRepository
import com.fitcrat.app.data.FeedItemDto
import com.fitcrat.app.data.SocialRepository
import com.fitcrat.app.run.ActivityMath
import com.fitcrat.app.run.SeriesPoint
import com.fitcrat.app.run.SplitRow
import com.fitcrat.app.ui.social.CommentsUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DetailUi(
    val loading: Boolean = true,
    val error: String? = null,
    val act: ActivityDetailDto? = null,
    val splits: List<SplitRow> = emptyList(),
    val pace: List<SeriesPoint> = emptyList(),
    val elevation: List<SeriesPoint> = emptyList(),
    val analyzing: Boolean = false,
    val analysisError: String? = null,
    val uploadingPhotos: Boolean = false,
    val posting: Boolean = false,
)

class ActivityDetailViewModel(
    private val id: String,
    private val repo: ActivityRepository,
    private val social: SocialRepository,
    private val appContext: android.content.Context,
) : ViewModel() {

    private val _ui = MutableStateFlow(DetailUi())
    val ui: StateFlow<DetailUi> = _ui.asStateFlow()

    private val _comments = MutableStateFlow<CommentsUi?>(null)
    val comments: StateFlow<CommentsUi?> = _comments.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    init { load() }

    fun load() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            repo.detail(id)
                .onSuccess { a ->
                    // parciais e gráficos saem da rota; contas fora da thread da tela
                    val (splits, pace, elev) = withContext(Dispatchers.Default) {
                        val r = a.route
                        val splitM = if (a.type == "cycling") 5000.0 else 1000.0
                        val total = a.duration_seconds.takeIf { it > 0 }
                        val rows = a.splits?.mapIndexed { i, s -> SplitRow(i + 1, s.m, s.sec, null) } ?: ActivityMath.splits(r, splitM, total)
                        Triple(rows, ActivityMath.paceSeries(r, totalSec = total), ActivityMath.elevationSeries(r))
                    }
                    _ui.update { it.copy(loading = false, act = a, splits = splits, pace = pace, elevation = elev) }
                }
                .onFailure { e -> _ui.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun analyze(refresh: Boolean = false) {
        if (_ui.value.analyzing) return
        viewModelScope.launch {
            _ui.update { it.copy(analyzing = true, analysisError = null) }
            repo.analysis(id, refresh)
                .onSuccess { text -> _ui.update { s -> s.copy(analyzing = false, act = s.act?.copy(ai_analysis = text)) } }
                .onFailure { e -> _ui.update { it.copy(analyzing = false, analysisError = e.message) } }
        }
    }

    // ---- postar, imagem e vídeo ----

    data class VideoState(val progress: Float? = null, val file: java.io.File? = null)

    private val _video = MutableStateFlow(VideoState())
    val video: StateFlow<VideoState> = _video.asStateFlow()
    private var videoJob: kotlinx.coroutines.Job? = null

    /** Dados para a imagem e o vídeo: os mesmos números da tela, parciais pelo tempo do cronômetro. */
    private fun videoInput(a: ActivityDetailDto): com.fitcrat.app.video.VideoInput {
        val splitM = if (a.type == "cycling") 5000 else 1000
        return com.fitcrat.app.video.VideoInput(
            type = a.type, title = a.title ?: com.fitcrat.app.nutrition.SocialMath.typeLabel(a.type),
            distanceM = a.distanceM, elapsedSec = a.duration_seconds.toLong(),
            // mesmo ritmo mostrado na tela (o salvo), se houver
            averagePaceSecPerKm = a.pace?.split(':')?.takeIf { it.size == 2 }?.let { (m, s) -> m.trim().toIntOrNull()?.let { mm -> s.trim().take(2).toIntOrNull()?.let { mm * 60 + it } } }
                ?: com.fitcrat.app.run.RunMath.averagePace(a.duration_seconds.toLong(), a.distanceM),
            calories = a.calories ?: 0, elevationGainM = a.elevationM,
            splits = _ui.value.splits.filter { it.meters >= splitM - 1 }.map { it.sec },
            splitDistanceM = splitM, route = a.route,
            dateLabel = runCatching {
                java.time.OffsetDateTime.parse(a.created_at).atZoneSameInstant(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern(tr("d 'de' MMM"), com.fitcrat.app.i18n.I18n.locale))
            }.getOrNull(),
        )
    }

    /** Imagem do post (mapa + números), a mesma que vai para o feed. */
    private suspend fun postJpeg(a: ActivityDetailDto, shot: com.fitcrat.app.video.MapShot?): ByteArray? = withContext(Dispatchers.Default) {
        runCatching { com.fitcrat.app.video.PostImage.jpeg(com.fitcrat.app.video.PostImage.render(videoInput(a), shot)) }.getOrNull()
    }

    private val _shareImage = MutableStateFlow<java.io.File?>(null)
    val shareImageFile: StateFlow<java.io.File?> = _shareImage.asStateFlow()

    fun shareImage(context: android.content.Context, shot: com.fitcrat.app.video.MapShot?) {
        val a = _ui.value.act ?: return
        viewModelScope.launch {
            val jpeg = postJpeg(a, shot) ?: run { _message.value = tr("Não foi possível criar a imagem."); return@launch }
            runCatching { com.fitcrat.app.video.VideoExport.imageFile(context, jpeg) }
                .onSuccess { _shareImage.value = it }
                .onFailure { _message.value = tr("Não foi possível criar a imagem: {0}", it.message) }
        }
    }

    fun closeShareImage() { _shareImage.value = null }

    /** O dono posta no feed da comunidade (imagem do mapa + legenda atual). */
    fun postToFeed(shot: com.fitcrat.app.video.MapShot?) {
        val a = _ui.value.act ?: return
        if (!a.is_mine || _ui.value.posting) return
        viewModelScope.launch {
            _ui.update { it.copy(posting = true) }
            // mantém a imagem que já existe; só gera uma nova se não houver
            val jpeg = if (a.map_image_url.isNullOrBlank()) postJpeg(a, shot) else null
            social.publish(id, a.description.orEmpty(), jpeg)
                .onSuccess { _message.value = tr("Postado no feed da comunidade! 🎉"); load() }
                .onFailure { e -> _message.value = tr("Não foi possível postar: {0}", e.message) }
            _ui.update { it.copy(posting = false) }
        }
    }

    fun unpublish() {
        val a = _ui.value.act ?: return
        if (!a.is_mine) return
        viewModelScope.launch {
            social.unpublish(id)
                .onSuccess { _ui.update { s -> s.copy(act = s.act?.copy(is_public = false)) }; _message.value = tr("Tirado do feed. Só você vê esta atividade.") }
                .onFailure { e -> _message.value = e.message }
        }
    }

    fun makeVideo(context: android.content.Context, shot: com.fitcrat.app.video.MapShot?, options: com.fitcrat.app.video.VideoOptions = com.fitcrat.app.video.VideoOptions()) {
        val a = _ui.value.act ?: return
        if (_video.value.progress != null) return
        if (a.route.size < 2) { _message.value = tr("A rota é curta demais para gerar um vídeo."); return }
        videoJob = viewModelScope.launch {
            _video.value = VideoState(progress = 0f)
            runCatching {
                withContext(Dispatchers.Default) {
                    com.fitcrat.app.video.RunVideoMaker.render(context.applicationContext, videoInput(a), shot, options) { p -> _video.value = VideoState(progress = p) }
                }
            }.onSuccess { file ->
                _video.value = VideoState(file = file)
                // o dono guarda uma cópia no R2 (aparece no carrossel do feed); falha não atrapalha
                if (a.is_mine && a.video_url.isNullOrBlank()) launch(Dispatchers.IO) {
                    social.attachVideo(id, file).onSuccess { url -> _ui.update { s -> s.copy(act = s.act?.copy(video_url = url)) } }
                }
            }.onFailure { e ->
                _video.value = VideoState()
                if (e !is kotlinx.coroutines.CancellationException) _message.value = tr("Não foi possível criar o vídeo ({0}).", e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun cancelVideo() { videoJob?.cancel(); _video.value = VideoState() }
    fun closeVideo() { _video.value = VideoState() }
    fun showMessage(m: String) { _message.value = m }

    // ---- fotos do carrossel (só o dono) ----

    /** Envia as fotos escolhidas na galeria ao R2 e acrescenta ao carrossel. */
    fun addPhotos(uris: List<android.net.Uri>) {
        val a = _ui.value.act ?: return
        if (!a.is_mine || _ui.value.uploadingPhotos || uris.isEmpty()) return
        viewModelScope.launch {
            _ui.update { it.copy(uploadingPhotos = true) }
            val room = SocialRepository.MAX_PHOTOS - a.photo_urls.size
            val urls = withContext(Dispatchers.IO) {
                uris.take(room).mapNotNull { uri ->
                    com.fitcrat.app.nutrition.ImageEncoder.toJpegBytes(appContext, uri, maxSide = 1600, quality = 82)?.let { social.uploadPostPhoto(it).getOrNull() }
                }
            }
            if (urls.isEmpty()) { _message.value = tr("Não foi possível enviar as fotos."); _ui.update { it.copy(uploadingPhotos = false) }; return@launch }
            savePhotos(a.photo_urls + urls)
            _ui.update { it.copy(uploadingPhotos = false) }
        }
    }

    fun removePhoto(url: String) {
        val a = _ui.value.act ?: return
        if (!a.is_mine) return
        viewModelScope.launch { savePhotos(a.photo_urls - url) }
    }

    private suspend fun savePhotos(list: List<String>) {
        social.setPhotos(id, list)
            .onSuccess { saved -> _ui.update { s -> s.copy(act = s.act?.copy(photo_urls = saved)) } }
            .onFailure { e -> _message.value = tr("Não foi possível salvar as fotos: {0}", e.message) }
    }

    fun toggleLike() {
        val a = _ui.value.act ?: return
        val liked = !a.liked_by_me
        setLike(liked)
        viewModelScope.launch {
            social.toggleLike(id)
                .onSuccess { setLike(it) }
                .onFailure { e -> setLike(a.liked_by_me); _message.value = e.message }
        }
    }

    private fun setLike(liked: Boolean) = _ui.update { s ->
        val a = s.act ?: return@update s
        if (a.liked_by_me == liked) s
        else s.copy(act = a.copy(liked_by_me = liked, likes_count = (a.likes_count + if (liked) 1 else -1).coerceAtLeast(0)))
    }

    private fun asFeedItem(a: ActivityDetailDto) = FeedItemDto(id = a.id, user_id = a.user_id, user_name = a.user_name, title = a.title, type = a.type)

    fun openComments() {
        val a = _ui.value.act ?: return
        _comments.value = CommentsUi(asFeedItem(a))
        viewModelScope.launch {
            social.comments(id)
                .onSuccess { l -> _comments.update { it?.copy(items = l, loading = false) } }
                .onFailure { e -> _comments.value = null; _message.value = e.message }
        }
    }

    fun closeComments() { _comments.value = null }

    fun sendComment(text: String) {
        val c = _comments.value ?: return
        if (text.isBlank() || c.sending) return
        _comments.value = c.copy(sending = true)
        viewModelScope.launch {
            social.addComment(id, text.trim())
                .onSuccess {
                    social.comments(id).onSuccess { l -> _comments.update { it?.copy(items = l) } }
                    _ui.update { s -> s.copy(act = s.act?.let { it.copy(comments_count = it.comments_count + 1) }) }
                }
                .onFailure { e -> _message.value = e.message }
            _comments.update { it?.copy(sending = false) }
        }
    }

    companion object {
        fun factory(id: String) = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                ActivityDetailViewModel(id, app.container.activities, app.container.social, app)
            }
        }
    }
}
