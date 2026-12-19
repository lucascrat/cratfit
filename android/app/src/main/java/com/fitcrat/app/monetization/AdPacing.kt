package com.fitcrat.app.monetization

/** Ritmo dos anúncios de tela cheia que aparecem sozinhos: poucos, espaçados e nunca logo ao abrir o app. */
object AdPacing {
    const val WARMUP_MS = 2 * 60_000L
    const val GAP_MS = 4 * 60_000L
    const val MAX_PER_DAY = 6

    /** Com menos que isto, a pausa oferece um vídeo que dá moedas em vez do anúncio comum. */
    const val LOW_COINS = 3

    /** [lastShownAt] = 0 quando nunca mostrou. Relógio do celular atrasado não trava os anúncios para sempre. */
    fun canInterrupt(now: Long, openedAt: Long, lastShownAt: Long, shownToday: Int): Boolean {
        if (shownToday >= MAX_PER_DAY) return false
        if (now - openedAt < WARMUP_MS) return false
        return lastShownAt > now || now - lastShownAt >= GAP_MS
    }

    /** Posição de anúncio nativo numa lista: depois do 3º item e, daí em diante, a cada 8. Devolve o número do anúncio. */
    fun nativeSlotAfter(index: Int, first: Int = 3, every: Int = 8): Int? {
        val n = index + 1 - first
        return if (n >= 0 && n % every == 0) n / every else null
    }
}
