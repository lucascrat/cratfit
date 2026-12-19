package com.fitcrat.app.monetization

import org.junit.Assert.assertEquals
import org.junit.Test

class MonetizationTest {
    private val min = 60_000L

    @Test
    fun adsWaitForWarmupGapAndDailyLimit() {
        val opened = 1_000_000_000L
        assertEquals(false, AdPacing.canInterrupt(opened + min, opened, 0, 0))
        assertEquals(true, AdPacing.canInterrupt(opened + 2 * min, opened, 0, 0))
        assertEquals(false, AdPacing.canInterrupt(opened + 10 * min, opened, opened + 7 * min, 1))
        assertEquals(true, AdPacing.canInterrupt(opened + 11 * min, opened, opened + 7 * min, 1))
        assertEquals(false, AdPacing.canInterrupt(opened + 60 * min, opened, 0, AdPacing.MAX_PER_DAY))
        // relógio voltou: não trava
        assertEquals(true, AdPacing.canInterrupt(opened + 5 * min, opened, opened + 999 * min, 1))
    }

    @Test
    fun nativeAdAfterThirdItemThenEveryEight() {
        assertEquals(listOf(2, 10, 18), (0..20).filter { AdPacing.nativeSlotAfter(it) != null })
        assertEquals(listOf(0, 1, 2), listOf(2, 10, 18).map { AdPacing.nativeSlotAfter(it) })
    }

    /** O servidor confere a compra com sha256(userId) em hex: o app precisa gerar exatamente o mesmo. */
    @Test
    fun accountHashMatchesServerSha256Hex() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Monetization.accountHash("abc"))
        assertEquals(64, Monetization.accountHash("11111111-2222-3333-4444-555555555555").length)
    }
}
