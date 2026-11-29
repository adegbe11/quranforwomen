package com.quranforwomen.app.data

import android.icu.util.Calendar
import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone
import android.icu.util.ULocale

actual object UmmAlQura {
    private fun calendar(): IslamicCalendar = IslamicCalendar(TimeZone.GMT_ZONE, ULocale.US).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    }

    actual fun of(epochDay: Long): HijriDay {
        val c = calendar()
        c.timeInMillis = epochDay * 86_400_000L + 12 * 3_600_000L
        return HijriDay(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    actual fun start(year: Int, month: Int): Long {
        val c = calendar()
        c.clear()
        c.set(year, month - 1, 1, 12, 0, 0)
        return Math.floorDiv(c.timeInMillis, 86_400_000L)
    }
}
