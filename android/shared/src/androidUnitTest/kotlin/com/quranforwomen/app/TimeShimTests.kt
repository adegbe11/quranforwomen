package com.quranforwomen.app

import com.quranforwomen.app.time.ChronoUnit
import com.quranforwomen.app.time.DateTimeFormatter
import com.quranforwomen.app.time.Duration
import com.quranforwomen.app.time.FormatStyle
import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.LocalTime
import com.quranforwomen.app.time.YearMonth
import com.quranforwomen.app.time.ZoneId
import com.quranforwomen.app.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** The shared date code (used on iPhone too) must agree with java.time. */
class TimeShimTests {
    private val j = java.time.LocalDate::class

    @Test fun datesMatchJavaTime() {
        var jd = java.time.LocalDate.of(1899, 12, 25)
        val end = java.time.LocalDate.of(2101, 3, 1)
        while (jd.isBefore(end)) {
            val d = LocalDate.ofEpochDay(jd.toEpochDay())
            assertEquals(jd.year, d.year)
            assertEquals(jd.monthValue, d.monthValue)
            assertEquals(jd.dayOfMonth, d.dayOfMonth)
            assertEquals(jd.dayOfWeek.value, d.dayOfWeek.value)
            assertEquals(jd.dayOfYear, d.dayOfYear)
            assertEquals(jd.lengthOfMonth(), d.lengthOfMonth())
            assertEquals(jd.toString(), d.toString())
            assertEquals(jd.toEpochDay(), LocalDate.of(jd.year, jd.monthValue, jd.dayOfMonth).toEpochDay())
            assertEquals(jd.plusMonths(13).toString(), d.plusMonths(13).toString())
            assertEquals(jd.minusMonths(1).toString(), d.minusMonths(1).toString())
            jd = jd.plusDays(3)
        }
    }

    @Test fun monthsBetweenMatchesJavaTime() {
        val pairs = listOf("2026-01-31" to "2026-02-28", "2026-01-15" to "2026-03-14", "2024-02-29" to "2025-02-28", "2026-05-10" to "2026-05-10", "2026-05-10" to "2025-01-11")
        for ((a, b) in pairs) {
            assertEquals(
                java.time.temporal.ChronoUnit.MONTHS.between(java.time.LocalDate.parse(a), java.time.LocalDate.parse(b)),
                ChronoUnit.MONTHS.between(LocalDate.parse(a), LocalDate.parse(b)),
            )
            assertEquals(
                java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(a), java.time.LocalDate.parse(b)),
                ChronoUnit.DAYS.between(LocalDate.parse(a), LocalDate.parse(b)),
            )
        }
    }

    @Test fun zonedTimesMatchJavaTime() {
        for (zoneId in listOf("Europe/London", "America/New_York", "Asia/Karachi", "Australia/Adelaide", "Africa/Lagos")) {
            val jz = java.time.ZoneId.of(zoneId)
            val z = ZoneId.of(zoneId)
            var jd = java.time.LocalDate.of(2026, 1, 1)
            repeat(400) {
                val jt = jd.atTime(2, 30).atZone(jz)
                val t = LocalDate.ofEpochDay(jd.toEpochDay()).atTime(2, 30).atZone(z)
                assertEquals(jt.toInstant().toEpochMilli(), t.toInstant().toEpochMilli())
                assertEquals(jt.plusDays(1).toInstant().toEpochMilli(), t.plusDays(1).toInstant().toEpochMilli())
                assertEquals(jt.hour, t.hour)
                assertEquals(jt.zone.rules.getOffset(jt.toInstant()).totalSeconds, z.rules.getOffset(t.toInstant()).totalSeconds)
                jd = jd.plusDays(1)
            }
        }
    }

    @Test fun formatsMatchEnglishJavaTime() {
        val us = Locale.US
        val jd = java.time.LocalDate.of(2026, 11, 28)
        val d = LocalDate.of(2026, 11, 28)
        for (p in listOf("EEEE d MMMM", "EEE, MMM d", "EEEE, MMMM d", "MMM d", "MMMM yyyy", "d MMM yyyy", "d MMM", "EEEE", "yyyy-MM-dd")) {
            assertEquals(p, jd.format(java.time.format.DateTimeFormatter.ofPattern(p, us)), d.format(DateTimeFormatter.ofPattern(p)))
        }
        val jt = java.time.LocalTime.of(21, 5)
        val t = LocalTime.of(21, 5)
        for (p in listOf("HH:mm", "h:mm a")) {
            assertEquals(p, jt.format(java.time.format.DateTimeFormatter.ofPattern(p, us)), t.format(DateTimeFormatter.ofPattern(p)))
        }
        assertEquals("Nov 28, 2026", d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
        assertEquals("20261128T090500Z", ZonedDateTime.of(d, LocalTime.of(9, 5), ZoneId.of("UTC")).format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")))
    }

    @Test fun durationsAndYearMonths() {
        assertEquals(90L, Duration.between(LocalTime.of(10, 0), LocalTime.of(11, 30)).toMinutes())
        assertEquals("2026-12", YearMonth.of(2026, 11).plusMonths(1).toString())
        assertEquals("2027-01", YearMonth.parse("2026-12").plusMonths(1).toString())
        assertEquals(LocalDate.of(2026, 2, 28), YearMonth.of(2026, 2).atEndOfMonth())
    }
}
