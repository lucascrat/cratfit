package com.fitcrat.app.i18n

import com.fitcrat.app.run.VoiceCues
import com.fitcrat.app.voice.VoiceChoice
import com.fitcrat.app.voice.VoiceInfo
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Confere os arquivos de tradução com os textos que o código usa. */
class TranslationsTest {
    private val pt = Locale("pt", "BR")
    private val call = Regex("\\b(?:tr|trKey)\\(\"((?:[^\"\\\\]|\\\\.)*)\"")
    private val marks = Regex("\\{\\d+\\}|%[\\d.]*[a-z]|\n")

    private val keys: Set<String> by lazy {
        File("src/main/java").walk().filter { it.extension == "kt" && it.parentFile.name != "i18n" }
            .flatMap { f -> call.findAll(f.readText()).map { Json.decodeFromString(String.serializer(), "\"${it.groupValues[1]}\"") } }
            .toSet()
    }
    private val languages = File("src/main/assets/i18n").listFiles().orEmpty().filter { it.extension == "json" }
    private fun dict(f: File) = Json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), f.readText())

    @After fun reset() = I18n.use(pt, emptyMap())

    @Test fun todosOsTextosEstaoTraduzidos() {
        assertTrue(keys.size > 900)
        assertTrue(languages.map { it.nameWithoutExtension }.containsAll(listOf("en", "es")))
        for (f in languages) assertEquals(f.name, emptySet<String>(), keys - dict(f).keys)
    }

    @Test fun marcadoresEEspacosIguais() {
        fun sig(s: String) = marks.findAll(s).map { it.value }.sorted().toList()
        for (f in languages) for ((k, t) in dict(f)) {
            val original = k.substringBefore("##")
            assertEquals("${f.name}: $k", sig(original), sig(t))
            assertEquals("${f.name}: $k", original.startsWith(" ") to original.endsWith(" "), t.startsWith(" ") to t.endsWith(" "))
        }
    }

    @Test fun formatosDeDataValidos() {
        val moment = LocalDateTime.of(2026, 12, 9, 17, 5)
        val patterns = keys.filter { Regex("(d|dd/MM|EEEE?)\\b.*(MM|HH).*").matches(it) && "'" in it || it.startsWith("dd/MM") || it.startsWith("EEE") || it.startsWith("d MMM") }
        assertTrue(patterns.size >= 8)
        for (f in languages) for (p in patterns) DateTimeFormatter.ofPattern(dict(f).getValue(p), Locale(f.nameWithoutExtension)).format(moment)
    }

    @Test fun vozFalaNoIdioma() {
        fun use(lang: String, country: String) = I18n.use(Locale(lang, country), dict(File("src/main/assets/i18n/$lang.json")))
        use("en", "US")
        assertEquals("5 min 30 sec", VoiceCues.pace(330))
        assertEquals("1 hour and 2 minutes", VoiceCues.duration(3720))
        use("es", "MX")
        assertEquals("5 con 30", VoiceCues.pace(330))
        assertEquals("1 hora y 2 minutos", VoiceCues.duration(3720))
    }

    @Test fun vozDoIdiomaESotaqueDoPais() {
        fun v(name: String, lang: String, country: String, q: Int = 400) = VoiceInfo(name, lang, country, q, network = false, installed = true)
        val all = listOf(v("br", "por", "BRA"), v("us", "eng", "USA"), v("gb", "eng", "GBR", 500), v("es-es", "spa", "ESP", 500), v("es-us", "spa", "USA"))
        assertEquals("us", VoiceChoice.ranked(all, Locale.US).first().name)
        assertEquals("gb", VoiceChoice.ranked(all, Locale.UK).first().name)
        assertEquals("es-us", VoiceChoice.ranked(all, Locale("es", "MX")).first().name)
        assertEquals("es-es", VoiceChoice.ranked(all, Locale("es", "ES")).first().name)
        assertEquals(listOf("br"), VoiceChoice.ranked(all, pt).map { it.name })
    }

    @Test fun escolhaManualVenceOCelular() {
        val have = setOf("en", "es")
        assertEquals(Locale.US, I18n.choose(listOf(pt), have, "en"))
        assertEquals(Locale("es", "AR"), I18n.choose(listOf(pt, Locale("es", "AR")), have, "es"))
        assertEquals(pt, I18n.choose(listOf(Locale.US), have, "pt"))
        assertEquals(Locale.US, I18n.choose(listOf(Locale.US), have, "xx")) // idioma que o app não tem mais
    }
}