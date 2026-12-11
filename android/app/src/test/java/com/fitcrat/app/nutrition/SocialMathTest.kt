package com.fitcrat.app.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class SocialMathTest {
    private val now = Instant.parse("2026-12-11T12:00:00Z")

    @Test fun relativeTimes() {
        assertEquals("agora", SocialMath.ago("2026-12-11T11:59:40Z", now))
        assertEquals("há 5 min", SocialMath.ago("2026-12-11T11:55:00Z", now))
        assertEquals("há 3 h", SocialMath.ago("2026-12-11T09:00:00Z", now))
        assertEquals("há 2 d", SocialMath.ago("2026-12-09T12:00:00Z", now))
        assertEquals("01/10/2026", SocialMath.ago("2026-10-01T12:00:00Z", now, ZoneId.of("UTC")))
        assertEquals("", SocialMath.ago(null, now))
        assertEquals("", SocialMath.ago("lixo", now))
    }

    @Test fun eventDateUsesDeviceZone() {
        assertEquals("11/12 às 09:00", SocialMath.eventWhen("2026-12-11T12:00:00Z", ZoneId.of("America/Sao_Paulo")))
        assertEquals("Data a definir", SocialMath.eventWhen(null))
    }

    @Test fun spots() {
        assertEquals(3, SocialMath.spotsLeft(10, 7)); assertEquals(0, SocialMath.spotsLeft(10, 12)); assertEquals(null, SocialMath.spotsLeft(null, 4))
    }
}
