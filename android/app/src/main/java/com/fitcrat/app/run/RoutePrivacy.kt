package com.fitcrat.app.run

/**
 * Esconde os primeiros e os últimos 200 m do percurso no que sai para os outros (imagem e vídeo
 * com mapa), para não mostrar onde a pessoa mora. Mesma regra de routePrivacy.js na API.
 */
object RoutePrivacy {
    const val HIDDEN_M = 200.0

    /** Índices da rota que podem aparecer; null se ela for curta demais para esconder as duas pontas. */
    fun visibleRange(route: List<RoutePoint>): IntRange? {
        if (route.size < 2) return null
        val cum = DoubleArray(route.size)
        for (k in 1 until route.size) {
            cum[k] = cum[k - 1] + RunMath.haversineM(route[k - 1].lat, route[k - 1].lng, route[k].lat, route[k].lng)
        }
        val first = cum.indexOfFirst { it >= HIDDEN_M }
        val last = cum.indexOfLast { it <= cum.last() - HIDDEN_M }
        return if (first in 0 until last) first..last else null
    }
}
