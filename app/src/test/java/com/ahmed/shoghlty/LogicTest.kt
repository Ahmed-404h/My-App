package com.ahmed.shoghlty

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class LogicTest {
    private val night = Day(
        LocalDate.of(2026, 12, 24), start = LocalTime.of(22, 0), end = LocalTime.of(6, 30),
        advance = 50.0, shop = 20.0, rate = 20.0,
    )

    @Test fun overnightShiftAndNet() {
        val s = summarize(listOf(night, Day(LocalDate.of(2026, 12, 25), off = true)))
        assertEquals(510, s.minutes)
        assertEquals(170.0, s.gross, 0.001)
        assertEquals(100.0, s.net, 0.001)
        assertEquals(1, s.offDays)
    }

    @Test fun periodStartingMidMonthCrossesYear() {
        assertEquals(YearMonth.of(2026, 12), periodOf(LocalDate.of(2027, 1, 14), 15))
        assertEquals(YearMonth.of(2027, 1), periodOf(LocalDate.of(2027, 1, 15), 15))
    }

    @Test fun amounts() {
        assertEquals(12.5, parseAmount("١٢٫٥")!!, 0.0)
        assertNull(parseAmount("-3"))
        assertNull(parseAmount("abc"))
    }
}
