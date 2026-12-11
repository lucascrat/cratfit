package com.fitcrat.app.voice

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
    /** Vozes em português do Brasil que funcionam, melhores primeiro (mais naturais, depois as que funcionam sem internet). */
    fun ranked(all: List<VoiceInfo>): List<VoiceInfo> =
        all.asSequence()
            .filter { it.language.equals("por", true) || it.language.equals("pt", true) }
            .filter { it.country.equals("BRA", true) || it.country.equals("BR", true) }
            .filter { it.installed || it.network }
            .sortedWith(compareByDescending<VoiceInfo> { it.quality }.thenBy { it.network }.thenBy { it.name })
            .toList()

    /** A voz salva pelo usuário, se ainda existir; senão a melhor disponível. */
    fun pick(all: List<VoiceInfo>, preferred: String?): VoiceInfo? {
        val list = ranked(all)
        return list.firstOrNull { it.name == preferred } ?: list.firstOrNull()
    }

    /** Nome amigável: "Voz 2 • muito natural • offline". */
    fun label(v: VoiceInfo, index: Int): String {
        val q = when {
            v.quality >= 500 -> "muito natural"
            v.quality >= 400 -> "natural"
            else -> "padrão"
        }
        return "Voz ${index + 1} • $q • ${if (v.network) "online" else "offline"}"
    }
}
