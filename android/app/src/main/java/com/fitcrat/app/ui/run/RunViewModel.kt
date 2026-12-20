package com.fitcrat.app.ui.run

import com.fitcrat.app.i18n.tr
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.data.ActivityDto
import com.fitcrat.app.data.ActivityRepository
import com.fitcrat.app.data.CreateActivityRequest
import com.fitcrat.app.data.RoutePointDto
import com.fitcrat.app.data.SaveResult
import com.fitcrat.app.run.RunMath
import com.fitcrat.app.run.RunState
import com.fitcrat.app.run.RunTracker
import com.fitcrat.app.run.RunTrackingService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.ceil
import kotlin.math.roundToInt

class RunViewModel(
    private val appContext: Context,
    private val tracker: RunTracker,
    private val repo: ActivityRepository,
    private val records: com.fitcrat.app.data.RecordsStore,
    private val profile: com.fitcrat.app.data.ProfileRepository,
    private val social: com.fitcrat.app.data.SocialRepository,
    private val coach: com.fitcrat.app.data.CoachRepository,
) : ViewModel() {

    val guide = coach.guide.state
    /** Treino do Treinador esperando começar. */
    val armed = coach.armed.asStateFlow()
    fun skipStep() { coach.guide.skip(tracker.state.value) }
    fun disarm() { coach.armed.value = null }

    // ---------------------------------------------------------------- postar no feed ao terminar

    /** Atividade recém-salva que o app oferece postar no feed da comunidade. */
    data class PostOffer(val activityId: String, val input: com.fitcrat.app.video.VideoInput, val shot: com.fitcrat.app.video.MapShot?, val posting: Boolean = false)

    private val _postOffer = MutableStateFlow<PostOffer?>(null)
    val postOffer = _postOffer.asStateFlow()

    fun dismissPost() { _postOffer.value = null }

    fun publish(caption: String, image: android.graphics.Bitmap?, photos: List<android.net.Uri> = emptyList()) {
        val offer = _postOffer.value ?: return
        if (offer.posting) return
        _postOffer.value = offer.copy(posting = true)
        viewModelScope.launch {
            val jpeg = image?.let { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.fitcrat.app.video.PostImage.jpeg(it) } }
            // fotos da galeria: lado maior 1600 px, JPEG 82% (boa no feed, leve no R2)
            val extra = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                photos.mapNotNull { com.fitcrat.app.nutrition.ImageEncoder.toJpegBytes(appContext, it, maxSide = 1600, quality = 82) }
            }
            social.publish(offer.activityId, caption, jpeg, extra)
                .onSuccess { _postOffer.value = null; _message.value = tr("Postado no feed da comunidade! 🎉") }
                .onFailure { e -> _postOffer.value = offer.copy(posting = false); _message.value = tr("Não foi possível postar: {0}", e.message) }
        }
    }

    val personalRecords = records.records

    private val _autoPause = MutableStateFlow(records.autoPause)
    val autoPause = _autoPause.asStateFlow()
    private val _voice = MutableStateFlow(records.voiceCues)
    val voice = _voice.asStateFlow()

    /** Recordes quebrados na última atividade salva (mostrados num cartão de comemoração). */
    private val _newRecords = MutableStateFlow<List<com.fitcrat.app.run.NewRecord>>(emptyList())
    val newRecords = _newRecords.asStateFlow()
    fun dismissRecords() { _newRecords.value = emptyList() }

    // ---------------------------------------------------------------- vídeo da atividade

    data class VideoUi(val progress: Float? = null, val file: java.io.File? = null, val error: String? = null)

    /** Última atividade salva, para gerar o vídeo depois de salvar. */
    data class LastRun(val input: com.fitcrat.app.video.VideoInput, val shot: com.fitcrat.app.video.MapShot?, val activityId: String? = null)

    private val _video = MutableStateFlow(VideoUi())
    val video = _video.asStateFlow()
    private val _lastRun = MutableStateFlow<LastRun?>(null)
    val lastRun = _lastRun.asStateFlow()
    private var videoJob: kotlinx.coroutines.Job? = null

    fun videoInput(s: RunState, title: String) = com.fitcrat.app.video.VideoInput(
        type = s.type, title = title.trim().ifEmpty { defaultTitle(s.type) },
        distanceM = s.distanceM, elapsedSec = s.elapsedSec, averagePaceSecPerKm = s.averagePaceSecPerKm,
        calories = s.calories, elevationGainM = s.elevationGainM,
        splits = s.splits, splitDistanceM = s.splitDistanceM, route = s.route,
    )

    fun makeVideo(input: com.fitcrat.app.video.VideoInput, shot: com.fitcrat.app.video.MapShot?) {
        if (_video.value.progress != null) return
        if (input.route.size < 2) { _message.value = tr("A rota é curta demais para gerar um vídeo."); return }
        videoJob = viewModelScope.launch {
            _video.value = VideoUi(progress = 0f)
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    com.fitcrat.app.video.RunVideoMaker.render(appContext, input, shot) { p -> _video.value = VideoUi(progress = p) }
                }
            }.onSuccess { file ->
                _video.value = VideoUi(file = file)
                // guarda uma cópia no R2, ligada à atividade (em segundo plano; falha não atrapalha)
                _lastRun.value?.activityId?.let { id ->
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { social.attachVideo(id, file) }
                }
            }
                .onFailure { e ->
                    _video.value = if (e is kotlinx.coroutines.CancellationException) VideoUi()
                    else VideoUi(error = tr("Não foi possível criar o vídeo neste aparelho ({0}).", e.message ?: e.javaClass.simpleName))
                }
        }
    }

    fun cancelVideo() { videoJob?.cancel(); _video.value = VideoUi() }
    fun closeVideo() { _video.value = VideoUi() }

    private val _splitM = MutableStateFlow(records.splitDistanceM)
    val splitDistanceM = _splitM.asStateFlow()
    fun setSplitDistance(m: Int) {
        val v = RunMath.clampSplit(m)
        records.splitDistanceM = v
        _splitM.value = v
    }

    fun setAutoPause(on: Boolean) { records.autoPause = on; _autoPause.value = on }
    fun setVoice(on: Boolean) { records.voiceCues = on; _voice.value = on }

    val state: StateFlow<RunState> = tracker.state
    val pendingCount = repo.pending.count

    private val _type = MutableStateFlow("running")
    val selectedType = _type.asStateFlow()

    private val _history = MutableStateFlow<List<ActivityDto>>(emptyList())
    val history = _history.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving = _saving.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    /** Histórico enxuto do tipo escolhido, para o cartão "Seu progresso". */
    private val _stats = MutableStateFlow<List<com.fitcrat.app.run.StatActivity>>(emptyList())
    val stats = _stats.asStateFlow()

    private fun loadStats() {
        val type = _type.value
        viewModelScope.launch {
            repo.stats(type).onSuccess { list ->
                if (_type.value == type) _stats.value = list
                // recordes do servidor (todas as atividades, de qualquer celular) entram nas melhores marcas locais
                records.seed(list.map { com.fitcrat.app.run.ActivitySummary(type, it.distanceM, it.durationSec, it.elevationM, it.efforts) })
            }
        }
    }

    fun selectType(type: String) {
        if (type == _type.value) return
        _type.value = type
        _stats.value = emptyList()
        loadStats()
    }
    fun showMessage(text: String) { _message.value = text }
    fun clearMessage() { _message.value = null }

    fun start() {
        // calorias com o corpo real do perfil (quando houver)
        profile.profile.value?.let { p ->
            val age = p.birth_date?.take(4)?.toIntOrNull()?.let { java.time.LocalDate.now().year - it }
            tracker.setBody(p.weight_kg, p.height_cm, age, p.gender?.let { it == "male" })
        }
        val session = coach.armed.value
        coach.armed.value = null
        if (session != null) selectType("running")
        // recuperação parado não pode parar o relógio do treino
        val rests = session?.steps?.any { it.kind == com.fitcrat.app.run.coach.StepKind.Recover } == true
        tracker.start(_type.value, autoPause = _autoPause.value && !rests, splitDistanceM = _splitM.value)
        if (session != null) coach.guide.begin(session, tracker.state.value.id) else coach.guide.clear()
        RunTrackingService.start(appContext)
    }

    fun pause() = tracker.pause()
    fun resume() {
        tracker.resume()
        RunTrackingService.start(appContext) // atividade recuperada: o serviço de GPS não está mais rodando
    }
    fun finish() = tracker.finish()
    fun discard() { coach.guide.clear(); tracker.reset() }

    /** Título sugerido: "Corrida da manhã", etc. */
    fun defaultTitle(type: String): String {
        coach.guide.state.value?.takeIf { it.runId == tracker.state.value.id }?.let { return tr("Treino: {0}", it.session.type.label) }
        val hour = LocalTime.now().hour
        val period = when {
            hour < 5 -> tr("da madrugada")
            hour < 12 -> tr("da manhã")
            hour < 18 -> tr("da tarde")
            else -> tr("da noite")
        }
        return tr("{0} {1}##título", typeLabel(type), period)
    }

    /** Reenvia pendentes e recarrega o histórico. */
    fun refresh() {
        viewModelScope.launch {
            _loading.value = true
            if (profile.profile.value == null) profile.load()
            val synced = repo.syncPending()
            if (synced > 0) _message.value = tr("{0} atividade(s) pendente(s) enviada(s).", synced)
            repo.recent(50).onSuccess { list ->
                _history.value = list
                records.seed(list.filter { it.type != "gym" }.map {
                    com.fitcrat.app.run.ActivitySummary(it.type, it.distanceKm * 1000, it.duration_seconds.toLong(), 0.0)
                })
            }
            loadStats()
            _loading.value = false
        }
    }

    fun save(title: String, effort: Int?, isPublic: Boolean, notes: String, shot: com.fitcrat.app.video.MapShot? = null) {
        if (_saving.value) return
        val snapshot = tracker.state.value
        val req = buildRequest(snapshot, title, effort, isPublic, notes)
        val summary = com.fitcrat.app.run.RecordsMath.summarize(snapshot)
        val forVideo = LastRun(videoInput(snapshot, title), shot)
        viewModelScope.launch {
            _saving.value = true
            when (val r = repo.save(req)) {
                is SaveResult.Sent -> { r.id?.let { _postOffer.value = PostOffer(it, forVideo.input, shot) }; _lastRun.value = forVideo.copy(activityId = r.id); _newRecords.value = records.register(summary); val trained = coach.onRunSaved(snapshot, effort, r.id); tracker.reset(); _message.value = if (trained != null) tr("Treino concluído e marcado no seu plano! 💪") else tr("Atividade salva!"); refresh(); viewModelScope.launch { coach.load() } }
                SaveResult.Queued -> { _lastRun.value = forVideo; _newRecords.value = records.register(summary); coach.onRunSaved(snapshot, effort, null); tracker.reset(); _message.value = tr("Sem internet: a atividade será enviada quando houver conexão.") }
                is SaveResult.Failed -> _message.value = tr("Não foi possível salvar: {0}", r.message)
            }
            _saving.value = false
        }
    }

    private fun buildRequest(s: RunState, title: String, effort: Int?, isPublic: Boolean, notes: String): CreateActivityRequest {
        // No máximo ~500 pontos na rota enviada (o app web também simplificava).
        val step = ceil(s.route.size / 500.0).toInt().coerceAtLeast(1)
        val points = s.route.filterIndexed { i, _ -> i % step == 0 || i == s.route.lastIndex }
            .map { RoutePointDto(it.lat, it.lng, it.timestamp, it.speed, it.altitude, it.elapsedMs) }
        // melhores esforços pela rota completa (antes da simplificação), sem contar pausas
        val efforts = com.fitcrat.app.run.RecordsMath.summarize(s).efforts.mapKeys { it.key.name }
        return CreateActivityRequest(
            title = title.trim().ifEmpty { defaultTitle(s.type) },
            type = s.type,
            distance_km = (s.distanceM / 1000.0 * 100).roundToInt() / 100.0,
            duration_seconds = s.elapsedSec.toInt(),
            pace = RunMath.formatPace(s.averagePaceSecPerKm),
            calories = s.calories,
            elevation_gain_m = (s.elevationGainM * 10).roundToInt() / 10.0,
            route_data = points,
            is_public = isPublic,
            effort_level = effort,
            notes = notes.trim().ifEmpty { null },
            best_efforts = efforts.takeIf { s.type != "cycling" },
            // dia em que a atividade terminou, mesmo se for enviada ou recuperada depois
            performed_at = s.route.lastOrNull()?.let { java.time.Instant.ofEpochMilli(it.timestamp).toString() },
            client_id = s.id.ifEmpty { null },
        )
    }

    companion object {
        fun typeLabel(type: String) = when (type) {
            "walking" -> tr("Caminhada")
            "cycling" -> tr("Ciclismo")
            else -> tr("Corrida")
        }

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as FitCratApp
                RunViewModel(app.applicationContext, app.container.runTracker, app.container.activities, app.container.records, app.container.profile, app.container.social, app.container.coach)
            }
        }
    }
}
