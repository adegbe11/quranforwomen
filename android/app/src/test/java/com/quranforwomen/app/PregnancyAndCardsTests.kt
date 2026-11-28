package com.quranforwomen.app

import com.quranforwomen.app.data.NamesOfAllah
import com.quranforwomen.app.data.Pregnancy
import com.quranforwomen.app.feature.cards.Affirmations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PregnancyAndCardsTests {
    @Test
    fun weeksCountFromTheLastPeriod() {
        val last = LocalDate.of(2026, 3, 1)
        val due = Pregnancy.dueFromLastPeriod(last)
        assertEquals(LocalDate.of(2026, 12, 6), due)
        assertEquals(0 to 0, Pregnancy.weekAndDay(due, last))
        assertEquals(12 to 3, Pregnancy.weekAndDay(due, last.plusDays(87)))
        assertEquals(1, Pregnancy.trimester(13))
        assertEquals(2, Pregnancy.trimester(14))
        assertEquals(3, Pregnancy.trimester(28))
        assertEquals(10, Pregnancy.daysToGo(due, due.minusDays(10)))
    }

    @Test
    fun babyAgeAndSeventhDay() {
        val born = LocalDate.of(2026, 5, 1)
        assertEquals("Born today", Pregnancy.age(born, born))
        assertEquals("5 days old", Pregnancy.age(born, born.plusDays(5)))
        assertEquals("3 weeks old", Pregnancy.age(born, born.plusDays(21)))
        assertEquals("4 months old", Pregnancy.age(born, born.plusMonths(4)))
        assertEquals(LocalDate.of(2026, 5, 7), Pregnancy.seventhDay(born))
    }

    @Test
    fun contractionSummary() {
        val now = 10_000_000L
        val list = (0 until 4).map { com.quranforwomen.app.data.Contraction(now - (3 - it) * 300_000L, now - (3 - it) * 300_000L + 60_000L) }
        val s = Pregnancy.summarize(list, now)
        assertEquals(4, s.countLastHour)
        assertEquals(5.0, s.averageGapMinutes!!, 0.01)
        assertEquals(60, s.averageLengthSeconds)
    }

    @Test
    fun ninetyNineNames() {
        assertEquals(99, NamesOfAllah.all.size)
        assertEquals(99, NamesOfAllah.all.map { it.arabic }.toSet().size)
        assertEquals("Ar-Rahman", NamesOfAllah.all.first().transliteration)
        assertEquals("As-Saboor", NamesOfAllah.all.last().transliteration)
    }

    @Test
    fun affirmationsCoverTheYear() {
        assertEquals(0, Affirmations.dayIndex(LocalDate.of(2026, 1, 1)))
        assertEquals(364, Affirmations.dayIndex(LocalDate.of(2026, 12, 31)))
        assertEquals(0, Affirmations.dayIndex(LocalDate.of(2028, 12, 31)))
        val file = File("src/main/assets/affirmations.json").takeIf { it.exists() } ?: File("app/src/main/assets/affirmations.json")
        val count = Regex("\"text\"").findAll(file.readText()).count()
        assertEquals(365, count)
        assertTrue(!file.readText().contains("\u2014"))
    }
}
