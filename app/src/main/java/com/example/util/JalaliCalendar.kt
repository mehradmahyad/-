package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) {
    val yearMonthKey: String
        get() = String.format(Locale.US, "%04d-%02d", year, month)

    val monthName: String
        get() = JalaliCalendar.monthName(month)

    fun formattedFull(): String =
        "${JalaliCalendar.toPersianDigits(day.toString())} $monthName ${JalaliCalendar.toPersianDigits(year.toString())}"

    fun formattedMonthYear(): String =
        "$monthName ${JalaliCalendar.toPersianDigits(year.toString())}"

    fun previousMonth(): JalaliDate {
        return if (month <= 1) {
            copy(year = year - 1, month = 12, day = 1)
        } else {
            copy(month = month - 1, day = 1)
        }
    }

    fun nextMonth(): JalaliDate {
        return if (month >= 12) {
            copy(year = year + 1, month = 1, day = 1)
        } else {
            copy(month = month + 1, day = 1)
        }
    }
}

object JalaliCalendar {
    private val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun monthName(month: Int): String = monthNames.getOrElse(month - 1) { "" }

    fun today(): JalaliDate {
        val cal = Calendar.getInstance()
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun fromEpochMillis(millis: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun parseYearMonth(yearMonthKey: String): JalaliDate {
        val parts = yearMonthKey.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: today().year
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: today().month
        return JalaliDate(y, m, 1)
    }

    fun daysInMonth(year: Int, month: Int): Int {
        return when {
            month <= 6 -> 31
            month <= 11 -> 30
            isJalaliLeapYear(year) -> 30
            else -> 29
        }
    }

    fun isJalaliLeapYear(year: Int): Boolean {
        val mod = ((year - (if (year > 0) 474 else 473)) % 2820 + 2820) % 2820
        val adjusted = mod + 474
        return ((adjusted + 38) * 682) % 2816 < 682
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDate {
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gDaysInMonth[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd)
    }

    fun toEpochMillis(year: Int, month: Int, day: Int): Long {
        val clampedDay = day.coerceIn(1, daysInMonth(year, month))
        val gyBase: Int
        var jy = year + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + clampedDay +
            if (month < 7) (month - 1) * 31 else ((month - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 1
        while (gm <= 12 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        gyBase = gy
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gyBase)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(persianDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0' + (ch - '۰')))
                in '٠'..'٩' -> sb.append(('0' + (ch - '٠')))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatNumber(amount: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = '٬'
        }
        val formatted = DecimalFormat("#,###", symbols).format(amount)
        return toPersianDigits(formatted)
    }

    fun formatToman(amount: Long): String = "${formatNumber(amount)} تومان"

    fun recentMonths(count: Int = 6, endYearMonth: String = today().yearMonthKey): List<JalaliDate> {
        val result = mutableListOf<JalaliDate>()
        var current = parseYearMonth(endYearMonth)
        repeat(count) {
            result.add(current)
            current = current.previousMonth()
        }
        return result.reversed()
    }
}
