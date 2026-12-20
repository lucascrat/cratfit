package com.fitcrat.app.i18n

import android.content.Context
import android.content.res.Configuration
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * Idiomas do app. O texto em português no código é a própria chave; cada outro idioma é um arquivo
 * assets/i18n/<idioma>.json com {"texto em português": "tradução"}.
 * O idioma segue o do celular. Sem arquivo para ele, usa inglês; sem inglês, português.
 */
object I18n {
    private val PT = Locale("pt", "BR")
    private class Table(val locale: Locale, val texts: Map<String, String>)

    @Volatile private var table = Table(PT, emptyMap())

    /** Idioma em uso, para datas e números. */
    val locale: Locale get() = table.locale

    private val _language = MutableStateFlow("pt")
    /** Avisa a troca de idioma a quem guarda textos vindos do servidor. */
    val language: StateFlow<String> = _language.asStateFlow()

    /** Idiomas que a pessoa pode escolher no Perfil, cada um escrito no próprio idioma. */
    val LANGUAGES = listOf("pt" to "Português", "en" to "English", "es" to "Español")

    private fun prefs(context: Context) = context.getSharedPreferences("i18n", Context.MODE_PRIVATE)

    /** Idioma escolhido no Perfil; null = seguir o celular. */
    fun chosen(context: Context): String? = prefs(context).getString("lang", null)

    /** Guarda a escolha e já carrega o idioma. A tela precisa ser recriada em seguida. */
    fun setChosen(context: Context, lang: String?) {
        prefs(context).edit().putString("lang", lang).apply()
        load(context)
    }

    fun load(context: Context, config: Configuration = context.resources.configuration) {
        read(context, config)
        Locale.setDefault(locale) // datas e números sem idioma explícito acompanham o app
        _language.value = locale.language
    }

    private fun read(context: Context, config: Configuration) {
        val files = runCatching { context.assets.list("i18n").orEmpty().toSet() }.getOrDefault(emptySet())
        val locales = (0 until config.locales.size()).map { config.locales[it] }
        val target = choose(locales, files.map { it.removeSuffix(".json") }.toSet(), chosen(context))
        if (target.language == "pt") { table = Table(PT, emptyMap()); return }
        if (target == table.locale && table.texts.isNotEmpty()) return
        runCatching {
            val text = context.assets.open("i18n/${target.language}.json").bufferedReader().use { it.readText() }
            use(target, Json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), text))
        }.onFailure {
            Log.w("I18n", "tradução não carregada: ${target.language}", it)
            table = Table(PT, emptyMap())
        }
    }

    /**
     * O idioma escolhido no Perfil; senão, o primeiro do celular que o app tem; se nenhum, inglês; sem inglês, português.
     * Na escolha manual, aproveita o país do celular quando o idioma é o mesmo (ex.: espanhol da Argentina).
     */
    internal fun choose(locales: List<Locale>, available: Set<String>, chosen: String? = null): Locale {
        if (chosen == "pt") return PT
        if (chosen != null && chosen in available) {
            return locales.firstOrNull { it.language == chosen } ?: DEFAULT_COUNTRY[chosen]?.let { Locale(chosen, it) } ?: Locale(chosen)
        }
        return locales.firstOrNull { it.language == "pt" || it.language in available }
            ?: if ("en" in available) Locale.US else PT
    }

    private val DEFAULT_COUNTRY = mapOf("en" to "US", "es" to "MX")

    internal fun use(locale: Locale, texts: Map<String, String>) { table = Table(locale, texts) }

    internal fun text(key: String): String = table.texts[key] ?: key.substringBefore("##")
}

/**
 * Traduz [pt]. Use {0}, {1}… para valores. Quando a mesma palavra tem sentidos diferentes,
 * acrescente ##contexto no fim: o contexto não aparece na tela.
 */
fun tr(pt: String, vararg args: Any?): String {
    val text = I18n.text(pt)
    return if (args.isEmpty()) text else PLACEHOLDER.replace(text) { m ->
        val i = m.groupValues[1].toInt()
        if (i < args.size) args[i].toString() else m.value
    }
}

private val PLACEHOLDER = Regex("\\{(\\d+)\\}")

/** Só marca um texto para tradução (enums, dados gravados). Traduza com tr() na hora de mostrar. */
fun trKey(pt: String): String = pt
