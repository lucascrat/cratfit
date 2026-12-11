package com.fitcrat.app.run

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Ponto da rota gravado pelo GPS. */
data class RoutePoint(
    val lat: Double,
    val lng: Double,
    val timestamp: Long,
    val speed: Double? = null,
    val altitude: Double? = null,
    val accuracy: Float? = null,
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
}
