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

    @Test fun `pausa automatica para o relogio e volta ao andar`() {
        val tr = RunTracker()
        tr.start("running", t0, autoPause = true)
        tr.walk(60)
        val moving = tr.state.value
        // parado 30 s no mesmo lugar
        for (s in 61..90) { tr.tick(t0 + s * 1000L); tr.onLocation(point(3.0 * 60, s)) }
        val stopped = tr.state.value
        assertTrue("deveria estar em pausa automatica", stopped.autoPaused)
        assertTrue("tempo parado contou: ${stopped.elapsedSec - moving.elapsedSec}s", stopped.elapsedSec - moving.elapsedSec <= 9)
        // volta a andar
        for (s in 91..120) { tr.tick(t0 + s * 1000L); tr.onLocation(point(180.0 + 3.0 * (s - 90), s)) }
        val again = tr.state.value
        assertTrue(!again.autoPaused)
        assertEquals(270.0, again.distanceM, 15.0)
        assertTrue("tempo voltou a correr", again.elapsedSec > stopped.elapsedSec + 20)
    }

    @Test fun `sem pausa automatica o tempo parado conta`() {
        val tr = RunTracker()
        tr.start("running", t0)
        tr.walk(10)
        for (s in 11..40) { tr.tick(t0 + s * 1000L); tr.onLocation(point(30.0, s)) }
        assertEquals(40L, tr.state.value.elapsedSec)
        assertTrue(!tr.state.value.autoPaused)
    }

    @Test fun `velocidade maxima e km atual`() {
        val tr = RunTracker()
        tr.start("running", t0)
        tr.walk(400)
        val s = tr.state.value
        assertEquals(10.8, s.maxSpeedKmh, 0.6) // 3 m/s
        assertEquals(200.0, s.currentSplitM, 25.0)
        assertTrue(s.route.last().elapsedMs != null)
    }

    @Test fun `parciais de 200 m para treino de tiro`() {
        val tr = RunTracker()
        tr.start("running", t0, splitDistanceM = 200)
        tr.walk(420) // 3 m/s: 200 m a cada ~66,7 s; 1260 m
        val s = tr.state.value
        assertEquals(200, s.splitDistanceM)
        assertEquals(6, s.splits.size)
        s.splits.forEach { assertEquals(67.0, it.toDouble(), 1.5) }
        assertEquals(60.0, s.currentSplitM, 25.0)
    }

    @Test fun `parcial interpolada no ponto exato`() {
        val tr = RunTracker()
        tr.start("running", t0, splitDistanceM = 50)
        // 10 m/s não, 4 m/s: 50 m em 12,5 s; com 1 ponto por segundo o tempo vem interpolado
        for (s in 0..30) { tr.tick(t0 + s * 1000L); tr.onLocation(point(4.0 * s, s)) }
        val splits = tr.state.value.splits
        assertEquals(2, splits.size)
        assertTrue("parcial 1 = ${splits[0]}", splits[0] in 12..13)
        assertTrue("parcial 2 = ${splits[1]}", splits[1] in 12..13)
    }

    @Test fun `distancia de parcial fica entre 50 m e 1 km`() {
        assertEquals(50, RunMath.clampSplit(10))
        assertEquals(1000, RunMath.clampSplit(5000))
        assertEquals(250, RunMath.clampSplit(240))
        assertEquals("200 m", RunMath.formatSplitDistance(200))
        assertEquals("1 km", RunMath.formatSplitDistance(1000))
        assertEquals(210, RunMath.splitPace(42, 200)) // 42 s em 200 m = 3:30/km
    }

    @Test fun `voz da parcial curta`() {
        val s = RunState(splits = listOf(42), splitDistanceM = 200)
        assertEquals("Parcial 1, 200 metros: 42 segundos. Ritmo 3 e 30 por quilômetro.", VoiceCues.split(s))
    }

    @Test fun `formatacao`() {
        assertEquals("05:07", RunMath.formatDuration(307))
        assertEquals("1:02:03", RunMath.formatDuration(3723))
        assertEquals("5:30", RunMath.formatPace(330))
        assertEquals("--:--", RunMath.formatPace(null))
    }
}
