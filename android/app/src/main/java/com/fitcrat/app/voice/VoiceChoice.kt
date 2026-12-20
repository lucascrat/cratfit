package com.fitcrat.app.voice

import com.fitcrat.app.i18n.I18n
import com.fitcrat.app.i18n.tr
import java.util.Locale

/** Dados de uma voz do sistema, sem depender do Android (para poder testar a escolha). */
data class VoiceInfo(
    val name: String,
    val language: String,
    val country: String,
    val quality: Int,
    val network: Boolean,
    val installed: Boolean,
)

object VoiceChoice {
    /**
     * Vozes do idioma do app que funcionam, melhores primeiro: sotaque do país do celular, depois as mais naturais,
     * depois as que funcionam sem internet. Em português, só as do Brasil.
     */
    fun ranked(all: List<VoiceInfo>, locale: Locale = I18n.locale): List<VoiceInfo> {
        val languages = setOf(locale.language, runCatching { locale.isO3Language }.getOrDefault(""))
        val countries = setOf(locale.country, runCatching { locale.isO3Country }.getOrDefault("")) - ""
        fun accent(v: VoiceInfo) = when {
            v.country.uppercase(Locale.ROOT) in countries -> 0
            v.country.uppercase(Locale.ROOT) in setOf("US", "USA") -> 1 // inglês padrão; em espanhol, é a voz latina
            else -> 2
        }
        return all.asSequence()
            .filter { it.language.lowercase(Locale.ROOT) in languages }
            .filter { locale.language != "pt" || accent(it) == 0 }
            .filter { it.installed || it.network }
            .sortedWith(compareBy<VoiceInfo> { accent(it) }.thenByDescending { it.quality }.thenBy { it.network }.thenBy { it.name })
            .toList()
    }

    /** A voz salva pelo usuário, se ainda existir; senão a melhor disponível. */
    fun pick(all: List<VoiceInfo>, preferred: String?): VoiceInfo? {
        val list = ranked(all)
        return list.firstOrNull { it.name == preferred } ?: list.firstOrNull()
    }

    /** Nome amigável: "Voz 2 • muito natural • offline". */
    fun label(v: VoiceInfo, index: Int): String {
        val q = when {
            v.quality >= 500 -> tr("muito natural")
            v.quality >= 400 -> tr("natural")
            else -> tr("padrão")
        }
        return tr("Voz {0} • {1} • {2}", index + 1, q, if (v.network) "online" else "offline")
    }
}
