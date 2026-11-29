package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.time.Instant
import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.ZoneId
import com.quranforwomen.app.time.ZonedDateTime
import com.quranforwomen.app.time.DateTimeFormatter

/** The kinds of fast she can mark on the calendar. */
enum class FastKind(val title: String) {
    ramadan("Ramadan fast"),
    voluntary("Voluntary fast"),
    makeUp("Making up a fast"),
}

/** The two Ramadan reminders. */
enum class RamadanMoment(val title: String) {
    suhoor("Suhoor"),
    iftar("Iftar"),
}

/**
 * Her fasts, the number of fasts she has to make up, and the suhoor and iftar reminders.
 * Kept only on this phone. Days she did not fast are simply left blank.
 */
// `prayer` is public so the iPhone Ramadan reminders read Fajr from here: calling
// AppGraph.get() while the graph is still being built started a second graph, which
// built a FastingStore, which scheduled reminders... until the stack ran out (iOS 2026-11-29).
class FastingStore(private val context: PlatformContext, val prayer: PrayerStore) {
    private val sp = context.prefsFile("fasting")

    /** "yyyy-MM-dd" to the kind of fast marked that day. */
    var fasts by mutableStateOf(load()); private set
    /** Fasts to make up in total, including the ones she has since made up. */
    private var makeUpOwed by mutableIntStateOf(sp.getInt(K_OWED, 0))

    var suhoorReminder by mutableStateOf(sp.getBoolean(K_SUHOOR, false)); private set
    var iftarReminder by mutableStateOf(sp.getBoolean(K_IFTAR, false)); private set
    /** How long before Fajr the suhoor reminder comes. */
    var suhoorMinutes by mutableIntStateOf(sp.getInt(K_SUHOOR_MINUTES, 30)); private set

    init {
        refreshReminders()
    }

    // Fasts

    fun kind(date: LocalDate): FastKind? = fasts[LibraryStore.dayKey(date)]

    fun setFast(date: LocalDate, kind: FastKind?) {
        val key = LibraryStore.dayKey(date)
        if (fasts[key] == kind) return
        fasts = if (kind == null) fasts - key else fasts + (key to kind)
        save()
    }

    private val madeUp: Int get() = fasts.values.count { it == FastKind.makeUp }

    /** Erase My Data: marked fasts and the make-up count. Reminder choices are settings and stay. */
    fun eraseAll() {
        fasts = emptyMap()
        makeUpOwed = 0
        sp.edit().remove(K_FASTS).remove(K_OWED).apply()
    }

    /** Counts down as she marks make-up fasts. */
    val makeUpLeft: Int get() = maxOf(0, makeUpOwed - madeUp)

    fun setMakeUpLeft(value: Int) {
        makeUpOwed = value.coerceIn(0, 9999) + madeUp
        sp.edit().putInt(K_OWED, makeUpOwed).apply()
    }

    /** Ramadan fasts in a Hijri year. */
    fun ramadanCount(hijriYear: Int): Int = fasts.count { (key, kind) ->
        kind == FastKind.ramadan && parse(key)?.let { Hijri.of(it).year } == hijriYear
    }

    /** Voluntary fasts in a Gregorian year. */
    fun voluntaryCount(year: Int): Int = fasts.count { (key, kind) ->
        kind == FastKind.voluntary && key.startsWith("${year.pad(4)}-")
    }

    // Reminders

    fun setReminder(moment: RamadanMoment, on: Boolean) {
        when (moment) {
            RamadanMoment.suhoor -> { suhoorReminder = on; sp.edit().putBoolean(K_SUHOOR, on).apply() }
            RamadanMoment.iftar -> { iftarReminder = on; sp.edit().putBoolean(K_IFTAR, on).apply() }
        }
        refreshReminders()
    }

    fun updateSuhoorMinutes(minutes: Int) {
        suhoorMinutes = minutes
        sp.edit().putInt(K_SUHOOR_MINUTES, minutes).apply()
        refreshReminders()
    }

    /** Sets the next suhoor or iftar alarm. Each alarm sets the one after it. */
    fun refreshReminders() {
        RamadanAlarms.scheduleNext(context, this)
    }

    /** The next reminder, only on days of Ramadan. */
    fun nextReminder(after: ZonedDateTime = ZonedDateTime.now()): Pair<RamadanMoment, ZonedDateTime>? {
        if (!suhoorReminder && !iftarReminder) return null
        val today = after.toLocalDate()
        val h = Hijri.of(today)
        val nextStart = Hijri.start(if (h.month < Hijri.RAMADAN) h.year else h.year + 1, Hijri.RAMADAN)
        val days = (listOf(today, today.plusDays(1), today.plusDays(2), nextStart, nextStart.plusDays(1)))
            .distinct().sorted()
        for (day in days) {
            if (Hijri.of(day).month != Hijri.RAMADAN) continue
            val schedule = prayer.schedule(day) ?: return null
            val moments = buildList {
                if (suhoorReminder) schedule.time(Prayer.fajr)?.let { add(RamadanMoment.suhoor to it.minusMinutes(suhoorMinutes.toLong())) }
                if (iftarReminder) schedule.time(Prayer.maghrib)?.let { add(RamadanMoment.iftar to it) }
            }
            moments.sortedBy { it.second }.firstOrNull { it.second.isAfter(after) }?.let { return it }
        }
        return null
    }

    // Storage

    private fun load(): Map<String, FastKind> =
        (sp.getStringSet(K_FASTS, null) ?: emptySet()).mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size != 2) return@mapNotNull null
            val kind = FastKind.entries.firstOrNull { it.name == parts[1] } ?: return@mapNotNull null
            parts[0] to kind
        }.toMap()

    private fun save() {
        sp.edit().putStringSet(K_FASTS, fasts.map { "${it.key}=${it.value.name}" }.toSet()).apply()
    }

    private fun parse(key: String): LocalDate? = runCatching { LocalDate.parse(key) }.getOrNull()

    companion object {
        private const val K_FASTS = "fasting.days"
        private const val K_OWED = "fasting.makeUpOwed"
        private const val K_SUHOOR = "fasting.suhoorReminder"
        private const val K_IFTAR = "fasting.iftarReminder"
        private const val K_SUHOOR_MINUTES = "fasting.suhoorMinutes"
    }
}
