package com.fitcrat.app.nutrition

import com.fitcrat.app.i18n.tr
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object SocialMath {
    private val eventFmt get() = DateTimeFormatter.ofPattern(tr("dd/MM 'às' HH:mm"))

    /** "agora", "há 5 min", "há 3 h", "há 2 d", ou a data para mais de 30 dias. */
    fun ago(iso: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val t = iso?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return ""
        val m = Duration.between(t, now).toMinutes()
        return when {
            m < 1 -> tr("agora")
            m < 60 -> tr("há {0} min", m)
            m < 60 * 24 -> tr("há {0} h", m / 60)
            m < 60 * 24 * 30 -> tr("há {0} d", m / (60 * 24))
            else -> DateTimeFormatter.ofPattern(tr("dd/MM/yyyy")).format(t.atZone(zone))
        }
    }

    fun eventWhen(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String =
        iso?.let { runCatching { eventFmt.format(Instant.parse(it).atZone(zone)) }.getOrNull() } ?: tr("Data a definir")

    /** Vagas restantes, ou null se o evento não tem limite. */
    fun spotsLeft(max: Int?, taken: Int): Int? = max?.let { (it - taken).coerceAtLeast(0) }

    fun typeLabel(type: String) = when (type) {
        "running" -> tr("Corrida")
        "walking" -> tr("Caminhada")
        "cycling" -> tr("Ciclismo")
        "gym" -> tr("Treino")
        else -> tr("Atividade")
    }
}
