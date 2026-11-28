package com.quranforwomen.app.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate

/** One day's notes in her cycle log. */
@Serializable
data class DayLog(
    /** 0 none, 1 spotting, 2 light, 3 medium, 4 heavy. */
    val flow: Int = 0,
    val symptoms: List<String> = emptyList(),
    val mood: String? = null,
    val water: Int = 0,
    val weight: Float? = null,
    val temperature: Float? = null,
    val note: String = "",
) {
    val isEmpty: Boolean get() = flow == 0 && symptoms.isEmpty() && mood == null && water == 0 && weight == null && temperature == null && note.isBlank()
}

@Serializable
private data class StoredBleed(val start: String, val end: String? = null, val afterBirth: Boolean = false)

@Serializable
private data class CycleData(
    val madhhab: String = Madhhab.Hanafi.name,
    val bleeds: List<StoredBleed> = emptyList(),
    val logs: Map<String, DayLog> = emptyMap(),
    val ghusl: List<String> = emptyList(),
    val showFertile: Boolean = true,
    val fastsAdded: List<String> = emptyList(),
    val prayersAdded: List<String> = emptyList(),
    val setUp: Boolean = false,
    val locked: Boolean = false,
)

/**
 * Her cycle: bleeding, day notes, ghusl and the fiqh that follows from them.
 * Kept in one private file on this phone. It is left out of cloud backup on purpose;
 * she can save her own copy with Export.
 */
class CycleStore(private val context: Context) {
    private var data by mutableStateOf(read())

    val symptomsList = listOf("Cramps", "Headache", "Back pain", "Bloating", "Tender breasts", "Acne", "Tired", "Craving", "Nausea")
    val moods = listOf("Grateful", "Peaceful", "Happy", "Calm", "Energetic", "Sad", "Anxious", "Irritable", "Low")

    val isSetUp: Boolean get() = data.setUp
    var madhhab: Madhhab
        get() = Madhhab.entries.firstOrNull { it.name == data.madhhab } ?: Madhhab.Hanafi
        set(value) = update { it.copy(madhhab = value.name, setUp = true) }

    var showFertile: Boolean
        get() = data.showFertile
        set(value) = update { it.copy(showFertile = value) }

    var locked: Boolean
        get() = data.locked
        set(value) = update { it.copy(locked = value) }

    val bleeds: List<Bleed> get() = data.bleeds.mapNotNull { b ->
        val s = runCatching { LocalDate.parse(b.start) }.getOrNull() ?: return@mapNotNull null
        Bleed(s, b.end?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, b.afterBirth)
    }.sortedBy { it.start }

    val ongoing: Bleed? get() = bleeds.lastOrNull { it.ongoing }
    val ghuslDays: Set<LocalDate> get() = data.ghusl.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

    fun log(date: LocalDate): DayLog = data.logs[date.toString()] ?: DayLog()

    fun setLog(date: LocalDate, log: DayLog) = update {
        it.copy(logs = if (log.isEmpty) it.logs - date.toString() else it.logs + (date.toString() to log), setUp = true)
    }

    /** Rulings and forecast are worked out once each time her data or the date changes. */
    private class Worked(val data: CycleData, val today: LocalDate, val rulings: List<BleedRuling>, val ghusl: Set<LocalDate>, val forecast: CycleRules.Forecast)
    private var worked: Worked? = null

    private fun worked(): Worked {
        val d = data
        val today = LocalDate.now()
        worked?.let { if (it.data === d && it.today == today) return it }
        val b = bleeds
        val m = madhhab
        return Worked(d, today, CycleRules.rule(b, m, today), ghuslDays, CycleRules.forecast(b, m, today)).also { worked = it }
    }

    fun status(date: LocalDate = LocalDate.now()): DayStatus {
        val w = worked()
        return CycleRules.status(w.rulings, date, w.today, w.ghusl)
    }

    fun rulings(): List<BleedRuling> = worked().rulings

    fun forecast(): CycleRules.Forecast = worked().forecast

    private fun StoredBleed.startDate(): LocalDate? = runCatching { LocalDate.parse(start) }.getOrNull()
    private fun StoredBleed.endDate(): LocalDate? = end?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /**
     * She started bleeding on [date]. Only the stretch that was still open before it is closed.
     * A start logged in the past, before a later stretch, is saved as one day; she marks its last day after.
     */
    fun startBleeding(date: LocalDate = LocalDate.now(), afterBirth: Boolean = false) = update { d ->
        val valid = d.bleeds.filter { it.startDate() != null && it.start != date.toString() }
        val later = valid.any { it.startDate()!!.isAfter(date) }
        val before = valid.filter { it.startDate()!!.isBefore(date) }.maxByOrNull { it.startDate()!! }
        val closed = valid.map { b ->
            if (b === before && b.end == null) b.copy(end = date.minusDays(1).toString()) else b
        }
        d.copy(bleeds = closed + StoredBleed(date.toString(), if (later) date.toString() else null, afterBirth), setUp = true)
    }

    /** The bleeding stopped; [lastDay] was the last day with blood. Only the stretch that covers that day changes. */
    fun stopBleeding(lastDay: LocalDate = LocalDate.now()) = update { d ->
        val target = d.bleeds.filter { it.startDate()?.let { s -> !s.isAfter(lastDay) && !s.plusDays(60).isBefore(lastDay) } == true }.maxByOrNull { it.startDate()!! }
        d.copy(bleeds = d.bleeds.map { if (it === target) it.copy(end = lastDay.toString()) else it })
    }

    fun deleteBleed(start: LocalDate) = update { d -> d.copy(bleeds = d.bleeds.filterNot { it.start == start.toString() }) }

    fun editBleed(oldStart: LocalDate, start: LocalDate, end: LocalDate?, afterBirth: Boolean) = update { d ->
        d.copy(bleeds = d.bleeds.filterNot { it.start == oldStart.toString() } + StoredBleed(start.toString(), end?.toString(), afterBirth))
    }

    fun markGhusl(date: LocalDate = LocalDate.now()) = update { d -> d.copy(ghusl = (d.ghusl + date.toString()).distinct()) }

    /** Ramadan days she was excused from fasting that are not yet in her make-up count. */
    fun ramadanFastsToAdd(): List<LocalDate> {
        val added = data.fastsAdded.toSet()
        return CycleRules.excusedDays(bleeds, madhhab, LocalDate.now())
            .filter { Hijri.of(it).month == Hijri.RAMADAN && it.toString() !in added && !it.isAfter(LocalDate.now()) }
    }

    fun addFastsToMakeUp(fasting: FastingStore) {
        val days = ramadanFastsToAdd()
        if (days.isEmpty()) return
        fasting.setMakeUpLeft(fasting.makeUpLeft + days.size)
        update { it.copy(fastsAdded = (it.fastsAdded + days.map(LocalDate::toString)).distinct()) }
    }

    /** Days whose prayers she skipped for bleeding that was istihada, not yet added to make-up. */
    fun prayerDaysToAdd(): List<LocalDate> {
        val added = data.prayersAdded.toSet()
        return CycleRules.prayersToMakeUpDays(bleeds, madhhab, LocalDate.now()).filter { it.toString() !in added }
    }

    fun addPrayersToMakeUp(missed: MissedPrayersStore) {
        val days = prayerDaysToAdd()
        if (days.isEmpty()) return
        Prayer.prayers.forEach { p -> missed.setLeft(p, missed.left(p) + days.size) }
        update { it.copy(prayersAdded = (it.prayersAdded + days.map(LocalDate::toString)).distinct()) }
    }

    /** Keeps the app's prayer rest switch in step with her cycle. */
    fun syncRest(library: LibraryStore) {
        if (!isSetUp || bleeds.isEmpty()) return
        val excused = status().excused
        if (library.isResting != excused) library.setResting(excused)
    }

    // Backup

    fun export(uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)!!.use { it.write(AppJson.encodeToString(CycleData.serializer(), data).toByteArray()) }
    }.isSuccess

    fun import(uri: Uri): Boolean = runCatching {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val loaded = AppJson.decodeFromString(CycleData.serializer(), text)
        // Keep only stretches whose dates read correctly, so a damaged file can never crash the app later.
        val clean = loaded.bleeds.filter { b -> b.startDate() != null && (b.end == null || b.endDate() != null) }
        update { loaded.copy(bleeds = clean, setUp = true) }
    }.isSuccess

    fun eraseAll() {
        data = CycleData()
        file().delete()
    }

    private fun update(change: (CycleData) -> CycleData) {
        data = change(data)
        val f = file()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(AppJson.encodeToString(CycleData.serializer(), data), Charsets.UTF_8)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    private fun read(): CycleData = runCatching {
        AppJson.decodeFromString(CycleData.serializer(), file().readText(Charsets.UTF_8))
    }.getOrDefault(CycleData())

    private fun file() = File(context.filesDir, "cycle.json")
}

/**
 * A gentle prayer streak: days with all five prayers marked, counted back from today.
 * Days she is excused never break it and never count.
 */
object PrayerStreak {
    fun days(library: LibraryStore, excused: (LocalDate) -> Boolean, today: LocalDate = LocalDate.now()): Int {
        fun full(d: LocalDate) = Prayer.prayers.all { library.prayed(it.name, d) }
        var day = if (full(today) || excused(today)) today else today.minusDays(1)
        var count = 0
        repeat(3650) {
            when {
                excused(day) -> Unit
                full(day) -> count++
                else -> return count
            }
            day = day.minusDays(1)
        }
        return count
    }
}
