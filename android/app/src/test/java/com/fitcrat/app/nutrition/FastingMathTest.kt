package com.fitcrat.app.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class FastingMathTest {
    private val h = 3_600_000L

    @Test fun stageBoundaries() {
        assertEquals("Digestão ativa", FastingMath.stageFor(0).title)
        assertEquals("Digestão ativa", FastingMath.stageFor(4 * h - 1).title)
        assertEquals("Queda da insulina", FastingMath.stageFor(4 * h).title)
        assertEquals("Queima de gordura", FastingMath.stageFor(16 * h).title)
        assertEquals("Estado avançado", FastingMath.stageFor(200 * h).title)
    }

    @Test fun goalAndEndFollowPlan() {
        assertEquals(16 * h, FastingMath.goalMillis("16:8"))
        assertEquals(1000 + 20 * h, FastingMath.endOf(1000, "20:4"))
        assertEquals(16 * h, FastingMath.goalMillis("desconhecido")) // cai no clássico
    }

    @Test fun progressIsClamped() {
        assertEquals(0.5f, FastingMath.progress(8 * h, "16:8"), 0.001f)
        assertEquals(1f, FastingMath.progress(40 * h, "16:8"), 0f)
        assertEquals(0f, FastingMath.progress(-5, "16:8"), 0f)
    }

    @Test fun completionNeedsFullPlan() {
        assertEquals(true, FastingMath.isComplete(0, 16 * h, "16:8"))
        assertEquals(false, FastingMath.isComplete(0, 16 * h - 1, "16:8"))
    }

    @Test fun formatting() {
        assertEquals("01:01:05", FastingMath.clock(h + 65_000))
        assertEquals("00:00:00", FastingMath.clock(-10))
        assertEquals("16h 30min", FastingMath.duration(16 * h + 30 * 60_000))
        assertEquals("45min", FastingMath.duration(45 * 60_000))
    }
}
