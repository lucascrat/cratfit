package com.fitcrat.app.run

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

enum class RunPhase { Idle, Running, Paused, Review }

data class RunState(
    /** Identificador da atividade, criado no início: reenviar não duplica no servidor. */
    val id: String = "",
    val phase: RunPhase = RunPhase.Idle,
    val type: String = "running",
    /** Tempo em movimento: pausas (manuais ou automáticas) não contam. */
    val elapsedSec: Long = 0,
    val distanceM: Double = 0.0,
    val currentPaceSecPerKm: Int? = null,
    val averagePaceSecPerKm: Int? = null,
    val calories: Int = 0,
    val elevationGainM: Double = 0.0,
    val gpsAccuracyM: Float? = null,
    val route: List<RoutePoint> = emptyList(),
    /** Segundos gastos em cada parcial completa (a cada [splitDistanceM] metros). */
    val splits: List<Int> = emptyList(),
    /** Distância de cada parcial, escolhida pelo usuário (50 m a 1 km; ex.: 200 m para treino de tiro). */
    val splitDistanceM: Int = 1000,
    val currentSpeedKmh: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    /** Pausa automática ligada para esta atividade. */
    val autoPause: Boolean = false,
    /** Parado com a pausa automática ligada: o tempo não corre. */
    val autoPaused: Boolean = false,
    /** Metros e segundos da parcial em andamento. */
    val currentSplitM: Double = 0.0,
    val currentSplitSec: Long = 0,
) {
    val isActive get() = phase == RunPhase.Running || phase == RunPhase.Paused
    val averageSpeedKmh get() = if (elapsedSec > 0) distanceM / elapsedSec * 3.6 else 0.0
}

/** Tudo que o RunTracker precisa para continuar depois de o app ser fechado (a rota é gravada à parte). */
@kotlinx.serialization.Serializable
data class RunSnapshot(
    val id: String,
    val type: String,
    val phase: RunPhase,
    val elapsedMs: Long,
    val distanceM: Double,
    val calories: Double,
    val maxSpeed: Double,
    val splits: List<Int>,
    val lastSplitElapsedMs: Long,
    val splitDistance: Int,
    val elevationGain: Double,
    val altitudeRef: Double? = null,
    val autoPause: Boolean,
    val bmr: Double,
    /** Quantos pontos da rota estavam gravados neste momento. */
    val points: Int = 0,
)

/**
 * Estado e regras de uma atividade em andamento. Vive no AppContainer (escopo do processo),
 * então sobrevive à troca de telas; o RunTrackingService alimenta com localizações e ticks.
 * Chamado sempre na main thread.
 */
class RunTracker {
    private val _state = MutableStateFlow(RunState())
    val state: StateFlow<RunState> = _state.asStateFlow()

    private var id = ""
    private var type = "running"
    private var phase = RunPhase.Idle
    private var elapsedMs = 0L
    private var lastTickMs = 0L
    private var distanceM = 0.0
    private var calories = 0.0
    private var smoothedSpeed = 0.0 // m/s
    private var maxSpeed = 0.0 // m/s
    private var gpsAccuracy: Float? = null
    private var route: List<RoutePoint> = emptyList()
    private val splits = ArrayList<Int>()
    private var lastSplitElapsedMs = 0L
    private var splitDistance = 1000
    private var elevationGain = 0.0
    private var altitudeRef: Double? = null

    private var autoPauseEnabled = false
    private var autoPaused = false
    private var lastMoveMs = 0L
    private var lastRaw: RoutePoint? = null

    private var bmr = RunMath.bmr(weightKg = 70.0, heightCm = 175.0, age = 30, male = true)

    /** Usa os dados do perfil no cálculo de calorias (padrão: 70 kg, 175 cm, 30 anos). */
    fun setBody(weightKg: Double?, heightCm: Double?, age: Int?, male: Boolean?) {
        bmr = RunMath.bmr(
            weightKg = weightKg?.takeIf { it in 25.0..350.0 } ?: 70.0,
            heightCm = heightCm?.takeIf { it in 100.0..250.0 } ?: 175.0,
            age = age?.takeIf { it in 10..100 } ?: 30,
            male = male ?: true,
        )
    }

    fun start(
        activityType: String,
        nowMs: Long = System.currentTimeMillis(),
        autoPause: Boolean = false,
        splitDistanceM: Int = 1000,
    ) {
        resetInternal()
        id = java.util.UUID.randomUUID().toString()
        type = activityType
        splitDistance = RunMath.clampSplit(splitDistanceM)
        phase = RunPhase.Running
        autoPauseEnabled = autoPause
        lastTickMs = nowMs
        lastMoveMs = nowMs
        publish()
    }

    fun pause(nowMs: Long = System.currentTimeMillis()) {
        if (phase != RunPhase.Running) return
        tick(nowMs)
        phase = RunPhase.Paused
        autoPaused = false
        publish()
    }

    fun resume(nowMs: Long = System.currentTimeMillis()) {
        if (phase != RunPhase.Paused) return
        lastTickMs = nowMs
        lastMoveMs = nowMs
        phase = RunPhase.Running
        publish()
    }

    /** Encerra a gravação e vai para a revisão (salvar / descartar). */
    fun finish(nowMs: Long = System.currentTimeMillis()) {
        if (!_state.value.isActive) return
        tick(nowMs)
        phase = RunPhase.Review
        autoPaused = false
        publish()
    }

    /** Descarta tudo e volta ao início. */
    fun reset() {
        resetInternal()
        publish()
    }

    fun snapshot() = RunSnapshot(
        id, type, phase, elapsedMs, distanceM, calories, maxSpeed, splits.toList(), lastSplitElapsedMs,
        splitDistance, elevationGain, altitudeRef, autoPauseEnabled, bmr, route.size,
    )

    /** Traz de volta uma atividade interrompida. Volta pausada: o tempo com o app fechado não conta. */
    fun restore(s: RunSnapshot, points: List<RoutePoint>): Boolean {
        if (phase != RunPhase.Idle || s.phase == RunPhase.Idle) return false
        id = s.id; type = s.type
        phase = if (s.phase == RunPhase.Review) RunPhase.Review else RunPhase.Paused
        elapsedMs = s.elapsedMs; distanceM = s.distanceM; calories = s.calories; maxSpeed = s.maxSpeed
        splits.addAll(s.splits); lastSplitElapsedMs = s.lastSplitElapsedMs; splitDistance = s.splitDistance
        elevationGain = s.elevationGain; altitudeRef = s.altitudeRef
        autoPauseEnabled = s.autoPause; bmr = s.bmr
        route = points
        publish()
        return true
    }

    /** Chamado 1x por segundo pelo serviço. */
    fun tick(nowMs: Long = System.currentTimeMillis()) {
        if (phase == RunPhase.Running) {
            if (autoPauseEnabled && !autoPaused && nowMs - lastMoveMs > AUTO_PAUSE_AFTER_MS) {
                autoPaused = true
                smoothedSpeed = 0.0
            }
            if (!autoPaused) {
                val dtMs = (nowMs - lastTickMs).coerceAtLeast(0)
                elapsedMs += dtMs
                // Quem está parado deixa a velocidade suavizada cair (o ponto só entra quando há movimento).
                val lastPoint = route.lastOrNull()
                if (lastPoint != null && nowMs - lastPoint.timestamp > 5_000) smoothedSpeed *= 0.7
                if (smoothedSpeed < 0.1) smoothedSpeed = 0.0
                val mets = RunMath.mets(smoothedSpeed * 3.6, type)
                calories += bmr / 24.0 * mets * (dtMs / 3_600_000.0)
            }
        }
        lastTickMs = nowMs
        if (phase != RunPhase.Idle && phase != RunPhase.Review) publish()
    }

    fun onLocation(p: RoutePoint) {
        gpsAccuracy = p.accuracy ?: gpsAccuracy
        if (phase != RunPhase.Running) {
            if (phase == RunPhase.Paused) publish()
            return
        }
        val acc = p.accuracy ?: 0f
        val prevRaw = lastRaw
        if (acc <= 50f) lastRaw = p

        // Primeiro ponto: mais tolerante (até 80 m).
        val last = route.lastOrNull()
        if (last == null) {
            if (acc <= 80f) {
                route = listOf(p.copy(elapsedMs = elapsedMs))
                altitudeRef = p.altitude
                lastMoveMs = p.timestamp
            }
            publish()
            return
        }

        // Sinal ruim (> 50 m) é descartado.
        if (acc > 50f) { publish(); return }

        if (autoPaused) {
            // Volta a contar quando há movimento real desde a última leitura (não só deriva do GPS).
            val rawDt = if (prevRaw != null) (p.timestamp - prevRaw.timestamp) / 1000.0 else 0.0
            val rawV = if (prevRaw != null && rawDt > 0) RunMath.haversineM(prevRaw.lat, prevRaw.lng, p.lat, p.lng) / rawDt else 0.0
            val fromLast = RunMath.haversineM(last.lat, last.lng, p.lat, p.lng)
            if (rawV >= RESUME_SPEED && rawV <= 12.5 && fromLast >= 5.0) {
                autoPaused = false
                lastMoveMs = p.timestamp
                if (fromLast < 200.0) distanceM += fromLast
                smoothedSpeed = rawV
                route = route + p.copy(elapsedMs = elapsedMs)
                checkSplits()
            }
            publish()
            return
        }

        val dtSec = (p.timestamp - last.timestamp) / 1000.0
        if (dtSec <= 0) return
        val d = RunMath.haversineM(last.lat, last.lng, p.lat, p.lng)
        val v = d / dtSec
        // "Teleporte": acima de 45 km/h (12,5 m/s) não é humano nem bicicleta comum.
        if (v > 12.5) return
        // Tremida de GPS parado: menos de 1 m ou menos de 0,3 m/s.
        if (d < 1.0 || v < 0.3) { publish(); return }

        val segStartM = distanceM
        val segStartMs = (route.last().elapsedMs ?: elapsedMs)
        distanceM += d
        smoothedSpeed = if (smoothedSpeed == 0.0) v else 0.3 * v + 0.7 * smoothedSpeed
        // velocidade máxima só depois dos primeiros 100 m (o GPS costuma pular na largada)
        if (distanceM > 100 && smoothedSpeed > maxSpeed) maxSpeed = smoothedSpeed
        route = route + p.copy(elapsedMs = elapsedMs)
        lastMoveMs = p.timestamp

        // Altimetria com histerese de 3 m para ignorar ruído do GPS.
        val alt = p.altitude
        val ref = altitudeRef
        if (alt != null) {
            if (ref == null) altitudeRef = alt
            else if (abs(alt - ref) >= 3.0) {
                if (alt > ref) elevationGain += alt - ref
                altitudeRef = alt
            }
        }

        checkSplits(segStartM, segStartMs)
        publish()
    }

    /**
     * Fecha as parciais completas. O tempo é interpolado no ponto exato em que a distância da parcial foi
     * atingida (importante em parciais curtas de 50-200 m, onde 1 s de erro pesa muito no ritmo).
     */
    private fun checkSplits(segStartM: Double = distanceM, segStartMs: Long = elapsedMs) {
        while (distanceM >= (splits.size + 1) * splitDistance.toDouble()) {
            val mark = (splits.size + 1) * splitDistance.toDouble()
            val segLen = distanceM - segStartM
            val frac = if (segLen > 0) ((mark - segStartM) / segLen).coerceIn(0.0, 1.0) else 1.0
            val atMs = segStartMs + ((elapsedMs - segStartMs) * frac).toLong()
            splits.add(((atMs - lastSplitElapsedMs) / 1000.0).let { kotlin.math.round(it).toInt() }.coerceAtLeast(1))
            lastSplitElapsedMs = atMs
        }
    }

    private fun resetInternal() {
        phase = RunPhase.Idle
        id = ""
        type = "running"
        elapsedMs = 0; lastTickMs = 0
        distanceM = 0.0; calories = 0.0; smoothedSpeed = 0.0; maxSpeed = 0.0
        gpsAccuracy = null
        route = emptyList(); splits.clear()
        lastSplitElapsedMs = 0
        splitDistance = 1000
        elevationGain = 0.0; altitudeRef = null
        autoPauseEnabled = false; autoPaused = false; lastMoveMs = 0; lastRaw = null
    }

    private fun publish() {
        val elapsedSec = elapsedMs / 1000
        _state.value = RunState(
            id = id,
            phase = phase,
            type = type,
            elapsedSec = elapsedSec,
            distanceM = distanceM,
            currentPaceSecPerKm = RunMath.paceFromSpeed(smoothedSpeed),
            averagePaceSecPerKm = RunMath.averagePace(elapsedSec, distanceM),
            calories = calories.roundToInt(),
            elevationGainM = elevationGain,
            gpsAccuracyM = gpsAccuracy,
            route = route,
            splits = splits.toList(),
            currentSpeedKmh = smoothedSpeed * 3.6,
            maxSpeedKmh = maxSpeed * 3.6,
            autoPause = autoPauseEnabled,
            autoPaused = autoPaused,
            splitDistanceM = splitDistance,
            currentSplitM = distanceM - splits.size * splitDistance.toDouble(),
            currentSplitSec = ((elapsedMs - lastSplitElapsedMs) / 1000).coerceAtLeast(0),
        )
    }

    companion object {
        /** Parado por mais de 8 s com a pausa automática ligada: pausa. */
        const val AUTO_PAUSE_AFTER_MS = 8_000L
        /** Volta a contar a partir de ~2,9 km/h. */
        const val RESUME_SPEED = 0.8
    }
}
