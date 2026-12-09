package com.example

import com.example.util.JalaliCalendar
import org.junit.Assert.assertEquals
import org.junit.Test

class JalaliCalendarTest {
    @Test
    fun gregorianToJalali_nowruz1405_isCorrect() {
        // 2026-03-21 is 1405-01-01 (Farvardin 1, 1405)
        val date = JalaliCalendar.gregorianToJalali(2026, 3, 21)
        assertEquals(1405, date.year)
        assertEquals(1, date.month)
        assertEquals(1, date.day)
        assertEquals("1405-01", date.yearMonthKey)
    }

    @Test
    fun jalaliRoundTrip_epochMillis_preservesDate() {
        val millis = JalaliCalendar.toEpochMillis(1405, 9, 18)
        val roundTrip = JalaliCalendar.fromEpochMillis(millis)
        assertEquals(1405, roundTrip.year)
        assertEquals(9, roundTrip.month)
        assertEquals(18, roundTrip.day)
    }

    @Test
    fun monthNavigation_wrapsYearBoundaries() {
        val farvardin = JalaliCalendar.parseYearMonth("1405-01")
        assertEquals("1404-12", farvardin.previousMonth().yearMonthKey)

        val esfand = JalaliCalendar.parseYearMonth("1405-12")
        assertEquals("1406-01", esfand.nextMonth().yearMonthKey)
    }

    @Test
    fun formatToman_formatsPersianDigitsWithSeparators() {
        assertEquals("۲٬۴۵۰٬۰۰۰ تومان", JalaliCalendar.formatToman(2_450_000L))
    }
}
