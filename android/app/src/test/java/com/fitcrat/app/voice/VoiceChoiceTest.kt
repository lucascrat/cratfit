package com.fitcrat.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceChoiceTest {
    private fun v(name: String, q: Int, net: Boolean = false, installed: Boolean = true, lang: String = "por", country: String = "BRA") =
        VoiceInfo(name, lang, country, q, net, installed)

    @Test fun escolheAMaisNaturalEmPortuguesDoBrasil() {
        val all = listOf(
            v("en-us-x-1", 500, lang = "eng", country = "USA"),
            v("pt-pt-x-1", 500, country = "PRT"),
            v("pt-br-x-local", 400),
            v("pt-br-x-network", 500, net = true),
            v("pt-br-x-faltando", 500, installed = false),
        )
        assertEquals("pt-br-x-network", VoiceChoice.pick(all, null)?.name)
        assertEquals(listOf("pt-br-x-network", "pt-br-x-local"), VoiceChoice.ranked(all).map { it.name })
    }

    @Test fun mesmaQualidadePrefereOffline() {
        val all = listOf(v("b-network", 400, net = true), v("a-local", 400))
        assertEquals("a-local", VoiceChoice.pick(all, null)?.name)
    }

    @Test fun respeitaAVozSalvaSeAindaExistir() {
        val all = listOf(v("boa", 500), v("salva", 300))
        assertEquals("salva", VoiceChoice.pick(all, "salva")?.name)
        assertEquals("boa", VoiceChoice.pick(all, "sumiu")?.name)
        assertNull(VoiceChoice.pick(listOf(v("x", 500, lang = "eng", country = "USA")), null))
    }

    @Test fun rotuloAmigavel() {
        assertEquals("Voz 1 • muito natural • online", VoiceChoice.label(v("x", 500, net = true), 0))
        assertEquals("Voz 3 • padrão • offline", VoiceChoice.label(v("x", 300), 2))
    }
}
