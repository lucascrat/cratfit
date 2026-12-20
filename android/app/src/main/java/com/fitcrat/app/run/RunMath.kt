package com.fitcrat.app.run

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Ponto da rota gravado pelo GPS. */
@kotlinx.serialization.Serializable
data class RoutePoint(
    val lat: Double,
    val lng: Double,
    val timestamp: Long,
    val speed: Double? = null,
    val altitude: Double? = null,
    val accuracy: Float? = null,
    /** Tempo em movimento (ms) quando o ponto entrou na rota; ignora pausas. */
    val elapsedMs: Long? = null,
)

/** Cálculos portados de app/src/utils/fitnessUtils.js e app/src/store/activityStore.js. */
object RunMath {

    /** Distância entre dois pontos, em metros. */
    fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    fun formatDuration(totalSec: Long): String {
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    /** Pace em segundos por km -> "m:ss". Null = parado / sem dados. */
    fun formatPace(secPerKm: Int?): String =
        if (secPerKm == null) "--:--" else "%d:%02d".format(secPerKm / 60, secPerKm % 60)

    /** Parado abaixo de 0,5 m/s (1,8 km/h). Mais de 60 min/km também é tratado como parado. */
    fun paceFromSpeed(speedMs: Double): Int? {
        if (speedMs < 0.5) return null
        val kmh = speedMs * 3.6
        if (kmh < 1.0) return null
        val pace = (3600 / kmh).toInt()
        return if (pace > 3600) null else pace
    }

    fun averagePace(elapsedSec: Long, distanceM: Double): Int? {
        if (distanceM <= 1.0) return null
        val pace = elapsedSec / (distanceM / 1000.0)
        return if (pace > 3600) null else pace.toInt()
    }

    /** METs por velocidade (km/h). */
    fun mets(speedKmh: Double, type: String): Double {
        if (type == "cycling") {
            return when {
                speedKmh < 16 -> 4.0
                speedKmh < 20 -> 6.0
                speedKmh < 24 -> 8.0
                speedKmh < 30 -> 10.0
                else -> 12.0
            }
        }
        return when {
            speedKmh < 1 -> 1.0
            speedKmh < 4 -> 2.5
            speedKmh < 6 -> 3.5
            speedKmh < 8 -> 6.0
            speedKmh < 10 -> 9.0
            speedKmh < 12 -> 10.5
            speedKmh < 14 -> 11.8
            speedKmh < 16 -> 12.8
            else -> 14.5
        }
    }

    /** Taxa metabólica basal (Harris-Benedict). */
    fun bmr(weightKg: Double, heightCm: Double, age: Int, male: Boolean): Double =
        if (male) 66 + 13.7 * weightKg + 5.0 * heightCm - 6.8 * age
        else 655 + 9.6 * weightKg + 1.8 * heightCm - 4.7 * age

    /**
     * Melhor tempo (s) para cobrir `meters` dentro da rota, em qualquer trecho (como os "melhores esforços" do Strava).
     * Usa o tempo em movimento de cada ponto, então pausas não contam. Null se a rota for mais curta.
     */
    fun bestEffortSec(route: List<RoutePoint>, meters: Double): Int? {
        if (route.size < 2) return null
        val cum = DoubleArray(route.size)
        for (k in 1 until route.size) {
            val a = route[k - 1]; val b = route[k]
            cum[k] = cum[k - 1] + haversineM(a.lat, a.lng, b.lat, b.lng)
        }
        val target = meters - 0.5 // tolerância de arredondamento do haversine
        if (cum.last() < target) return null
        fun t(k: Int) = (route[k].elapsedMs ?: (route[k].timestamp - route[0].timestamp)) / 1000.0
        var best = Double.MAX_VALUE
        var j = 0
        for (i in route.indices) {
            if (j < i) j = i
            while (j < route.lastIndex && cum[j] - cum[i] < target) j++
            val covered = cum[j] - cum[i]
            if (covered < target) break
            // interpola dentro do último segmento para não superestimar o trecho
            val prev = cum[j - 1] - cum[i]
            val frac = if (covered - prev > 0) ((meters - prev) / (covered - prev)).coerceIn(0.0, 1.0) else 1.0
            val sec = (t(j - 1) - t(i)) + frac * (t(j) - t(j - 1))
            if (sec > 0 && sec < best) best = sec
        }
        return if (best == Double.MAX_VALUE) null else best.toInt()
    }

    fun formatSpeedKmh(kmh: Double): String = "%.1f".format(com.fitcrat.app.i18n.I18n.locale, kmh)

    /** Parciais de 50 m a 1 km, em passos de 50 m. */
    const val SPLIT_MIN = 50
    const val SPLIT_MAX = 1000
    const val SPLIT_STEP = 50

    fun clampSplit(m: Int): Int = ((m.coerceIn(SPLIT_MIN, SPLIT_MAX) + SPLIT_STEP / 2) / SPLIT_STEP) * SPLIT_STEP

    /** "200 m", "1 km", "1,5 km" (1 km é o máximo hoje, mas o texto aceita mais). */
    fun formatSplitDistance(m: Int): String = when {
        m < 1000 -> "$m m"
        m % 1000 == 0 -> "${m / 1000} km"
        else -> "%.1f km".format(com.fitcrat.app.i18n.I18n.locale, m / 1000.0)
    }

    /** Ritmo (s/km) de uma parcial de `splitM` metros feita em `sec` segundos. */
    fun splitPace(sec: Int, splitM: Int): Int = (sec * 1000.0 / splitM).toInt()

    /** Velocidade (km/h) de uma parcial. */
    fun splitSpeedKmh(sec: Int, splitM: Int): Double = if (sec > 0) splitM / sec.toDouble() * 3.6 else 0.0

    /** Tempo curto de parcial: "45,3 s" abaixo de 1 min, senão "1:05". */
    fun formatSplitTime(sec: Int): String = if (sec < 60) "$sec s" else formatPace(sec)
}