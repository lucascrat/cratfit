package com.fitcrat.app.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MealSpeechTest {
    @Test fun listaOsAlimentosESomaArredondada() {
        val s = MealSpeech.summary(listOf("Arroz branco" to 210, "Feijão" to 140, "Frango grelhado" to 273))
        assertEquals("Prontinho! Encontrei arroz branco, feijão e frango grelhado. Dá cerca de 620 calorias. Confere as porções e é só adicionar.", s)
    }

    @Test fun muitosItensResume() {
        val s = MealSpeech.summary(listOf("a" to 10, "b" to 10, "c" to 10, "d" to 10, "e" to 10))
        assertTrue(s, s.contains("a, b, c e mais 2 itens"))
    }

    @Test fun vazioPedeOutraFoto() {
        assertTrue(MealSpeech.summary(emptyList()).contains("não consegui"))
        assertEquals(95, MealSpeech.roundNice(95))
        assertEquals(1290, MealSpeech.roundNice(1287))
    }
}
