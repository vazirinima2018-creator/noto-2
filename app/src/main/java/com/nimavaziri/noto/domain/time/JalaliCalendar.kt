package com.nimavaziri.noto.domain.time

import com.nimavaziri.noto.domain.text.PersianNormalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) {
    init {
        require(month in 1..12) { "Invalid Jalali month: $month" }
        require(day in 1..JalaliCalendar.daysInMonth(year, month)) {
            "Invalid Jalali day: $year-$month-$day"
        }
    }
}

/**
 * Canonical date rule:
 * - Storage ALWAYS uses ISO-8601 Gregorian LocalDate ("YYYY-MM-DD") or UTC epoch millis.
 * - Jalali/Shamsi is strictly a presentation & picker layer when Persian is active.
 */
object JalaliCalendar {

    private val PERSIAN_MONTHS = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private fun persianWeekday(dow: DayOfWeek): String = when (dow) {
        DayOfWeek.SATURDAY -> "شنبه"
        DayOfWeek.SUNDAY -> "یکشنبه"
        DayOfWeek.MONDAY -> "دوشنبه"
        DayOfWeek.TUESDAY -> "سه‌شنبه"
        DayOfWeek.WEDNESDAY -> "چهارشنبه"
        DayOfWeek.THURSDAY -> "پنجشنبه"
        DayOfWeek.FRIDAY -> "جمعه"
    }

    fun isLeapJalaliYear(jy: Int): Boolean {
        // Verified 33/2820-year astronomical remainder pattern via Gregorian round-trip
        val march1Next = toLocalDateUnsafe(jy + 1, 1, 1)
        val march1This = toLocalDateUnsafe(jy, 1, 1)
        return (march1Next.toEpochDay() - march1This.toEpochDay()) == 366L
    }

    fun daysInMonth(jy: Int, jm: Int): Int = when {
        jm in 1..6 -> 31
        jm in 7..11 -> 30
        jm == 12 -> if (isLeapJalaliYear(jy)) 30 else 29
        else -> throw IllegalArgumentException("Month out of range: $jm")
    }

    fun fromLocalDate(date: LocalDate): JalaliDate {
        val gy = date.year
        val gm = date.monthValue
        val gd = date.dayOfMonth
        val gDaysInMonth = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gDaysInMonth[gm - 1]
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

    fun toLocalDate(jalali: JalaliDate): LocalDate =
        toLocalDateUnsafe(jalali.year, jalali.month, jalali.day)

    private fun toLocalDateUnsafe(jyInput: Int, jm: Int, jd: Int): LocalDate {
        val jy = jyInput + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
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
        val isGregLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val salA = intArrayOf(0, 31, if (isGregLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 1
        while (gm <= 12 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return LocalDate.of(gy, gm, gd)
    }

    fun formatForDisplay(isoDate: String, isPersian: Boolean): String {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
        return if (isPersian) {
            val j = fromLocalDate(date)
            val wd = persianWeekday(date.dayOfWeek)
            PersianNormalizer.toPersianDigits("$wd ${j.day} ${PERSIAN_MONTHS[j.month - 1]} ${j.year}")
        } else {
            val wd = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            val m = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            "$wd, $m ${date.dayOfMonth}, ${date.year}"
        }
    }

    fun formatShort(isoDate: String, isPersian: Boolean): String {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
        return if (isPersian) {
            val j = fromLocalDate(date)
            PersianNormalizer.toPersianDigits("${j.day} ${PERSIAN_MONTHS[j.month - 1]}")
        } else {
            val m = date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
            "$m ${date.dayOfMonth}"
        }
    }
}
