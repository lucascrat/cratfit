package com.fitcrat.app.nutrition

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object SocialMath {
    private val eventFmt = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm")

    /** "agora", "há 5 min", "há 3 h", "há 2 d", ou a data para mais de 30 dias. */
    fun ago(iso: String?, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): String {
        val t = iso?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return ""
        val m = Duration.between(t, now).toMinutes()
        return when {
            m < 1 -> "agora"
            m < 60 -> "há $m min"
            m < 60 * 24 -> "há ${m / 60} h"
            m < 60 * 24 * 30 -> "há ${m / (60 * 24)} d"
            else -> DateTimeFormatter.ofPattern("dd/MM/yyyy").format(t.atZone(zone))
        }
    }

    fun eventWhen(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String =
        iso?.let { runCatching { eventFmt.format(Instant.parse(it).atZone(zone)) }.getOrNull() } ?: "Data a definir"

    /** Vagas restantes, ou null se o evento não tem limite. */
    fun spotsLeft(max: Int?, taken: Int): Int? = max?.let { (it - taken).coerceAtLeast(0) }

    fun typeLabel(type: String) = when (type) {
        "running" -> "Corrida"
        "walking" -> "Caminhada"
        "cycling" -> "Ciclismo"
        "gym" -> "Treino"
        else -> "Atividade"
    }
}
