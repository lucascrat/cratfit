package com.fitcrat.app.monetization

import org.junit.Assert.assertEquals
import org.junit.Test

class MonetizationTest {
    /** O servidor confere a compra com sha256(userId) em hex: o app precisa gerar exatamente o mesmo. */
    @Test
    fun accountHashMatchesServerSha256Hex() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Monetization.accountHash("abc"))
        assertEquals(64, Monetization.accountHash("11111111-2222-3333-4444-555555555555").length)
    }
}
