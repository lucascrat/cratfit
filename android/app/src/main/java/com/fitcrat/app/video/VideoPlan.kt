package com.fitcrat.app.video

import com.fitcrat.app.run.RoutePoint
import com.fitcrat.app.run.RunMath

/** Dados da atividade usados no vídeo. */
data class VideoInput(
    val type: String,
    val title: String,
    val distanceM: Double,
    val elapsedSec: Long,
    val averagePaceSecPerKm: Int?,
    val calories: Int,
    val elevationGainM: Double,
    val splits: List<Int>,
    val splitDistanceM: Int,
    val route: List<RoutePoint>,
    /** Ex.: "11 de dez." (aparece na abertura do vídeo). */
    val dateLabel: String? = null,
)

/**
 * Linha do tempo do vídeo e posição do "corredor" ao longo da rota.
 * Puro (sem Android), para ser testado.
 */
class VideoPlan(val input: VideoInput, val fps: Int = 30) {

    /** Distância acumulada em cada ponto da rota. */
    val cum: DoubleArray = DoubleArray(input.route.size).also { c ->
        for (k in 1 until input.route.size) {
            val a = input.route[k - 1]; val b = input.route[k]
            c[k] = c[k - 1] + RunMath.haversineM(a.lat, a.lng, b.lat, b.lng)
        }
    }
    val totalM: Double = cum.lastOrNull() ?: 0.0

    // Duração das partes (s): abertura, rota animada (cresce com o número de parciais), pausa e resumo final.
    val introSec = 1.5
    val animSec = (8.0 + 0.5 * input.splits.size).coerceIn(8.0, 16.0)
    val holdSec = 0.6
    val outroSec = 4.0
    val totalFrames: Int = ((introSec + animSec + holdSec + outroSec) * fps).toInt()

    enum class Phase { Intro, Anim, Hold, Outro }

    fun phaseAt(frame: Int): Pair<Phase, Double> {
        val t = frame.toDouble() / fps
        return when {
            t < introSec -> Phase.Intro to t / introSec
            t < introSec + animSec -> Phase.Anim to (t - introSec) / animSec
            t < introSec + animSec + holdSec -> Phase.Hold to (t - introSec - animSec) / holdSec
            else -> Phase.Outro to ((t - introSec - animSec - holdSec) / outroSec).coerceAtMost(1.0)
        }
    }

    /** Fração da rota percorrida no quadro (0 a 1), com aceleração suave no começo e no fim. */
    fun routeProgress(frame: Int): Double {
        val (phase, p) = phaseAt(frame)
        return when (phase) {
            Phase.Intro -> 0.0
            Phase.Anim -> ease(p)
            Phase.Hold, Phase.Outro -> 1.0
        }
    }

    /** Índice do segmento e fração dentro dele para uma distância percorrida. */
    fun locate(distM: Double): Pair<Int, Double> {
        if (input.route.size < 2) return 0 to 0.0
        val d = distM.coerceIn(0.0, totalM)
        var lo = 0; var hi = cum.size - 1
        while (lo < hi - 1) {
            val mid = (lo + hi) / 2
            if (cum[mid] <= d) lo = mid else hi = mid
        }
        val seg = cum[hi] - cum[lo]
        val f = if (seg > 0) (d - cum[lo]) / seg else 0.0
        return lo to f
    }

    /** Tempo em movimento (s) quando o corredor passou pela distância. */
    fun timeAt(distM: Double): Double {
        if (input.route.size < 2) return 0.0
        val (i, f) = locate(distM)
        val j = (i + 1).coerceAtMost(input.route.lastIndex)
        fun t(k: Int) = (input.route[k].elapsedMs ?: (input.route[k].timestamp - input.route[0].timestamp)) / 1000.0
        // o tempo do GPS cobre a rota; escala para bater com o cronômetro oficial
        val raw = t(i) + f * (t(j) - t(i))
        val end = t(input.route.lastIndex)
        return if (end > 0) raw / end * input.elapsedSec else raw
    }

    /**
     * Parciais concluídas até a distância. As parciais vêm do cronômetro; a distância usada é a do GPS
     * normalizada, para a última parcial cair no fim da rota mesmo com pequenas diferenças.
     */
    fun splitsDone(distM: Double): Int {
        if (input.splits.isEmpty() || totalM <= 0) return 0
        val scale = totalM / input.distanceM.coerceAtLeast(1.0)
        val mark = input.splitDistanceM * scale
        return (distM / mark + 1e-6).toInt().coerceIn(0, input.splits.size)
    }

    /** Distância (na rota do GPS) onde cada parcial termina, para desenhar os marcadores. */
    fun splitMarks(): List<Double> {
        val scale = totalM / input.distanceM.coerceAtLeast(1.0)
        return (1..input.splits.size).map { it * input.splitDistanceM * scale }.filter { it <= totalM + 1 }
    }

    companion object {
        fun ease(x: Double): Double = if (x < 0.5) 2 * x * x else 1 - Math.pow(-2 * x + 2, 2.0) / 2
    }
}
