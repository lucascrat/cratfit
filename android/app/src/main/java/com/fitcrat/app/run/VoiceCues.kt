package com.fitcrat.app.run

import com.fitcrat.app.i18n.tr

/** Frases faladas durante a atividade (como os avisos de áudio do Strava). */
object VoiceCues {

    /** "3 quilômetros. Tempo: 16 minutos e 20 segundos. Último quilômetro: 5 minutos e 10. Ritmo médio: 5 e 26 por quilômetro." */
    fun split(s: RunState): String {
        if (s.splitDistanceM != 1000) return shortSplit(s)
        val km = s.splits.size
        val last = s.splits.lastOrNull()
        return buildString {
            append(if (km == 1) tr("1 quilômetro. ") else tr("{0} quilômetros. ", km))
            append(tr("Tempo: {0}. ", duration(s.elapsedSec)))
            if (last != null) append(tr("Último quilômetro: {0}. ", pace(last)))
            s.averagePaceSecPerKm?.let { append(tr("Ritmo médio: {0} por quilômetro.", pace(it))) }
        }.trim()
    }

    /** Parciais curtas (treino de tiro): "Parcial 3, 200 metros: 42 segundos. Ritmo 3 e 30 por quilômetro." */
    fun shortSplit(s: RunState): String {
        val n = s.splits.size
        val sec = s.splits.lastOrNull() ?: return ""
        val dist = if (s.splitDistanceM < 1000) tr("{0} metros", s.splitDistanceM) else tr("{0} quilômetros", java.text.NumberFormat.getInstance(com.fitcrat.app.i18n.I18n.locale).format(s.splitDistanceM / 1000.0))
        return tr("Parcial {0}, {1}: {2}. Ritmo {3} por quilômetro.", n, dist, duration(sec.toLong()), pace(RunMath.splitPace(sec, s.splitDistanceM)))
    }

    fun duration(sec: Long): String {
        val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
        val parts = buildList {
            if (h > 0) add(if (h == 1L) tr("1 hora") else tr("{0} horas", h))
            if (m > 0) add(if (m == 1L) tr("1 minuto") else tr("{0} minutos", m))
            if (s > 0 || isEmpty()) add(if (s == 1L) tr("1 segundo") else tr("{0} segundos", s))
        }
        return parts.joinToString(tr(" e "))
    }

    /** 330 -> "5 e 30"; 300 -> "5 minutos"; 59 -> "59 segundos". */
    fun pace(secPerKm: Int): String {
        val m = secPerKm / 60; val s = secPerKm % 60
        return when {
            m == 0 -> tr("{0} segundos", s)
            s == 0 -> if (m == 1) tr("1 minuto") else tr("{0} minutos", m)
            else -> tr("{0} e {1}##ritmo", m, s)
        }
    }
}
