package com.fitcrat.app.run

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunTrackerTest {

    private val t0 = 1_000_000_000L
    private val metersPerDegLat = 111_195.0

    /** Ponto `meters` ao norte da origem, `sec` segundos após o início. */
    private fun point(meters: Double, sec: Int, accuracy: Float = 5f) = RoutePoint(
        lat = -3.0 + meters / metersPerDegLat, lng = -38.0,
        timestamp = t0 + sec * 1000L, accuracy = accuracy,
    )

    /** Anda a 3 m/s (pace ~5:33) por `seconds`, com 1 ponto e 1 tick por segundo. */
    private fun RunTracker.walk(seconds: Int, from: Int = 0) {
        for (s in from..from + seconds) {
            tick(t0 + s * 1000L)
            onLocation(point(3.0 * s, s))
        }
    }

    @Test fun `distancia e parcial por km`() {
        val tr = RunTracker()
        tr.start("running", t0)
        tr.walk(400)
        val s = tr.state.value
        assertEquals(1200.0, s.distanceM, 25.0)
        assertEquals(1, s.splits.size)
        assertEquals(333.0, s.splits[0].toDouble(), 5.0)
        assertEquals(400L, s.elapsedSec)
        val pace = s.averagePaceSecPerKm!!
        assertTrue("pace medio ~5:33, veio $pace", pace in 325..340)
    }

    @Test fun `ponto com precisao ruim e descartado`() {
        val tr = RunTracker()
        tr.start("running", t0)
        tr.walk(20)
        val before = tr.state.value.distanceM
        tr.onLocation(point(3.0 * 21, 21, accuracy = 80f))
        assertEquals(before, tr.state.value.distanceM, 0.001)
    }

    @Test fun `salto impossivel de GPS e ignorado`() {
        val tr = RunTracker()
        tr.start("running", t0)
        tr.walk(20)
        val before = tr.state.value.distanceM
        tr.onLocation(point(3.0 * 20 + 1000.0, 21)) // 1 km em 1 s
        assertEquals(before, tr.state.value.distanceM, 0.001)
    }

    @Test fun `parado nao acumula distancia`() {
        val tr = RunTracker()
        tr.start("running", t0)
        for (s in 0..30) {
            tr.tick(t0 + s * 1000L)
            tr.onLocation(point(0.0, s)) // mesmo lugar
        }
        assertEquals(0.0, tr.state.value.distanceM, 0.001)
        assertNull(tr.state.value.currentPaceSecPerKm)
    }

    @Test fun `pausa congela tempo e distancia`() {
        val tr = RunTracker()
        tr.start("running", t0)
        tr.walk(60)
        tr.pause(t0 + 60_000L)
        val atPause = tr.state.value
        // 30 s pausado, ainda chegam pontos
        for (s in 61..90) { tr.tick(t0 + s * 1000L); tr.onLocation(point(3.0 * s, s)) }
        assertEquals(atPause.elapsedSec, tr.state.value.elapsedSec)
        assertEquals(atPause.distanceM, tr.state.value.distanceM, 0.001)
        tr.resume(t0 + 90_000L)
        tr.tick(t0 + 100_000L)
        assertEquals(atPause.elapsedSec + 10, tr.state.value.elapsedSec)
    }

    @Test fun `finalizar vai para revisao e reset volta ao inicio`() {
        val tr = RunTracker()
        tr.start("cycling", t0)
        tr.walk(30)
        tr.finish(t0 + 30_000L)
        assertEquals(RunPhase.Review, tr.state.value.phase)
        assertEquals("cycling", tr.state.value.type)
        tr.reset()
        assertEquals(RunState(), tr.state.value)
    }

    @Test fun `calorias crescem com o esforco`() {
        val tr = RunTracker()
        tr.start("running", t0)
        tr.walk(600)
        assertTrue("calorias ${tr.state.value.calories}", tr.state.value.calories in 40..250)
    }

    @Test fun `formatacao`() {
        assertEquals("05:07", RunMath.formatDuration(307))
        assertEquals("1:02:03", RunMath.formatDuration(3723))
        assertEquals("5:30", RunMath.formatPace(330))
        assertEquals("--:--", RunMath.formatPace(null))
    }
}
