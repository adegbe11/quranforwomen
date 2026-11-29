package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.ChronoUnit

/**
 * The fiqh of hayd, tuhr, istihada and nifas, as the four schools state it in their standard manuals.
 * Every number here is listed in CONTENT_REVIEW.md for a scholar to confirm before release notes call it reviewed.
 * The app always tells her to follow her own scholar where she has been taught differently.
 */
enum class Madhhab(
    val title: String,
    /** Fewest days of bleeding that can be hayd. 0 means any amount (Maliki, for worship). */
    val minHaydDays: Int,
    /** Most days of bleeding that can be hayd. */
    val maxHaydDays: Int,
    /** Fewest clean days between two periods. */
    val minTuhrDays: Int,
    /** Most days of bleeding after birth that can be nifas. */
    val maxNifasDays: Int,
    /** When bleeding passes the most and she has no known habit, the days counted as hayd. */
    val noHabitHaydDays: Int,
    /** Maliki istizhar: a woman with a habit waits up to this many extra days. */
    val extraDaysAfterHabit: Int = 0,
) {
    Hanafi("Hanafi", minHaydDays = 3, maxHaydDays = 10, minTuhrDays = 15, maxNifasDays = 40, noHabitHaydDays = 10),
    Shafii("Shafi'i", minHaydDays = 1, maxHaydDays = 15, minTuhrDays = 15, maxNifasDays = 60, noHabitHaydDays = 1),
    Maliki("Maliki", minHaydDays = 0, maxHaydDays = 15, minTuhrDays = 15, maxNifasDays = 60, noHabitHaydDays = 15, extraDaysAfterHabit = 3),
    Hanbali("Hanbali", minHaydDays = 1, maxHaydDays = 15, minTuhrDays = 13, maxNifasDays = 40, noHabitHaydDays = 6);
}

/** One stretch of bleeding she logged. [end] is the last day with bleeding, or null while it goes on. */
data class Bleed(val start: LocalDate, val end: LocalDate? = null, val afterBirth: Boolean = false) {
    fun lastDay(today: LocalDate): LocalDate = end ?: today
    fun length(today: LocalDate): Int = ChronoUnit.DAYS.between(start, lastDay(today)).toInt() + 1
    val ongoing: Boolean get() = end == null
}

/** What a stretch of bleeding counts as. */
data class BleedRuling(
    val bleed: Bleed,
    /** Days from the start that count as hayd or nifas. Days after them are istihada. */
    val worshipFreeDays: Int,
    /** The whole stretch is istihada: she prays and fasts throughout. */
    val wholeIsIstihada: Boolean,
    /** Short of the minimum so far, but still going: treated as hayd until it stops. */
    val pendingMinimum: Boolean,
    /** Why, in one plain sentence. */
    val reason: String,
    /** The most days she waited as if in her period while the bleeding went on. */
    val waitedDays: Int = worshipFreeDays,
)

enum class DayKind { Pure, Hayd, HaydPending, Nifas, Istihada, NeedsGhusl }

/** Her day, in plain words, with the reason. */
data class DayStatus(
    val kind: DayKind,
    val title: String,
    val detail: String,
    /** Day number of the current stretch of bleeding, if any. */
    val day: Int? = null,
) {
    /** Salah and fasting are lifted today. */
    val excused: Boolean get() = kind == DayKind.Hayd || kind == DayKind.HaydPending || kind == DayKind.Nifas
}

object CycleRules {
    private fun days(a: LocalDate, b: LocalDate) = ChronoUnit.DAYS.between(a, b).toInt()

    /**
     * Her habit ('adah): the length of her most recent period that was valid hayd and ended.
     * Used when bleeding runs past the most a period can be.
     */
    fun habit(bleeds: List<Bleed>, m: Madhhab, today: LocalDate): Int? {
        val rulings = rule(bleeds, m, today, useHabit = false)
        return rulings.lastOrNull { !it.bleed.afterBirth && !it.bleed.ongoing && !it.wholeIsIstihada && !it.pendingMinimum && it.worshipFreeDays > 0 }
            ?.let { minOf(it.worshipFreeDays, it.bleed.length(today)) }
    }

    /** Rules on each stretch in order, since each depends on the clean days before it. */
    fun rule(bleeds: List<Bleed>, m: Madhhab, today: LocalDate, useHabit: Boolean = true): List<BleedRuling> {
        val sorted = bleeds.sortedBy { it.start }
        val out = ArrayList<BleedRuling>()
        var lastWorshipFreeEnd: LocalDate? = null
        var habit: Int? = null
        for (b in sorted) {
            val length = b.length(today)
            if (b.afterBirth) {
                val nifas = minOf(length, m.maxNifasDays)
                out += BleedRuling(
                    b, nifas, wholeIsIstihada = false, pendingMinimum = false,
                    reason = if (length > m.maxNifasDays) "Nifas lasts at most ${m.maxNifasDays} days in the ${m.title} school. After that it is istihada."
                    else "Bleeding after birth is nifas, up to ${m.maxNifasDays} days in the ${m.title} school.",
                )
                lastWorshipFreeEnd = b.start.plusDays((nifas - 1).toLong())
                continue
            }
            val gap = lastWorshipFreeEnd?.let { days(it, b.start) - 1 }
            if (gap != null && gap < m.minTuhrDays) {
                out += BleedRuling(
                    b, 0, wholeIsIstihada = true, pendingMinimum = false,
                    reason = "It came $gap clean days after your last period. The ${m.title} school needs at least ${m.minTuhrDays} clean days between periods, so this is istihada.",
                )
                continue
            }
            val cap = if (useHabit && habit != null && m.extraDaysAfterHabit > 0) minOf(habit + m.extraDaysAfterHabit, m.maxHaydDays) else m.maxHaydDays
            val ruling = when {
                length > cap -> {
                    val hayd = when {
                        // Maliki: the waiting days after her habit (istizhar) are part of her period.
                        useHabit && habit != null && m.extraDaysAfterHabit > 0 -> cap
                        useHabit && habit != null -> minOf(habit, cap)
                        else -> minOf(m.noHabitHaydDays, cap)
                    }
                    val basis = if (useHabit && habit != null) "your usual $habit days" else "the ${m.title} rule for a first long bleed"
                    BleedRuling(
                        b, hayd, wholeIsIstihada = false, pendingMinimum = false, waitedDays = cap,
                        reason = "Bleeding went past $cap days, the most a period can be here. Based on $basis, the first $hayd days are your period and the rest is istihada.",
                    )
                }
                length < m.minHaydDays && b.ongoing -> BleedRuling(
                    b, length, wholeIsIstihada = false, pendingMinimum = true,
                    reason = "In the ${m.title} school a period is at least ${m.minHaydDays} days. Treat this as your period for now. If it stops sooner, it was not a period and the prayers are made up.",
                )
                length < m.minHaydDays -> BleedRuling(
                    b, 0, wholeIsIstihada = true, pendingMinimum = false,
                    reason = "It stopped before ${m.minHaydDays} days, the least a period can be in the ${m.title} school, so it was istihada. The prayers missed are made up.",
                )
                else -> BleedRuling(
                    b, length, wholeIsIstihada = false, pendingMinimum = false,
                    reason = "Within the ${m.minHaydDays.coerceAtLeast(1)} to ${m.maxHaydDays} days a period can be in the ${m.title} school.",
                )
            }
            out += ruling
            if (!ruling.wholeIsIstihada) {
                lastWorshipFreeEnd = b.start.plusDays((ruling.worshipFreeDays - 1).coerceAtLeast(0).toLong())
                if (!b.ongoing && !ruling.pendingMinimum) habit = ruling.worshipFreeDays
            }
        }
        return out
    }

    /** Her status on [date]. [ghusl] holds the days she marked ghusl. */
    fun status(bleeds: List<Bleed>, m: Madhhab, date: LocalDate, today: LocalDate, ghusl: Set<LocalDate>): DayStatus =
        status(rule(bleeds, m, today), date, today, ghusl)

    /** The same, from rulings already worked out. The calendar asks for many days at once. */
    fun status(rulings: List<BleedRuling>, date: LocalDate, today: LocalDate, ghusl: Set<LocalDate>): DayStatus {
        val current = rulings.lastOrNull { !date.isBefore(it.bleed.start) && !date.isAfter(it.bleed.lastDay(today)) }
        if (current != null) {
            val day = days(current.bleed.start, date) + 1
            val freeDay = !current.wholeIsIstihada && day <= current.worshipFreeDays
            return when {
                current.bleed.afterBirth && freeDay -> DayStatus(
                    DayKind.Nifas, "Nifas · day $day",
                    "No salah or fasting today. You can still make dua and dhikr. ${current.reason}", day,
                )
                current.pendingMinimum -> DayStatus(DayKind.HaydPending, "Your period · day $day", current.reason, day)
                freeDay -> DayStatus(
                    DayKind.Hayd, "Your period · day $day",
                    "No salah or fasting today. You can still make dua and dhikr.", day,
                )
                else -> DayStatus(
                    DayKind.Istihada, "Istihada · day $day",
                    "Pray and fast as normal. Make wudu after each prayer time begins. ${current.reason}", day,
                )
            }
        }
        // Clean today. If the last period has just ended and she has not marked ghusl, remind her.
        val previous = rulings.lastOrNull { it.bleed.lastDay(today).isBefore(date) && !it.wholeIsIstihada && it.worshipFreeDays > 0 }
        if (previous != null) {
            val endOfFree = minOf(previous.bleed.lastDay(today), previous.bleed.start.plusDays((previous.worshipFreeDays - 1).toLong()))
            val since = days(endOfFree, date)
            val bathed = ghusl.any { !it.isBefore(endOfFree) && !it.isAfter(date) }
            if (!bathed && since in 1..3) {
                return DayStatus(
                    DayKind.NeedsGhusl, "Time for ghusl",
                    "Your ${if (previous.bleed.afterBirth) "nifas" else "period"} has ended. Make ghusl, then pray. Mark it here when you have.",
                )
            }
        }
        return DayStatus(DayKind.Pure, "Pray as normal", "No bleeding logged today.")
    }

    /** Days in Ramadan when she was excused from fasting, which she makes up later. */
    fun excusedDays(bleeds: List<Bleed>, m: Madhhab, today: LocalDate): List<LocalDate> =
        rule(bleeds, m, today).flatMap { r ->
            if (r.wholeIsIstihada) emptyList() else (0 until r.worshipFreeDays).map { r.bleed.start.plusDays(it.toLong()) }
                .filter { !it.isAfter(r.bleed.lastDay(today)) }
        }

    /** Days when she skipped prayer for a bleed that turned out to be istihada. Those prayers are made up. */
    fun prayersToMakeUpDays(bleeds: List<Bleed>, m: Madhhab, today: LocalDate): List<LocalDate> =
        rule(bleeds, m, today).flatMap { r ->
            val total = r.bleed.length(today)
            when {
                r.bleed.ongoing -> emptyList()
                r.wholeIsIstihada -> (0 until total).map { r.bleed.start.plusDays(it.toLong()) }
                // It ran past the most a period can be: the days she waited beyond her period were istihada.
                !r.bleed.afterBirth && total > r.worshipFreeDays ->(r.worshipFreeDays until minOf(total, r.waitedDays)).map { r.bleed.start.plusDays(it.toLong()) }
                else -> emptyList()
            }
        }

    // Predictions. Estimates only, never for birth control.

    data class Forecast(val averageCycle: Int, val averagePeriod: Int, val nextStart: LocalDate?, val fertileStart: LocalDate?, val fertileEnd: LocalDate?)

    fun forecast(bleeds: List<Bleed>, m: Madhhab, today: LocalDate): Forecast {
        val periods = rule(bleeds, m, today).filter { !it.bleed.afterBirth && !it.wholeIsIstihada && !it.pendingMinimum }
        val starts = periods.map { it.bleed.start }
        val gaps = starts.zipWithNext { a, b -> days(a, b) }.filter { it in 18..60 }.takeLast(6)
        val cycle = if (gaps.isEmpty()) 28 else gaps.average().toInt()
        val lengths = periods.filter { !it.bleed.ongoing }.map { minOf(it.worshipFreeDays, it.bleed.length(today)) }.takeLast(6)
        val period = if (lengths.isEmpty()) 6 else lengths.average().toInt().coerceIn(1, 15)
        val last = starts.lastOrNull() ?: return Forecast(cycle, period, null, null, null)
        var next = last.plusDays(cycle.toLong())
        while (next.isBefore(today)) next = next.plusDays(cycle.toLong())
        val ovulation = next.minusDays(14)
        return Forecast(cycle, period, next, ovulation.minusDays(5), ovulation.plusDays(1))
    }
}
