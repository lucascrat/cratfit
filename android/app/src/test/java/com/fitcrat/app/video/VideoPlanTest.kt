package com.fitcrat.app.video

import com.fitcrat.app.run.RoutePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPlanTest {

    private val metersPerDegLat = 111_195.0

    /** 1000 m em linha reta, 1 ponto a cada 10 m, 3 s por ponto (300 s no total). */
    private fun input(splitM: Int = 200, splits: List<Int> = List(5) { 60 }) = VideoInput(
        type = "running", title = "Teste", distanceM = 1000.0, elapsedSec = 300, averagePaceSecPerKm = 300,
        calories = 50, elevationGainM = 0.0, splits = splits, splitDistanceM = splitM,
        route = (0..100).map { RoutePoint(-3.0 + it * 10 / metersPerDegLat, -38.0, it * 3000L, elapsedMs = it * 3000L) },
    )

    @Test fun `linha do tempo tem abertura, rota e resumo`() {
        val p = VideoPlan(input())
        assertEquals(0.0, p.routeProgress(0), 0.0)
        assertEquals(1.0, p.routeProgress(p.totalFrames - 1), 0.0)
        val mid = ((p.introSec + p.animSec / 2) * p.fps).toInt()
        assertEquals(0.5, p.routeProgress(mid), 0.05)
        assertTrue(p.totalFrames / p.fps in 14..22)
    }

    @Test fun `tempo e parciais acompanham a distancia`() {
        val p = VideoPlan(input())
        assertEquals(1000.0, p.totalM, 2.0)
        assertEquals(150.0, p.timeAt(500.0), 2.0)
        assertEquals(0, p.splitsDone(150.0))
        assertEquals(2, p.splitsDone(450.0))
        assertEquals(5, p.splitsDone(1000.0))
        assertEquals(5, p.splitMarks().size)
    }

    @Test fun `localiza o segmento certo`() {
        val p = VideoPlan(input())
        val (i, f) = p.locate(255.0)
        assertEquals(25, i)
        assertEquals(0.5, f, 0.05)
    }
}
