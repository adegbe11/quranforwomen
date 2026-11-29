package com.quranforwomen.app

import com.quranforwomen.app.data.Bleed
import com.quranforwomen.app.data.CycleRules
import com.quranforwomen.app.data.DayKind
import com.quranforwomen.app.data.Madhhab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.quranforwomen.app.time.LocalDate

class CycleRulesTests {
    private val d0 = LocalDate.of(2026, 1, 1)
    private fun d(n: Long) = d0.plusDays(n)
    private val today = LocalDate.of(2026, 12, 31)

    private fun status(bleeds: List<Bleed>, m: Madhhab, day: LocalDate, ghusl: Set<LocalDate> = emptySet(), now: LocalDate = today) =
        CycleRules.status(bleeds, m, day, now, ghusl).kind

    @Test
    fun normalPeriodThenGhusl() {
        val b = listOf(Bleed(d(0), d(4)))
        assertEquals(DayKind.Hayd, status(b, Madhhab.Hanafi, d(0)))
        assertEquals(DayKind.Hayd, status(b, Madhhab.Hanafi, d(4)))
        assertEquals(DayKind.NeedsGhusl, status(b, Madhhab.Hanafi, d(5)))
        assertEquals(DayKind.Pure, status(b, Madhhab.Hanafi, d(5), ghusl = setOf(d(5))))
        assertEquals(DayKind.Pure, status(b, Madhhab.Hanafi, d(20)))
    }

    @Test
    fun hanafiTwoDaysIsIstihadaAndPrayersAreOwed() {
        val b = listOf(Bleed(d(0), d(1)))
        assertEquals(DayKind.Istihada, status(b, Madhhab.Hanafi, d(0)))
        assertEquals(listOf(d(0), d(1)), CycleRules.prayersToMakeUpDays(b, Madhhab.Hanafi, today))
        // Shafi'i accepts one day and night, so the same two days are a period.
        assertEquals(DayKind.Hayd, status(b, Madhhab.Shafii, d(0)))
        assertTrue(CycleRules.prayersToMakeUpDays(b, Madhhab.Shafii, today).isEmpty())
    }

    @Test
    fun hanafiShortButOngoingIsTreatedAsPeriodForNow() {
        val b = listOf(Bleed(d(0)))
        assertEquals(DayKind.HaydPending, status(b, Madhhab.Hanafi, d(1), now = d(1)))
        assertTrue(CycleRules.status(b, Madhhab.Hanafi, d(1), d(1), emptySet()).excused)
        assertEquals(DayKind.Hayd, status(b, Madhhab.Hanafi, d(2), now = d(2)))
    }

    @Test
    fun hanafiPastTenDaysWithoutHabit() {
        val b = listOf(Bleed(d(0), d(11)))
        assertEquals(DayKind.Hayd, status(b, Madhhab.Hanafi, d(9)))
        assertEquals(DayKind.Istihada, status(b, Madhhab.Hanafi, d(10)))
        assertTrue(CycleRules.prayersToMakeUpDays(b, Madhhab.Hanafi, today).isEmpty())
    }

    @Test
    fun hanafiPastTenDaysReturnsToHabit() {
        // A clean 6 day period sets her habit, then a 12 day bleed a month later.
        val b = listOf(Bleed(d(0), d(5)), Bleed(d(30), d(41)))
        assertEquals(DayKind.Hayd, status(b, Madhhab.Hanafi, d(35)))
        assertEquals(DayKind.Istihada, status(b, Madhhab.Hanafi, d(36)))
        // Days 7 to 10 she waited as if in her period; those prayers are owed.
        assertEquals(listOf(d(36), d(37), d(38), d(39)), CycleRules.prayersToMakeUpDays(b, Madhhab.Hanafi, today))
    }

    @Test
    fun tooFewCleanDaysMeansIstihada() {
        // Period ends day 4, bleeding returns 10 clean days later.
        val b = listOf(Bleed(d(0), d(4)), Bleed(d(15), d(19)))
        assertEquals(DayKind.Istihada, status(b, Madhhab.Hanafi, d(15)))
        // 14 clean days is enough for the Hanbali school (13), not for the others (15).
        val c = listOf(Bleed(d(0), d(4)), Bleed(d(19), d(23)))
        assertEquals(DayKind.Hayd, status(c, Madhhab.Hanbali, d(19)))
        assertEquals(DayKind.Istihada, status(c, Madhhab.Shafii, d(19)))
    }

    @Test
    fun nifasLimitsByMadhhab() {
        val b = listOf(Bleed(d(0), d(49), afterBirth = true))
        assertEquals(DayKind.Nifas, status(b, Madhhab.Hanafi, d(39)))
        assertEquals(DayKind.Istihada, status(b, Madhhab.Hanafi, d(40)))
        assertEquals(DayKind.Nifas, status(b, Madhhab.Shafii, d(49)))
        assertEquals(DayKind.Nifas, status(b, Madhhab.Maliki, d(45)))
    }

    @Test
    fun malikiWaitsThreeDaysPastHabit() {
        val b = listOf(Bleed(d(0), d(4)), Bleed(d(30), d(40)))
        // Habit 5 plus 3 days of istizhar: days 1 to 8 are her period, day 9 on is istihada.
        assertEquals(DayKind.Hayd, status(b, Madhhab.Maliki, d(37)))
        assertEquals(DayKind.Istihada, status(b, Madhhab.Maliki, d(38)))
        // She prayed again once the waiting days ended, so nothing is owed.
        assertTrue(CycleRules.prayersToMakeUpDays(b, Madhhab.Maliki, today).isEmpty())
    }

    @Test
    fun ramadanDaysAreCountedForMakeUp() {
        // Ramadan 1447 began around 18 February 2026.
        val b = listOf(Bleed(LocalDate.of(2026, 2, 20), LocalDate.of(2026, 2, 25)))
        val days = CycleRules.excusedDays(b, Madhhab.Hanafi, today)
        assertEquals(6, days.size)
    }

    @Test
    fun forecastUsesHerOwnCycle() {
        val b = listOf(Bleed(d(0), d(5)), Bleed(d(30), d(35)), Bleed(d(60), d(65)))
        val f = CycleRules.forecast(b, Madhhab.Hanafi, d(70))
        assertEquals(30, f.averageCycle)
        assertEquals(6, f.averagePeriod)
        assertEquals(d(90), f.nextStart)
        assertEquals(d(71), f.fertileStart)
        assertFalse(f.fertileEnd!!.isBefore(f.fertileStart!!))
    }
}
