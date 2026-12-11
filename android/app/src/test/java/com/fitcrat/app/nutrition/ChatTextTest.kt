package com.fitcrat.app.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTextTest {
    @Test fun plainText() = assertEquals(listOf(TextSpan("oi", false)), ChatText.spans("oi"))

    @Test fun boldInTheMiddle() =
        assertEquals(listOf(TextSpan("Faça ", false), TextSpan("3 séries", true), TextSpan(" hoje", false)), ChatText.spans("Faça **3 séries** hoje"))

    @Test fun unmatchedMarkerStaysAsPlainText() = assertEquals(listOf(TextSpan("a **b", false)), ChatText.spans("a **b"))

    @Test fun emptyIsEmpty() = assertEquals(emptyList<TextSpan>(), ChatText.spans(""))
}
