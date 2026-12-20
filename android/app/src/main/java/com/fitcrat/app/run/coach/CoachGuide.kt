package com.fitcrat.app.run.coach

import com.fitcrat.app.i18n.tr
import com.fitcrat.app.run.RunState
import com.fitcrat.app.run.VoiceCues
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class StepResult(val meters: Double, val sec: Long)

/** Treino guiado em andamento, gravado a cada troca de etapa para continuar se o app fechar. */
@Serializable
data class GuideState(
    val session: CoachSession,
    val runId: String,
    val index: Int = 0,
    val startM: Double = 0.0,
    val startSec: Long = 0,
    val results: List<StepResult> = emptyList(),
) {
    val finished: Boolean get() = index >= session.steps.size
    val step: CoachStep? get() = session.steps.getOrNull(index)
    val next: CoachStep? get() = session.steps.getOrNull(index + 1)

    /** 0..1 da etapa atual. */
    fun progress(run: RunState): Float {
        val s = step ?: return 1f
        return (s.meters?.let { (run.distanceM - startM) / it } ?: ((run.elapsedSec - startSec).toDouble() / s.seconds!!)).toFloat().coerceIn(0f, 1f)
    }

    /** "240 m" ou "1:30" que faltam. */
    fun remaining(run: RunState): String {
        val s = step ?: return ""
        s.meters?.let { m -> return CoachText.distance((m - (run.distanceM - startM)).coerceAtLeast(0.0).roundToInt()) }
        return CoachText.clock((s.seconds!! - (run.elapsedSec - startSec)).coerceAtLeast(0))
    }

    /** Ritmo médio desta etapa (s/km); null nos primeiros metros. */
    fun stepPace(run: RunState): Int? {
        val m = run.distanceM - startM; val t = run.elapsedSec - startSec
        return if (m >= 30 && t >= 10) (t / (m / 1000)).roundToInt() else null
    }

    /** Fração dos trechos fortes feitos no ritmo (5 s de folga). Trecho não feito conta como perdido. */
    fun hit(): Double? {
        val work = session.steps.withIndex().filter { it.value.kind == StepKind.Work && it.value.paceSlow != null }
        if (work.isEmpty()) return null
        return work.count { (i, s) ->
            val r = results.getOrNull(i)
            r != null && r.meters > 0 && r.sec / (r.meters / 1000) <= s.paceSlow!! + 5 &&
                (s.meters?.let { r.meters >= it * 0.95 } ?: (r.sec >= s.seconds!! * 0.95))
        }.toDouble() / work.size
    }

    /** Treino vale como feito quando ao menos 60% da distância planejada foi cumprida ou todas as etapas passaram. */
    fun counts(run: RunState) = finished || run.distanceM >= session.distanceM * 0.6
}

/** Conduz o treino etapa por etapa. O serviço de GPS chama [onTick] a cada segundo e fala o que voltar. */
class CoachGuide(private val save: (GuideState?) -> Unit = {}, initial: GuideState? = null) {
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<GuideState?> = _state.asStateFlow()
    private var lastCoachSec = 0L
    private var warned = -1

    private fun set(g: GuideState?) { _state.value = g; save(g) }

    fun begin(session: CoachSession, runId: String) {
        lastCoachSec = 0; warned = -1
        set(GuideState(session, runId))
    }

    fun clear() { if (_state.value != null) set(null) }

    fun onTick(run: RunState): List<String> {
        val cues = ArrayList<String>()
        while (true) {
            val g = _state.value ?: return cues
            if (g.runId != run.id) return cues
            val s = g.step ?: return cues
            val over = s.meters?.let { run.distanceM - g.startM >= it } ?: (run.elapsedSec - g.startSec >= s.seconds!!)
            if (!over) { coach(g, s, run)?.let(cues::add); return cues }
            cues += advance(g, StepResult(s.meters?.toDouble() ?: (run.distanceM - g.startM), if (s.meters != null) run.elapsedSec - g.startSec else s.seconds!!.toLong()),
                startM = if (s.meters != null) g.startM + s.meters else run.distanceM,
                startSec = if (s.seconds != null) g.startSec + s.seconds else run.elapsedSec)
        }
    }

    fun skip(run: RunState): String? {
        val g = _state.value?.takeIf { !it.finished } ?: return null
        return advance(g, StepResult(run.distanceM - g.startM, run.elapsedSec - g.startSec), run.distanceM, run.elapsedSec)
    }

    /** Fecha a etapa em andamento ao encerrar a corrida, para o trecho quase completo contar. */
    fun close(run: RunState): GuideState? {
        val g = _state.value?.takeIf { it.runId == run.id } ?: return null
        return if (g.finished) g else g.copy(results = g.results + StepResult(run.distanceM - g.startM, run.elapsedSec - g.startSec))
    }

    private fun advance(g: GuideState, r: StepResult, startM: Double, startSec: Long): String {
        val n = g.copy(index = g.index + 1, startM = startM, startSec = startSec, results = g.results + r)
        set(n)
        lastCoachSec = startSec
        return n.step?.let(CoachText::say) ?: tr("Treino concluído. Parabéns! Você já pode finalizar.")
    }

    /** Aviso de 10 segundos e correção de ritmo, sem tagarelar. */
    private fun coach(g: GuideState, s: CoachStep, run: RunState): String? {
        val left = s.seconds?.let { it - (run.elapsedSec - g.startSec) }
        if (left != null && s.seconds > 30 && left <= 10 && warned != g.index) { warned = g.index; return tr("Faltam 10 segundos.") }
        val pace = g.stepPace(run) ?: return null
        val fast = s.paceFast ?: return null
        val slow = s.paceSlow ?: return null
        val inStep = run.elapsedSec - g.startSec
        val every = if (s.kind == StepKind.Work) 60 else 180
        if (inStep < 40 || run.elapsedSec - lastCoachSec < every) return null
        val text = when {
            s.kind == StepKind.Work && pace > slow + 8 -> tr("Acelere um pouco.")
            s.kind == StepKind.Work && pace < fast - 12 -> tr("Segure o ritmo para aguentar até o fim.")
            s.kind != StepKind.Work && pace < fast - 15 -> tr("Mais devagar, este trecho é leve.")
            else -> return null
        }
        lastCoachSec = run.elapsedSec
        return text
    }
}

/** Textos dos treinos: tela e voz. */
object CoachText {
    fun clock(sec: Long) = "%d:%02d".format(sec / 60, sec % 60)
    fun pace(sec: Int) = clock(sec.toLong())
    fun distance(m: Int): String = if (m < 1000) "$m m" else "%.1f km".format(com.fitcrat.app.i18n.I18n.locale, m / 1000.0)
    fun length(s: CoachStep): String = s.meters?.let(::distance) ?: s.seconds!!.let { if (it % 60 == 0) "${it / 60} min" else if (it < 60) "$it s" else clock(it.toLong()) }
    fun paceRange(s: CoachStep): String? = if (s.paceFast == null || s.paceSlow == null) null else tr("{0} a {1} /km", pace(s.paceFast), pace(s.paceSlow))

    fun name(s: CoachStep, type: SessionType? = null): String = when (s.kind) {
        StepKind.Warmup -> tr("Aquecimento")
        StepKind.Easy -> tr("Corrida leve")
        StepKind.Work -> if (type == SessionType.WalkRun) tr("Correr") else tr("Forte")
        StepKind.Recover -> if (type == SessionType.WalkRun) tr("Andar") else tr("Recuperar")
        StepKind.Cooldown -> tr("Volta à calma")
    }

    /** Linhas do treino com as repetições juntas: "6 × 400 m", "Recuperar 2 min". */
    fun summary(session: CoachSession): List<Pair<String, String?>> = buildList {
        val work = session.steps.filter { it.kind == StepKind.Work }
        var grouped = false
        session.steps.forEach { s ->
            when {
                s.kind == StepKind.Work && work.size > 1 -> if (!grouped) {
                    grouped = true
                    add(tr("{0} × {1} {2}", work.size, length(s), if (session.type == SessionType.WalkRun) tr("correndo") else tr("forte")) to paceRange(s))
                    session.steps.firstOrNull { it.kind == StepKind.Recover }?.let { add(tr("{0} {1} entre eles", length(it), if (session.type == SessionType.WalkRun) tr("andando") else tr("de recuperação")) to null) }
                }
                s.kind == StepKind.Recover -> Unit
                else -> add("${name(s, session.type)} • ${length(s)}" to paceRange(s))
            }
        }
    }

    private fun spoken(s: CoachStep) = s.meters?.let { m ->
        if (m < 1000) tr("{0} metros", m) else (if (m % 1000 == 0) "${m / 1000}" else "%.1f".format(com.fitcrat.app.i18n.I18n.locale, m / 1000.0)) + if (m == 1000) tr(" quilômetro") else if (m < 2000) tr(" quilômetro##fração") else tr(" quilômetros")
    } ?: VoiceCues.duration(s.seconds!!.toLong())

    fun say(s: CoachStep): String {
        val rep = if (s.kind == StepKind.Work && (s.reps ?: 1) > 1) tr("Repetição {0} de {1}. ", s.rep, s.reps) else ""
        val head = when (s.kind) {
            StepKind.Warmup -> tr("Aqueça por")
            StepKind.Easy -> tr("Corra leve por")
            StepKind.Work -> tr("{0}Forte por", rep)
            StepKind.Recover -> tr("Recupere por")
            StepKind.Cooldown -> tr("Volta à calma. Vá leve por")
        }
        val pace = if (s.kind == StepKind.Work && s.paceFast != null && s.paceSlow != null) tr(" Ritmo entre {0} e {1} por quilômetro.", VoiceCues.pace(s.paceFast), VoiceCues.pace(s.paceSlow)) else ""
        return "$head ${spoken(s)}.$pace"
    }
}
