package com.fitcrat.app.voice

import com.fitcrat.app.i18n.tr
import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Voz do app (mascote e avisos): usa a voz mais natural do idioma do app instalada no aparelho,
 * ou a escolhida pelo usuário. As vozes "online" do Google são as mais realistas.
 */
class VoiceService(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("voice", Context.MODE_PRIVATE)

    data class Option(val name: String, val label: String)

    private val _options = MutableStateFlow<List<Option>>(emptyList())
    val options: StateFlow<List<Option>> = _options.asStateFlow()
    private val _selected = MutableStateFlow(prefs.getString(KEY_NAME, null))
    val selected: StateFlow<String?> = _selected.asStateFlow()
    private val _mascotTalks = MutableStateFlow(prefs.getBoolean(KEY_MASCOT, true))
    /** O mascote lê em voz alta o resultado da foto do prato. */
    val mascotTalks: StateFlow<Boolean> = _mascotTalks.asStateFlow()
    private val _rate = MutableStateFlow(prefs.getFloat(KEY_RATE, 1.0f))
    val rate: StateFlow<Float> = _rate.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    private fun ensure() {
        if (tts != null) return
        tts = TextToSpeech(app) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                configure(tts!!, app)
                _options.value = optionsOf(tts!!)
                pending?.let { speakNow(it) }
                pending = null
            }
        }
    }

    /** Prepara a lista de vozes (ex.: ao abrir as configurações). */
    fun warmUp() = ensure()

    /** O idioma do app mudou: troca a voz e a lista de vozes. */
    fun languageChanged() {
        val t = tts ?: return
        if (!ready) return
        t.stop()
        configure(t, app)
        _options.value = optionsOf(t)
    }

    fun speak(text: String) {
        ensure()
        if (ready) speakNow(text) else pending = text
    }

    fun stop() { tts?.stop() }

    private fun speakNow(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "fitcrat")
    }

    fun select(name: String) {
        prefs.edit().putString(KEY_NAME, name).apply()
        _selected.value = name
        tts?.let { configure(it, app) }
        speak(tr("Oi! Eu sou o Crati, seu parceiro no FitCrat. Assim fica a minha voz."))
    }

    fun setRate(rate: Float) {
        val r = rate.coerceIn(0.7f, 1.4f)
        prefs.edit().putFloat(KEY_RATE, r).apply()
        _rate.value = r
        tts?.setSpeechRate(r)
    }

    fun setMascotTalks(on: Boolean) {
        prefs.edit().putBoolean(KEY_MASCOT, on).apply()
        _mascotTalks.value = on
        if (!on) stop()
    }

    fun shutdown() { tts?.shutdown(); tts = null; ready = false }

    companion object {
        private const val KEY_NAME = "name"
        private const val KEY_MASCOT = "mascot"
        private const val KEY_RATE = "rate"

        private fun info(v: Voice) = VoiceInfo(
            name = v.name,
            language = runCatching { v.locale.isO3Language }.getOrDefault(v.locale.language),
            country = runCatching { v.locale.isO3Country }.getOrDefault(v.locale.country),
            quality = v.quality,
            network = v.isNetworkConnectionRequired,
            installed = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty(),
        )

        private fun optionsOf(tts: TextToSpeech): List<Option> {
            val ranked = VoiceChoice.ranked(runCatching { tts.voices.orEmpty().map(::info) }.getOrDefault(emptyList()))
            return ranked.mapIndexed { i, v -> Option(v.name, VoiceChoice.label(v, i)) }
        }

        /**
         * Aplica a voz escolhida (ou a mais natural) a qualquer TextToSpeech do app,
         * inclusive o do serviço de corrida. Devolve false se o aparelho não tiver voz no idioma do app.
         */
        fun configure(tts: TextToSpeech, context: Context): Boolean {
            val prefs = context.getSharedPreferences("voice", Context.MODE_PRIVATE)
            val ok = tts.setLanguage(com.fitcrat.app.i18n.I18n.locale) >= TextToSpeech.LANG_AVAILABLE
            val voices = runCatching { tts.voices.orEmpty().toList() }.getOrDefault(emptyList())
            VoiceChoice.pick(voices.map(::info), prefs.getString(KEY_NAME, null))?.let { best ->
                voices.firstOrNull { it.name == best.name }?.let { runCatching { tts.voice = it } }
            }
            tts.setSpeechRate(prefs.getFloat(KEY_RATE, 1.0f))
            tts.setPitch(1.0f)
            return ok
        }
    }
}
