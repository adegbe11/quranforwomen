package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.ChronoUnit

/** A day in the Islamic (Hijri) calendar. Month is 1 to 12. */
data class HijriDay(val year: Int, val month: Int, val day: Int)

/**
 * The Umm al-Qura Islamic calendar, worked out on the phone (same tables as the iPhone app).
 * A Hijri month is identified by an index: year * 12 + month - 1.
 */
object Hijri {
    const val RAMADAN = 9

    val monthNames = listOf(
        "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani",
        "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhul Qa'dah", "Dhul Hijjah",
    )

    fun of(date: LocalDate): HijriDay = UmmAlQura.of(date.toEpochDay())

    /** The Gregorian date of the first day of a Hijri month. */
    fun start(year: Int, month: Int): LocalDate = LocalDate.ofEpochDay(UmmAlQura.start(year, month))

    fun index(year: Int, month: Int): Int = year * 12 + month - 1
    fun yearOf(index: Int): Int = index / 12
    fun monthOf(index: Int): Int = index % 12 + 1

    fun start(index: Int): LocalDate = start(yearOf(index), monthOf(index))

    /** 29 or 30. */
    fun length(index: Int): Int = ChronoUnit.DAYS.between(start(index), start(index + 1)).toInt().coerceIn(29, 30)

    fun monthName(month: Int): String = monthNames[(month - 1).coerceIn(0, 11)]

    fun isRamadan(date: LocalDate): Boolean = of(date).month == RAMADAN

    /** The widely known days, and nothing more. */
    fun specialDay(month: Int, day: Int): String? = when {
        month == 1 && day == 1 -> "Islamic New Year"
        month == 1 && day == 10 -> "Ashura"
        month == 9 && day == 1 -> "First day of Ramadan"
        month == 9 && day >= 21 -> "Last ten nights"
        month == 10 && day == 1 -> "Eid al-Fitr"
        month == 12 && day == 9 -> "Day of Arafah"
        month == 12 && day == 10 -> "Eid al-Adha"
        else -> null
    }
}

/** The Umm al-Qura calendar from the phone: ICU on Android, Foundation's islamicUmmAlQura on iPhone. */
expect object UmmAlQura {
    /** The Hijri day for a day counted from 1970-01-01. */
    fun of(epochDay: Long): HijriDay
    /** The day, counted from 1970-01-01, of the first of a Hijri month. */
    fun start(year: Int, month: Int): Long
}
