package com.fitcrat.app.run

import com.fitcrat.app.data.RunCheckpointStore
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RunRecoveryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val t0 = 1_000_000_000L

    private fun point(meters: Double, sec: Int) =
        RoutePoint(-3.0 + meters / 111_195.0, -38.0, t0 + sec * 1000L, accuracy = 5f, altitude = 10.0)

    private fun RunTracker.walk(from: Int, to: Int) {
        for (s in from..to) { tick(t0 + s * 1000L); onLocation(point(3.0 * s, s)) }
    }

    @Test fun `corrida interrompida volta pausada com os mesmos numeros e continua`() {
        val a = RunTracker().apply { start("running", t0); walk(0, 200) }
        val store = RunCheckpointStore(tmp.root, json)
        store.save(a.snapshot(), a.state.value.route)
        a.walk(201, 400)
        store.save(a.snapshot(), a.state.value.route) // só acrescenta os pontos novos
        val before = a.state.value

        val (snap, route) = RunCheckpointStore(tmp.root, json).load()!!
        val b = RunTracker()
        assertTrue(b.restore(snap, route))
        val after = b.state.value
        assertEquals(RunPhase.Paused, after.phase)
        assertEquals(before.id, after.id)
        assertEquals(before.route, after.route)
        assertEquals(before.splits, after.splits)
        assertEquals(before.distanceM, after.distanceM, 0.001)
        assertEquals(before.elapsedSec, after.elapsedSec)
        assertEquals(before.calories, after.calories)

        // uma hora com o app fechado não conta
        b.resume(t0 + 4_000_000L)
        b.tick(t0 + 4_010_000L)
        assertEquals(before.elapsedSec + 10, b.state.value.elapsedSec)
    }

    @Test fun `linha cortada e arquivo estragado nao derrubam o app`() {
        val a = RunTracker().apply { start("walking", t0); walk(0, 20) }
        val store = RunCheckpointStore(tmp.root, json)
        store.save(a.snapshot(), a.state.value.route)
        val file = File(tmp.root, "run_points.jsonl")
        file.writeText(file.readText().dropLast(15))
        val size = a.state.value.route.size
        assertEquals(size - 1, RunCheckpointStore(tmp.root, json).load()!!.second.size)
        File(tmp.root, "run_state.json").writeText("{")
        assertNull(RunCheckpointStore(tmp.root, json).load())
    }

    @Test fun `limpar apaga e nova corrida nao mistura pontos`() {
        val store = RunCheckpointStore(tmp.root, json)
        val a = RunTracker().apply { start("running", t0); walk(0, 50) }
        store.save(a.snapshot(), a.state.value.route)
        a.start("running", t0); a.walk(0, 10)
        store.save(a.snapshot(), a.state.value.route)
        assertEquals(a.state.value.route, store.load()!!.second)
        store.clear()
        assertNull(store.load())
        assertFalse(RunTracker().let { it.restore(it.snapshot(), emptyList()) })
    }

    @Test fun `pontas da rota ficam escondidas`() {
        val route = (0..300).map { point(10.0 * it, it * 3) }
        val r = RoutePrivacy.visibleRange(route)
        assertNotNull(r)
        assertTrue(r!!.first in 20..21 && r.last in 279..280)
        assertNull(RoutePrivacy.visibleRange(route.take(35)))
        assertNull(RoutePrivacy.visibleRange(emptyList()))
    }
}
