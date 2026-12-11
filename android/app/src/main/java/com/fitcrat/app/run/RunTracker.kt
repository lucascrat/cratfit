package com.fitcrat.app.run

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

enum class RunPhase { Idle, Running, Paused, Review }

data class RunState(
    val phase: RunPhase = RunPhase.Idle,
    val type: String = "running",
    val elapsedSec: Long = 0,
    val distanceM: Double = 0.0,
    val currentPaceSecPerKm: Int? = null,
    val averagePaceSecPerKm: Int? = null,
    val calories: Int = 0,
    val elevationGainM: Double = 0.0,
    val gpsAccuracyM: Float? = null,
    val route: List<RoutePoint> = emptyList(),
    /** Segundos gastos em cada km completo. */
    val splits: List<Int> = emptyList(),
) {
    val isActive get() = phase == RunPhase.Running || phase == RunPhase.Paused
}

/**
 * Estado e regras de uma atividade em andamento. Vive no AppContainer (escopo do processo),
 * então sobrevive à troca de telas; o RunTrackingService alimenta com localizações e ticks.
 * Chamado sempre na main thread.
 */
class RunTracker {
    private val _state = MutableStateFlow(RunState())
    val state: StateFlow<RunState> = _state.asStateFlow()

    private var type = "running"
    private var phase = RunPhase.Idle
    private var elapsedMs = 0L
    private var lastTickMs = 0L
    private var distanceM = 0.0
    private var calories = 0.0
    private var smoothedSpeed = 0.0 // m/s
    private var gpsAccuracy: Float? = null
    private var route: List<RoutePoint> = emptyList()
    private val splits = ArrayList<Int>()
    private var lastSplitElapsedSec = 0L
    private var elevationGain = 0.0
    private var altitudeRef: Double? = null

    // TODO: usar peso/altura/idade/sexo do perfil quando a tela de perfil existir.
    private val bmr = RunMath.bmr(weightKg = 70.0, heightCm = 175.0, age = 30, male = true)

    fun start(activityType: String, nowMs: Long = System.currentTimeMillis()) {
        resetInternal()
        type = activityType
        phase = RunPhase.Running
        lastTickMs = nowMs
        publish()
    }

    fun pause(nowMs: Long = System.currentTimeMillis()) {
        if (phase != RunPhase.Running) return
        tick(nowMs)
        phase = RunPhase.Paused
        publish()
    }

    fun resume(nowMs: Long = System.currentTimeMillis()) {
        if (phase != RunPhase.Paused) return
        lastTickMs = nowMs
        phase = RunPhase.Running
        publish()
    }

    /** Encerra a gravação e vai para a revisão (salvar / descartar). */
    fun finish(nowMs: Long = System.currentTimeMillis()) {
        if (!_state.value.isActive) return
        tick(nowMs)
        phase = RunPhase.Review
        publish()
    }

    /** Descarta tudo e volta ao início. */
    fun reset() {
        resetInternal()
        publish()
    }

    /** Chamado 1x por segundo pelo serviço. */
    fun tick(nowMs: Long = System.currentTimeMillis()) {
        if (phase == RunPhase.Running) {
            val dtMs = (nowMs - lastTickMs).coerceAtLeast(0)
            elapsedMs += dtMs
            // Quem está parado deixa a velocidade suavizada cair (o ponto só entra quando há movimento).
            val lastPoint = route.lastOrNull()
            if (lastPoint != null && nowMs - lastPoint.timestamp > 5_000) smoothedSpeed *= 0.7
            if (smoothedSpeed < 0.1) smoothedSpeed = 0.0
            val mets = RunMath.mets(smoothedSpeed * 3.6, type)
            calories += bmr / 24.0 * mets * (dtMs / 3_600_000.0)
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

        // Primeiro ponto: mais tolerante (até 80 m).
        val last = route.lastOrNull()
        if (last == null) {
            if (acc <= 80f) {
                route = listOf(p)
                altitudeRef = p.altitude
            }
            publish()
            return
        }

        // Sinal ruim (> 50 m) é descartado.
        if (acc > 50f) { publish(); return }

        val dtSec = (p.timestamp - last.timestamp) / 1000.0
        if (dtSec <= 0) return
        val d = RunMath.haversineM(last.lat, last.lng, p.lat, p.lng)
        val v = d / dtSec
        // "Teleporte": acima de 45 km/h (12,5 m/s) não é humano nem bicicleta comum.
        if (v > 12.5) return
        // Tremida de GPS parado: menos de 1 m ou menos de 0,3 m/s.
        if (d < 1.0 || v < 0.3) { publish(); return }

        distanceM += d
        smoothedSpeed = if (smoothedSpeed == 0.0) v else 0.3 * v + 0.7 * smoothedSpeed
        route = route + p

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

        // Parcial a cada km completo.
        val elapsedSec = elapsedMs / 1000
        while (distanceM >= (splits.size + 1) * 1000.0) {
            splits.add((elapsedSec - lastSplitElapsedSec).toInt().coerceAtLeast(1))
            lastSplitElapsedSec = elapsedSec
        }
        publish()
    }

    private fun resetInternal() {
        phase = RunPhase.Idle
        type = "running"
        elapsedMs = 0; lastTickMs = 0
        distanceM = 0.0; calories = 0.0; smoothedSpeed = 0.0
        gpsAccuracy = null
        route = emptyList(); splits.clear()
        lastSplitElapsedSec = 0
        elevationGain = 0.0; altitudeRef = null
    }

    private fun publish() {
        val elapsedSec = elapsedMs / 1000
        _state.value = RunState(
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
        )
    }
}
