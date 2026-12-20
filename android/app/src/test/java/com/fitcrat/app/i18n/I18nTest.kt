package com.fitcrat.app.i18n

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class I18nTest {
    private val pt = Locale("pt", "BR")

    @After fun reset() = I18n.use(pt, emptyMap())

    @Test fun portugueseIsTheKey() {
        assertEquals("Faltam 3 km", tr("Faltam {0}", "3 km"))
        assertEquals("Ritmo", tr("Ritmo##treino"))
    }

    @Test fun translatesReordersAndFallsBack() {
        I18n.use(Locale.US, mapOf("{0} {1}##título" to "{1} {0}", "Ritmo##treino" to "Tempo run"))
        assertEquals("Morning Run", tr("{0} {1}##título", "Run", "Morning"))
        assertEquals("Tempo run", tr("Ritmo##treino"))
        assertEquals("Ritmo", tr("Ritmo"))
    }

    @Test fun valuesAreNotReplacedAgain() {
        assertEquals("{1} e b", tr("{0} e {1}", "{1}", "b"))
        assertEquals("custa \$5", tr("custa {0}", "\$5"))
    }

    @Test fun choosesLanguage() {
        val have = setOf("en", "es")
        assertEquals("es", I18n.choose(listOf(Locale("es", "MX")), have).language)
        assertEquals("pt", I18n.choose(listOf(Locale("pt", "PT")), have).language)
        assertEquals("es", I18n.choose(listOf(Locale("ja", "JP"), Locale("es", "ES")), have).language)
        assertEquals("en", I18n.choose(listOf(Locale("ja", "JP")), have).language)
        assertEquals("pt", I18n.choose(listOf(Locale.US), emptySet()).language)
    }
}
