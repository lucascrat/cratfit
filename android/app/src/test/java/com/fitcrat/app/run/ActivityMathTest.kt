package com.fitcrat.app.run

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityMathTest {

    private val metersPerDegLat = 111_195.0

    /** Rota em linha reta para o norte: um ponto a cada 10 m, `secPer10m(i)` segundos entre pontos. */
    private fun route(meters: Int, altitude: ((Int) -> Double)? = null, secPer10m: (Int) -> Double = { 3.0 }): List<RoutePoint> {
        var t = 0.0
        return (0..meters / 10).map { i ->
            if (i > 0) t += secPer10m(i)
            RoutePoint(-5.18 + i * 10 / metersPerDegLat, -40.67, 1_000_000L + (t * 1000).toLong(), altitude = altitude?.invoke(i))
        }
    }

    @Test fun splitsEveryKmPlusFinalStretch() {
        // 2,5 km: 1º km a 5:00/km, 2º km a 6:00/km, depois 500 m a 5:00/km
        val r = route(2500, secPer10m = { i -> if (i in 101..200) 3.6 else 3.0 })
        val s = ActivityMath.splits(r)
        assertEquals(3, s.size)
        assertEquals(300, s[0].sec)
        assertEquals(360, s[1].sec)
        assertEquals(500.0, s[2].meters, 1.0)
        assertEquals(150, s[2].sec)
        assertTrue(kotlin.math.abs(s[2].paceSecPerKm - 300) <= 2)
    }

    @Test fun shortFinalStretchIsDropped() {
        assertEquals(1, ActivityMath.splits(route(1030)).size)
        assertTrue(ActivityMath.splits(route(30)).isEmpty())
    }

    @Test fun splitElevationDelta() {
        // sobe 1 m a cada 10 m no primeiro km, plano depois
        val r = route(2000, altitude = { i -> if (i <= 100) i.toDouble() else 100.0 })
        val s = ActivityMath.splits(r)
        assertEquals(100.0, s[0].elevDeltaM!!, 1.0)
        assertEquals(0.0, s[1].elevDeltaM!!, 1.0)
        assertNull(ActivityMath.splits(route(1000))[0].elevDeltaM)
    }

    @Test fun paceSeriesFollowsPace() {
        val r = route(2000, secPer10m = { i -> if (i <= 100) 3.0 else 4.0 })
        val p = ActivityMath.paceSeries(r, buckets = 4)
        assertEquals(4, p.size)
        assertEquals(300.0, p.first().value, 2.0)
        assertEquals(400.0, p.last().value, 2.0)
        assertEquals(0.25, p.first().km, 0.01)
    }

    @Test fun elevationSeriesNeedsAltitude() {
        assertTrue(ActivityMath.elevationSeries(route(1000)).isEmpty())
        val e = ActivityMath.elevationSeries(route(1000, altitude = { it.toDouble() }), buckets = 2)
        assertEquals(3, e.size)
        assertEquals(50.0, e[1].value, 1.0)
    }

    @Test fun splitsMatchStopwatchTime() {
        // rota de 523 m em 66 s, mas o cronômetro marcou 74 s: a parcial deve bater com 74 s
        val r = route(520, secPer10m = { 66.0 / 52 })
        val s = ActivityMath.splits(r, totalSec = 74)
        assertEquals(1, s.size)
        assertEquals(74, s[0].sec)
        // diferença absurda é ignorada
        assertEquals(66, ActivityMath.splits(r, totalSec = 1000)[0].sec)
    }

    @Test fun paceSeriesDropsGpsSpikes() {
        // ritmo constante de 5:00/km com um pico falso no meio e o fim muito lento
        val r = route(2000, secPer10m = { i -> when (i) { in 95..100 -> 0.5; in 195..200 -> 20.0; else -> 3.0 } })
        val p = ActivityMath.paceSeries(r, buckets = 20)
        val fastest = p.minOf { it.value }
        val slowest = p.maxOf { it.value }
        assertTrue("mais rápido $fastest", fastest > 250)
        assertTrue("mais lento $slowest", slowest < 700)
    }

    @Test fun rankLabels() {
        assertEquals("RP", ActivityMath.rankLabel(1))
        assertEquals("2º", ActivityMath.rankLabel(2))
    }
}
