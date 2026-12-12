package com.fitcrat.app.run

/** Uma parcial da página da atividade. `meters` < splitM só na última (trecho final). */
data class SplitRow(val index: Int, val meters: Double, val sec: Int, val elevDeltaM: Double?) {
    /** Ritmo da parcial em s/km (vale também para o trecho final, que é mais curto). */
    val paceSecPerKm: Int get() = if (meters > 0) (sec * 1000.0 / meters).toInt() else 0
    val speedKmh: Double get() = if (sec > 0) meters / sec * 3.6 else 0.0
}

/** Ponto de um gráfico ao longo da distância: x em km, y no valor (ritmo s/km ou altitude m). */
data class SeriesPoint(val km: Double, val value: Double)

/** Cálculos da página da atividade a partir da rota salva. */
object ActivityMath {

    /** Tempo em movimento (s) no ponto k: usa elapsedMs (sem pausas) ou a diferença de horário. */
    private fun t(route: List<RoutePoint>, k: Int): Double =
        (route[k].elapsedMs ?: (route[k].timestamp - route[0].timestamp)) / 1000.0

    private fun cumulative(route: List<RoutePoint>): DoubleArray {
        val cum = DoubleArray(route.size)
        for (k in 1 until route.size) {
            cum[k] = cum[k - 1] + RunMath.haversineM(route[k - 1].lat, route[k - 1].lng, route[k].lat, route[k].lng)
        }
        return cum
    }

    /** Altitude interpolada na distância `d` (null se a rota não tiver altitude por perto). */
    private fun altitudeAt(route: List<RoutePoint>, cum: DoubleArray, d: Double): Double? {
        var k = cum.indexOfFirst { it >= d }
        if (k < 0) k = cum.lastIndex
        val a = route[k].altitude ?: return route.getOrNull(k - 1)?.altitude
        val prev = route.getOrNull(k - 1)?.altitude ?: return a
        val span = cum[k] - cum[k - 1]
        val f = if (span > 0) ((d - cum[k - 1]) / span).coerceIn(0.0, 1.0) else 1.0
        return prev + f * (a - prev)
    }

    /**
     * Parciais de `splitM` metros (padrão 1 km). O trecho final entra se tiver pelo menos 50 m.
     * O tempo de cada marca é interpolado entre os dois pontos de GPS que a cercam.
     */
    fun splits(route: List<RoutePoint>, splitM: Double = 1000.0): List<SplitRow> {
        if (route.size < 2) return emptyList()
        val cum = cumulative(route)
        val out = ArrayList<SplitRow>()
        var lastT = 0.0
        var lastD = 0.0
        for (k in 1 until route.size) {
            while (cum[k] >= (out.size + 1) * splitM) {
                val mark = (out.size + 1) * splitM
                val seg = cum[k] - cum[k - 1]
                val f = if (seg > 0) (mark - cum[k - 1]) / seg else 1.0
                val at = t(route, k - 1) + f * (t(route, k) - t(route, k - 1))
                out += SplitRow(out.size + 1, splitM, Math.round(at - lastT).toInt().coerceAtLeast(1), elevDelta(route, cum, lastD, mark))
                lastT = at
                lastD = mark
            }
        }
        val rest = cum.last() - out.size * splitM
        if (rest >= 50) {
            out += SplitRow(out.size + 1, rest, Math.round(t(route, route.lastIndex) - lastT).toInt().coerceAtLeast(1), elevDelta(route, cum, lastD, cum.last()))
        }
        return out
    }

    private fun elevDelta(route: List<RoutePoint>, cum: DoubleArray, from: Double, to: Double): Double? {
        val a = altitudeAt(route, cum, from) ?: return null
        val b = altitudeAt(route, cum, to) ?: return null
        return b - a
    }

    /**
     * Ritmo ao longo da atividade, em `buckets` faixas de distância iguais (média de cada faixa,
     * o que já suaviza o ruído do GPS). Faixas sem tempo ficam de fora.
     */
    fun paceSeries(route: List<RoutePoint>, buckets: Int = 40): List<SeriesPoint> {
        if (route.size < 2) return emptyList()
        val cum = cumulative(route)
        val total = cum.last()
        if (total < 100) return emptyList()
        val n = buckets.coerceAtMost((total / 25).toInt().coerceAtLeast(2))
        val width = total / n
        return (0 until n).mapNotNull { b ->
            val from = b * width
            val to = from + width
            val sec = timeAt(route, cum, to) - timeAt(route, cum, from)
            if (sec <= 0) null else SeriesPoint((from + width / 2) / 1000, sec * 1000 / width)
        }
    }

    /** Altitude ao longo da atividade (null se a rota não tiver altitude). */
    fun elevationSeries(route: List<RoutePoint>, buckets: Int = 40): List<SeriesPoint> {
        if (route.size < 2 || route.count { it.altitude != null } < 2) return emptyList()
        val cum = cumulative(route)
        val total = cum.last()
        if (total <= 0) return emptyList()
        return (0..buckets).mapNotNull { b ->
            val d = total * b / buckets
            altitudeAt(route, cum, d)?.let { SeriesPoint(d / 1000, it) }
        }
    }

    private fun timeAt(route: List<RoutePoint>, cum: DoubleArray, d: Double): Double {
        var k = cum.indexOfFirst { it >= d }
        if (k <= 0) return if (k == 0) 0.0 else t(route, route.lastIndex)
        val seg = cum[k] - cum[k - 1]
        val f = if (seg > 0) (d - cum[k - 1]) / seg else 1.0
        return t(route, k - 1) + f * (t(route, k) - t(route, k - 1))
    }

    /** Nome curto da conquista: "RP" para o recorde, "2º" e "3º" para as outras posições. */
    fun rankLabel(rank: Int): String = if (rank == 1) "RP" else "${rank}º"
}
