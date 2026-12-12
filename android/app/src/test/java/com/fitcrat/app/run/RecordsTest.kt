package com.fitcrat.app.run

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {

    private val t0 = 1_000_000_000L
    private val metersPerDegLat = 111_195.0

    /** Rota em linha reta: (metros, segundos em movimento). */
    private fun route(vararg pts: Pair<Double, Int>) = pts.map { (m, s) ->
        RoutePoint(lat = -3.0 + m / metersPerDegLat, lng = -38.0, timestamp = t0 + s * 1000L, elapsedMs = s * 1000L)
    }

    @Test fun `melhor esforco acha o trecho mais rapido`() {
        // 0-1000 m em 300 s (5:00/km), 1000-2000 m em 240 s (4:00/km)
        val r = route(0.0 to 0, 500.0 to 150, 1000.0 to 300, 1500.0 to 420, 2000.0 to 540)
        val best = RunMath.bestEffortSec(r, 1000.0)!!
        assertEquals(240.0, best.toDouble(), 3.0)
        assertNull(RunMath.bestEffortSec(r, 5000.0))
    }

    @Test fun `melhor esforco ignora tempo de pausa`() {
        // o relógio de parede anda 10 min na pausa, mas elapsedMs não
        val r = listOf(
            RoutePoint(-3.0, -38.0, t0, elapsedMs = 0),
            RoutePoint(-3.0 + 500 / metersPerDegLat, -38.0, t0 + 150_000, elapsedMs = 150_000),
            RoutePoint(-3.0 + 1000 / metersPerDegLat, -38.0, t0 + 900_000, elapsedMs = 300_000),
        )
        assertEquals(300.0, RunMath.bestEffortSec(r, 1000.0)!!.toDouble(), 3.0)
    }

    @Test fun `primeira atividade nao comemora mas grava`() {
        val a = ActivitySummary("running", 5200.0, 1560, 20.0, mapOf(Effort.K1 to 290, Effort.K5 to 1500))
        val (rec, broken) = RecordsMath.merge(TypeRecords(), a)
        assertTrue(broken.isEmpty())
        assertEquals(290, rec.efforts["K1"])
        assertEquals(5200.0, rec.longestM, 0.01)
    }

    @Test fun `segunda atividade mais rapida quebra recorde`() {
        val first = RecordsMath.merge(TypeRecords(), ActivitySummary("running", 5200.0, 1560, 0.0, mapOf(Effort.K1 to 290))).first
        val (rec, broken) = RecordsMath.merge(first, ActivitySummary("running", 3000.0, 800, 0.0, mapOf(Effort.K1 to 260)))
        assertEquals(260, rec.efforts["K1"])
        assertTrue(broken.any { it.label == "Melhor 1 km" })
        assertFalse(broken.any { it.label == "Maior distância" })
        assertEquals(5200.0, rec.longestM, 0.01)
    }

    @Test fun `ciclismo nao tem esforcos de corrida`() {
        assertTrue(RecordsMath.effortsFor("cycling").isEmpty())
        assertEquals(Effort.entries.size, RecordsMath.effortsFor("running").size)
    }
}
