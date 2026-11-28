package com.quranforwomen.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Serializable
data class KickSession(val start: Long, val end: Long, val kicks: Int)

@Serializable
data class Contraction(val start: Long, val end: Long)

/** side: "Left", "Right" or "Bottle". */
@Serializable
data class Feed(val time: Long, val side: String, val minutes: Int = 0)

/** kind: "Wet", "Dirty" or "Both". */
@Serializable
data class Nappy(val time: Long, val kind: String)

@Serializable
private data class PregnancyData(
    val dueDate: String? = null,
    val babyName: String = "",
    val born: String? = null,
    val kicks: List<KickSession> = emptyList(),
    val contractions: List<Contraction> = emptyList(),
    val feeds: List<Feed> = emptyList(),
    val nappies: List<Nappy> = emptyList(),
)

/**
 * Her pregnancy and her baby's first months. One private file on this phone, left out of cloud backup.
 * Weeks are counted the way midwives count them: from the first day of the last period, 40 weeks in all.
 */
class PregnancyStore(private val context: Context) {
    private var data by mutableStateOf(read())

    val dueDate: LocalDate? get() = data.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val born: LocalDate? get() = data.born?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val babyName: String get() = data.babyName
    val isPregnant: Boolean get() = dueDate != null && born == null
    val hasBaby: Boolean get() = born != null
    val kicks: List<KickSession> get() = data.kicks
    val contractions: List<Contraction> get() = data.contractions
    val feeds: List<Feed> get() = data.feeds
    val nappies: List<Nappy> get() = data.nappies

    fun setDueDate(date: LocalDate) = update { it.copy(dueDate = date.toString()) }
    fun setDueFromLastPeriod(lastPeriod: LocalDate) = setDueDate(Pregnancy.dueFromLastPeriod(lastPeriod))
    fun setBabyName(name: String) = update { it.copy(babyName = name.take(40)) }

    fun babyBorn(date: LocalDate) = update { it.copy(born = date.toString()) }

    /** Ends this pregnancy or baby record and clears its logs. */
    fun clear() = update { PregnancyData() }

    fun addKicks(session: KickSession) = update { it.copy(kicks = (it.kicks + session).takeLast(200)) }
    fun addContraction(c: Contraction) = update { it.copy(contractions = (it.contractions + c).takeLast(300)) }
    fun clearContractions() = update { it.copy(contractions = emptyList()) }
    fun addFeed(f: Feed) = update { it.copy(feeds = (it.feeds + f).takeLast(2000)) }
    fun addNappy(n: Nappy) = update { it.copy(nappies = (it.nappies + n).takeLast(2000)) }
    fun removeFeed(f: Feed) = update { it.copy(feeds = it.feeds - f) }
    fun removeNappy(n: Nappy) = update { it.copy(nappies = it.nappies - n) }

    private fun update(change: (PregnancyData) -> PregnancyData) {
        data = change(data)
        val f = file()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(AppJson.encodeToString(PregnancyData.serializer(), data), Charsets.UTF_8)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    private fun read(): PregnancyData = runCatching {
        AppJson.decodeFromString(PregnancyData.serializer(), file().readText(Charsets.UTF_8))
    }.getOrDefault(PregnancyData())

    private fun file() = File(context.filesDir, "pregnancy.json")
}

/** Pregnancy arithmetic. No medical advice, only the calendar. */
object Pregnancy {
    const val LENGTH_DAYS = 280

    fun dueFromLastPeriod(lastPeriod: LocalDate): LocalDate = lastPeriod.plusDays(LENGTH_DAYS.toLong())

    /** Days since the first day of the last period. */
    fun daysPregnant(due: LocalDate, today: LocalDate): Int =
        (LENGTH_DAYS - ChronoUnit.DAYS.between(today, due)).toInt()

    /** Completed weeks and extra days, as in "14 weeks and 3 days". */
    fun weekAndDay(due: LocalDate, today: LocalDate): Pair<Int, Int> {
        val d = daysPregnant(due, today).coerceAtLeast(0)
        return d / 7 to d % 7
    }

    fun trimester(week: Int): Int = when {
        week < 14 -> 1
        week < 28 -> 2
        else -> 3
    }

    fun daysToGo(due: LocalDate, today: LocalDate): Int = ChronoUnit.DAYS.between(today, due).toInt()

    /** The usual size comparison for each week, from 4 to 40. */
    fun size(week: Int): String = sizes[week.coerceIn(4, 40)] ?: ""

    private val sizes = mapOf(
        4 to "a poppy seed", 5 to "a sesame seed", 6 to "a lentil", 7 to "a blueberry", 8 to "a raspberry",
        9 to "a cherry", 10 to "a date", 11 to "a fig", 12 to "a lime", 13 to "a lemon", 14 to "a peach",
        15 to "an apple", 16 to "an avocado", 17 to "a pomegranate", 18 to "a sweet potato", 19 to "a mango",
        20 to "a banana", 21 to "a carrot", 22 to "a papaya", 23 to "a grapefruit", 24 to "an ear of corn",
        25 to "a cauliflower", 26 to "a lettuce", 27 to "a cabbage", 28 to "an aubergine", 29 to "a butternut squash",
        30 to "a cucumber", 31 to "a coconut", 32 to "a large melon", 33 to "a pineapple", 34 to "a cantaloupe",
        35 to "a honeydew melon", 36 to "a romaine lettuce", 37 to "a bunch of chard", 38 to "a leek",
        39 to "a small pumpkin", 40 to "a watermelon",
    )

    /** Age in plain words: "5 days", "3 weeks", "4 months". */
    fun age(born: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(born, today).toInt()
        val months = ChronoUnit.MONTHS.between(born, today).toInt()
        return when {
            days < 0 -> "Not born yet"
            days == 0 -> "Born today"
            days < 14 -> "$days ${if (days == 1) "day" else "days"} old"
            months < 3 -> "${days / 7} weeks old"
            months < 24 -> "$months months old"
            else -> "${months / 12} years old"
        }
    }

    /** The day of the aqiqah: the seventh day, counting the day of birth as the first. */
    fun seventhDay(born: LocalDate): LocalDate = born.plusDays(6)

    /** Minutes between the starts of the last few contractions, and their average length in seconds. */
    data class ContractionSummary(val averageGapMinutes: Double?, val averageLengthSeconds: Int?, val countLastHour: Int)

    fun summarize(list: List<Contraction>, now: Long): ContractionSummary {
        val recent = list.filter { now - it.start <= 60 * 60_000L }
        val gaps = recent.zipWithNext { a, b -> (b.start - a.start) / 60_000.0 }
        return ContractionSummary(
            averageGapMinutes = gaps.takeIf { it.isNotEmpty() }?.average(),
            averageLengthSeconds = recent.takeIf { it.isNotEmpty() }?.map { (it.end - it.start) / 1000 }?.average()?.toInt(),
            countLastHour = recent.size,
        )
    }
}
