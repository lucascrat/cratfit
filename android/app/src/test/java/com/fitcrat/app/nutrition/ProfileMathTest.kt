package com.fitcrat.app.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ProfileMathTest {
    private val today = LocalDate.of(2026, 12, 11)

    @Test fun parsesBrazilianDate() = assertEquals(LocalDate.of(1990, 12, 25), ProfileMath.parseBirth("25/12/1990", today))

    @Test fun rejectsInvalidFutureAndGarbage() {
        assertNull(ProfileMath.parseBirth("31/02/1990", today))
        assertNull(ProfileMath.parseBirth("01/01/2030", today))
        assertNull(ProfileMath.parseBirth("abc", today))
        assertNull(ProfileMath.parseBirth("1/1", today))
    }

    @Test fun birthToBrHandlesTimestamp() {
        assertEquals("25/12/1990", ProfileMath.birthToBr("1990-12-25T00:00:00.000Z"))
        assertEquals("", ProfileMath.birthToBr(null))
    }

    @Test fun ageBeforeAndAfterBirthday() {
        assertEquals(35, ProfileMath.ageOn(LocalDate.of(1990, 12, 25), today))
        assertEquals(36, ProfileMath.ageOn(LocalDate.of(1990, 12, 11), today))
    }

    @Test fun plausibleRanges() {
        assertEquals(true, ProfileMath.validWeight(70.0)); assertEquals(false, ProfileMath.validWeight(5.0))
        assertEquals(true, ProfileMath.validHeight(175.0)); assertEquals(false, ProfileMath.validHeight(1.75))
    }
}
