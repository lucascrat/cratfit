package com.fitcrat.app.run

/** Frases faladas durante a atividade (como os avisos de áudio do Strava). */
object VoiceCues {

    /** "3 quilômetros. Tempo: 16 minutos e 20 segundos. Último quilômetro: 5 minutos e 10. Ritmo médio: 5 e 26 por quilômetro." */
    fun split(s: RunState): String {
        val km = s.splits.size
        val last = s.splits.lastOrNull()
        return buildString {
            append(if (km == 1) "1 quilômetro. " else "$km quilômetros. ")
            append("Tempo: ${duration(s.elapsedSec)}. ")
            if (last != null) append("Último quilômetro: ${pace(last)}. ")
            s.averagePaceSecPerKm?.let { append("Ritmo médio: ${pace(it)} por quilômetro.") }
        }.trim()
    }

    fun duration(sec: Long): String {
        val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
        val parts = buildList {
            if (h > 0) add(if (h == 1L) "1 hora" else "$h horas")
            if (m > 0) add(if (m == 1L) "1 minuto" else "$m minutos")
            if (s > 0 || isEmpty()) add(if (s == 1L) "1 segundo" else "$s segundos")
        }
        return parts.joinToString(" e ")
    }

    /** 330 -> "5 e 30"; 300 -> "5 minutos"; 59 -> "59 segundos". */
    fun pace(secPerKm: Int): String {
        val m = secPerKm / 60; val s = secPerKm % 60
        return when {
            m == 0 -> "$s segundos"
            s == 0 -> if (m == 1) "1 minuto" else "$m minutos"
            else -> "$m e $s"
        }
    }
}
