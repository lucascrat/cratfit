package com.fitcrat.app.nutrition

/** Trecho de texto; [bold] = estava entre ** **. */
data class TextSpan(val text: String, val bold: Boolean)

object ChatText {
    val QUICK = listOf(
        "Monte um treino de peito e tríceps para hoje",
        "Como começar a correr do zero?",
        "Dicas para emagrecer com saúde",
        "Como evitar lesões na corrida?",
    )

    /** Converte **negrito** em trechos; ** sem par fica como texto normal. */
    fun spans(text: String): List<TextSpan> {
        val out = mutableListOf<TextSpan>()
        var i = 0
        var bold = false
        while (i < text.length) {
            val j = text.indexOf("**", i)
            if (j < 0 || (!bold && text.indexOf("**", j + 2) < 0)) { out += TextSpan(text.substring(i), bold); break }
            if (j > i) out += TextSpan(text.substring(i, j), bold)
            bold = !bold
            i = j + 2
        }
        return out.filter { it.text.isNotEmpty() }
    }
}
