package com.quranforwomen.app.time

import com.quranforwomen.app.platform.Locale
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.asTimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.Instant as KInstant
import kotlinx.datetime.LocalDateTime as KLocalDateTime

/*
 * The small part of java.time the app uses, written in plain Kotlin so the same
 * code runs on iPhone. Names and behaviour follow java.time; time zones come
 * from kotlinx-datetime. Text (month and day names) is English, as the app is.
 */

private fun floorDiv(a: Long, b: Long): Long = Math2.floorDiv(a, b)
private fun floorMod(a: Long, b: Long): Long = Math2.floorMod(a, b)

internal object Math2 {
    fun floorDiv(a: Long, b: Long): Long {
        var q = a / b
        if ((a % b != 0L) && ((a xor b) < 0)) q--
        return q
    }
    fun floorMod(a: Long, b: Long): Long = a - floorDiv(a, b) * b
    fun floorMod(a: Int, b: Int): Int = floorMod(a.toLong(), b.toLong()).toInt()
}

enum class TextStyle { FULL, FULL_STANDALONE, SHORT, SHORT_STANDALONE, NARROW, NARROW_STANDALONE }

enum class FormatStyle { FULL, LONG, MEDIUM, SHORT }

enum class DayOfWeek {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY;

    /** 1 (Monday) to 7 (Sunday). */
    val value: Int get() = ordinal + 1

    fun plus(days: Long): DayOfWeek = entries[floorMod(ordinal + days, 7L).toInt()]
    fun minus(days: Long): DayOfWeek = plus(-(days % 7))

    fun getDisplayName(style: TextStyle, locale: Locale? = null): String {
        val full = name.lowercase().replaceFirstChar { it.uppercase() }
        return when (style) {
            TextStyle.FULL, TextStyle.FULL_STANDALONE -> full
            TextStyle.SHORT, TextStyle.SHORT_STANDALONE -> full.take(3)
            TextStyle.NARROW, TextStyle.NARROW_STANDALONE -> full.take(1)
        }
    }

    companion object {
        fun of(value: Int): DayOfWeek = entries[(value - 1).coerceIn(0, 6)]
    }
}

enum class Month {
    JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;

    val value: Int get() = ordinal + 1
    fun plus(months: Long): Month = entries[floorMod(ordinal + months, 12L).toInt()]
    fun minus(months: Long): Month = plus(-(months % 12))

    fun getDisplayName(style: TextStyle, locale: Locale? = null): String {
        val full = name.lowercase().replaceFirstChar { it.uppercase() }
        return when (style) {
            TextStyle.FULL, TextStyle.FULL_STANDALONE -> full
            TextStyle.SHORT, TextStyle.SHORT_STANDALONE -> full.take(3)
            TextStyle.NARROW, TextStyle.NARROW_STANDALONE -> full.take(1)
        }
    }

    fun length(leapYear: Boolean): Int = when (this) {
        FEBRUARY -> if (leapYear) 29 else 28
        APRIL, JUNE, SEPTEMBER, NOVEMBER -> 30
        else -> 31
    }

    companion object {
        fun of(value: Int): Month = entries[(value - 1).coerceIn(0, 11)]
    }
}

/** Something two points in time can be measured between. */
interface Temporal

open class ZoneId internal constructor(internal val tz: TimeZone) {
    val id: String get() = tz.id
    val rules: ZoneRules get() = ZoneRules(this)
    override fun equals(other: Any?): Boolean = other is ZoneId && other.tz.id == tz.id
    override fun hashCode(): Int = tz.id.hashCode()
    override fun toString(): String = tz.id

    companion object {
        fun systemDefault(): ZoneId = ZoneId(TimeZone.currentSystemDefault())
        fun of(id: String): ZoneId = if (id == "Z" || id == "UTC") ZoneOffset.UTC else ZoneId(TimeZone.of(id))
    }
}

class ZoneRules internal constructor(private val zone: ZoneId) {
    fun getOffset(instant: Instant): ZoneOffset = ZoneOffset.ofTotalSeconds(zone.tz.offsetAt(instant.k).totalSeconds)
}

private fun fixedZone(totalSeconds: Int): TimeZone =
    if (totalSeconds == 0) TimeZone.UTC else UtcOffset(seconds = totalSeconds).asTimeZone()

class ZoneOffset private constructor(val totalSeconds: Int) : ZoneId(fixedZone(totalSeconds)) {
    companion object {
        val UTC = ZoneOffset(0)
        fun ofTotalSeconds(seconds: Int) = if (seconds == 0) UTC else ZoneOffset(seconds)
        fun ofHours(hours: Int) = ofTotalSeconds(hours * 3600)
    }
}

enum class ChronoUnit {
    NANOS, MILLIS, SECONDS, MINUTES, HOURS, DAYS, WEEKS, MONTHS, YEARS;

    fun between(start: Temporal, end: Temporal): Long = when (this) {
        DAYS -> when {
            start is LocalDate && end is LocalDate -> end.toEpochDay() - start.toEpochDay()
            start is ZonedDateTime && end is ZonedDateTime -> daysBetween(start.toLocalDateTime(), end.withZoneSameInstant(start.zone).toLocalDateTime())
            start is LocalDateTime && end is LocalDateTime -> daysBetween(start, end)
            else -> Duration.between(start, end).seconds / 86_400
        }
        WEEKS -> DAYS.between(start, end) / 7
        MONTHS -> monthsBetween(start, end)
        YEARS -> monthsBetween(start, end) / 12
        else -> {
            val d = Duration.between(start, end)
            when (this) {
                NANOS -> d.seconds * 1_000_000_000 + d.nano
                MILLIS -> d.toMillis()
                SECONDS -> d.seconds
                MINUTES -> d.toMinutes()
                else -> d.toHours()
            }
        }
    }

    private fun daysBetween(a: LocalDateTime, b: LocalDateTime): Long {
        var days = b.date.toEpochDay() - a.date.toEpochDay()
        if (days > 0 && b.time.toNanoOfDay() < a.time.toNanoOfDay()) days--
        else if (days < 0 && b.time.toNanoOfDay() > a.time.toNanoOfDay()) days++
        return days
    }

    private fun monthsBetween(start: Temporal, end: Temporal): Long {
        fun parts(t: Temporal): Pair<Long, Long> = when (t) {
            is LocalDate -> (t.year * 12L + t.monthValue - 1) to t.dayOfMonth.toLong()
            is YearMonth -> (t.year * 12L + t.monthValue - 1) to 1L
            is LocalDateTime -> (t.year * 12L + t.monthValue - 1) to t.dayOfMonth.toLong()
            is ZonedDateTime -> (t.year * 12L + t.monthValue - 1) to t.dayOfMonth.toLong()
            else -> error("Months between $t")
        }
        val (m1, d1) = parts(start)
        val (m2, d2) = parts(end)
        var months = m2 - m1
        if (months > 0 && d2 < d1) months-- else if (months < 0 && d2 > d1) months++
        return months
    }
}

class LocalDate private constructor(private val epochDay: Long) : Temporal, Comparable<LocalDate> {
    val year: Int
    val monthValue: Int
    val dayOfMonth: Int

    init {
        // Days to civil date (Howard Hinnant's algorithm).
        val z = epochDay + 719_468
        val era = floorDiv(z, 146_097)
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        year = (yoe + era * 400 + if (m <= 2) 1 else 0).toInt()
        monthValue = m.toInt()
        dayOfMonth = d.toInt()
    }

    val month: Month get() = Month.of(monthValue)
    val dayOfWeek: DayOfWeek get() = DayOfWeek.entries[floorMod(epochDay + 3, 7L).toInt()]
    val dayOfYear: Int get() = (epochDay - of(year, 1, 1).epochDay + 1).toInt()
    val isLeapYear: Boolean get() = isLeap(year)

    fun lengthOfMonth(): Int = month.length(isLeap(year))
    fun lengthOfYear(): Int = if (isLeap(year)) 366 else 365

    fun toEpochDay(): Long = epochDay
    fun plusDays(days: Long): LocalDate = if (days == 0L) this else LocalDate(epochDay + days)
    fun minusDays(days: Long): LocalDate = plusDays(-days)
    fun plusWeeks(weeks: Long): LocalDate = plusDays(weeks * 7)
    fun minusWeeks(weeks: Long): LocalDate = plusDays(-weeks * 7)
    fun plusMonths(months: Long): LocalDate {
        if (months == 0L) return this
        val total = year * 12L + (monthValue - 1) + months
        val y = floorDiv(total, 12).toInt()
        val m = floorMod(total, 12).toInt() + 1
        return of(y, m, minOf(dayOfMonth, Month.of(m).length(isLeap(y))))
    }
    fun minusMonths(months: Long): LocalDate = plusMonths(-months)
    fun plusYears(years: Long): LocalDate = plusMonths(years * 12)
    fun minusYears(years: Long): LocalDate = plusMonths(-years * 12)
    fun plus(amount: Long, unit: ChronoUnit): LocalDate = when (unit) {
        ChronoUnit.DAYS -> plusDays(amount)
        ChronoUnit.WEEKS -> plusWeeks(amount)
        ChronoUnit.MONTHS -> plusMonths(amount)
        ChronoUnit.YEARS -> plusYears(amount)
        else -> error("Unsupported unit $unit")
    }
    fun minus(amount: Long, unit: ChronoUnit): LocalDate = plus(-amount, unit)
    fun withDayOfMonth(day: Int): LocalDate = of(year, monthValue, day)
    fun withMonth(month: Int): LocalDate = of(year, month, minOf(dayOfMonth, Month.of(month).length(isLeap(year))))
    fun withYear(y: Int): LocalDate = of(y, monthValue, minOf(dayOfMonth, month.length(isLeap(y))))
    fun withDayOfYear(day: Int): LocalDate = of(year, 1, 1).plusDays(day - 1L)

    fun isBefore(other: LocalDate) = epochDay < other.epochDay
    fun isAfter(other: LocalDate) = epochDay > other.epochDay
    fun isEqual(other: LocalDate) = epochDay == other.epochDay
    override fun compareTo(other: LocalDate): Int = epochDay.compareTo(other.epochDay)
    fun until(end: LocalDate, unit: ChronoUnit): Long = unit.between(this, end)

    fun atStartOfDay(): LocalDateTime = LocalDateTime(this, LocalTime.MIDNIGHT)
    fun atStartOfDay(zone: ZoneId): ZonedDateTime = atStartOfDay().atZone(zone)
    fun atTime(time: LocalTime): LocalDateTime = LocalDateTime(this, time)
    fun atTime(hour: Int, minute: Int): LocalDateTime = LocalDateTime(this, LocalTime.of(hour, minute))
    fun atTime(hour: Int, minute: Int, second: Int): LocalDateTime = LocalDateTime(this, LocalTime.of(hour, minute, second))

    fun format(formatter: DateTimeFormatter): String = formatter.format(this)

    override fun equals(other: Any?): Boolean = other is LocalDate && other.epochDay == epochDay
    override fun hashCode(): Int = epochDay.hashCode()
    /** ISO form, 2026-11-28. */
    override fun toString(): String =
        "${year.toString().padStart(4, '0')}-${monthValue.toString().padStart(2, '0')}-${dayOfMonth.toString().padStart(2, '0')}"

    companion object {
        val MIN: LocalDate = LocalDate(-365_243_219_162L)
        val MAX: LocalDate = LocalDate(365_241_780_471L)
        val EPOCH: LocalDate = LocalDate(0)

        internal fun isLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

        fun of(year: Int, month: Int, day: Int): LocalDate {
            require(month in 1..12) { "Invalid month $month" }
            require(day in 1..Month.of(month).length(isLeap(year))) { "Invalid date $year-$month-$day" }
            val y = (if (month <= 2) year - 1 else year).toLong()
            val era = floorDiv(y, 400)
            val yoe = y - era * 400
            val mp = (month + 9) % 12
            val doy = (153 * mp + 2) / 5 + day - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return LocalDate(era * 146_097 + doe - 719_468)
        }
        fun of(year: Int, month: Month, day: Int): LocalDate = of(year, month.value, day)
        fun ofEpochDay(day: Long): LocalDate = LocalDate(day)
        fun ofYearDay(year: Int, dayOfYear: Int): LocalDate = of(year, 1, 1).plusDays(dayOfYear - 1L)
        fun now(): LocalDate = now(ZoneId.systemDefault())
        fun now(zone: ZoneId): LocalDate = ZonedDateTime.now(zone).toLocalDate()

        /** Reads 2026-11-28. Throws on anything else, as java.time does. */
        fun parse(text: CharSequence): LocalDate {
            val s = text.toString().trim()
            val m = Regex("""^(-?\d{4,})-(\d{2})-(\d{2})$""").find(s) ?: throw DateTimeParseException("Text '$s' could not be parsed")
            return try {
                of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            } catch (e: IllegalArgumentException) {
                throw DateTimeParseException("Text '$s' could not be parsed: ${e.message}")
            }
        }
        fun parse(text: CharSequence, formatter: DateTimeFormatter): LocalDate = parse(text)
    }
}

class DateTimeParseException(message: String) : IllegalArgumentException(message)
typealias DateTimeException = IllegalArgumentException

class LocalTime private constructor(private val nanoOfDay: Long) : Temporal, Comparable<LocalTime> {
    val hour: Int get() = (nanoOfDay / 3_600_000_000_000L).toInt()
    val minute: Int get() = (nanoOfDay / 60_000_000_000L % 60).toInt()
    val second: Int get() = (nanoOfDay / 1_000_000_000L % 60).toInt()
    val nano: Int get() = (nanoOfDay % 1_000_000_000L).toInt()

    fun toSecondOfDay(): Int = (nanoOfDay / 1_000_000_000L).toInt()
    fun toNanoOfDay(): Long = nanoOfDay
    fun plusSeconds(s: Long) = LocalTime(floorMod(nanoOfDay + s * 1_000_000_000L, NANOS_PER_DAY))
    fun plusMinutes(m: Long) = plusSeconds(m * 60)
    fun minusMinutes(m: Long) = plusSeconds(-m * 60)
    fun plusHours(h: Long) = plusSeconds(h * 3600)
    fun minusHours(h: Long) = plusSeconds(-h * 3600)
    fun withHour(h: Int) = of(h, minute, second)
    fun withMinute(m: Int) = of(hour, m, second)
    fun withSecond(s: Int) = of(hour, minute, s)
    fun withNano(n: Int) = LocalTime(nanoOfDay - nano + n)
    fun truncatedTo(unit: ChronoUnit): LocalTime = when (unit) {
        ChronoUnit.MINUTES -> of(hour, minute)
        ChronoUnit.HOURS -> of(hour, 0)
        ChronoUnit.SECONDS -> of(hour, minute, second)
        ChronoUnit.DAYS -> MIDNIGHT
        else -> this
    }
    fun isBefore(other: LocalTime) = nanoOfDay < other.nanoOfDay
    fun isAfter(other: LocalTime) = nanoOfDay > other.nanoOfDay
    override fun compareTo(other: LocalTime): Int = nanoOfDay.compareTo(other.nanoOfDay)
    fun atDate(date: LocalDate) = LocalDateTime(date, this)
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)

    override fun equals(other: Any?): Boolean = other is LocalTime && other.nanoOfDay == nanoOfDay
    override fun hashCode(): Int = nanoOfDay.hashCode()
    override fun toString(): String {
        val base = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
        return if (second == 0 && nano == 0) base else "$base:${second.toString().padStart(2, '0')}"
    }

    companion object {
        internal const val NANOS_PER_DAY = 86_400_000_000_000L
        val MIDNIGHT = LocalTime(0)
        val MIN = MIDNIGHT
        val NOON = LocalTime(12 * 3_600_000_000_000L)
        val MAX = LocalTime(NANOS_PER_DAY - 1)
        fun of(hour: Int, minute: Int, second: Int = 0, nano: Int = 0): LocalTime {
            require(hour in 0..23 && minute in 0..59 && second in 0..59) { "Invalid time $hour:$minute:$second" }
            return LocalTime(hour * 3_600_000_000_000L + minute * 60_000_000_000L + second * 1_000_000_000L + nano)
        }
        fun ofSecondOfDay(s: Long) = LocalTime(floorMod(s, 86_400L) * 1_000_000_000L)
        fun ofNanoOfDay(n: Long) = LocalTime(n)
        fun now(): LocalTime = ZonedDateTime.now().toLocalTime()
        fun now(zone: ZoneId): LocalTime = ZonedDateTime.now(zone).toLocalTime()
        fun parse(text: CharSequence): LocalTime {
            val p = text.toString().trim().split(":")
            return try {
                of(p[0].toInt(), p.getOrElse(1) { "0" }.toInt(), p.getOrNull(2)?.substringBefore('.')?.toInt() ?: 0)
            } catch (e: Exception) {
                throw DateTimeParseException("Text '$text' could not be parsed")
            }
        }
    }
}

class LocalDateTime(val date: LocalDate, val time: LocalTime) : Temporal, Comparable<LocalDateTime> {
    val year get() = date.year
    val monthValue get() = date.monthValue
    val month get() = date.month
    val dayOfMonth get() = date.dayOfMonth
    val dayOfWeek get() = date.dayOfWeek
    val dayOfYear get() = date.dayOfYear
    val hour get() = time.hour
    val minute get() = time.minute
    val second get() = time.second
    val nano get() = time.nano

    fun toLocalDate() = date
    fun toLocalTime() = time
    fun atZone(zone: ZoneId): ZonedDateTime = ZonedDateTime.ofLocal(this, zone)
    fun toInstant(offset: ZoneOffset): Instant = atZone(offset).toInstant()
    fun toEpochSecond(offset: ZoneOffset): Long = toInstant(offset).epochSecond

    private fun plusNanosTotal(n: Long): LocalDateTime {
        val total = time.toNanoOfDay() + n
        val days = floorDiv(total, LocalTime.NANOS_PER_DAY)
        return LocalDateTime(date.plusDays(days), LocalTime.ofNanoOfDay(floorMod(total, LocalTime.NANOS_PER_DAY)))
    }
    fun plusSeconds(s: Long) = plusNanosTotal(s * 1_000_000_000L)
    fun plusMinutes(m: Long) = plusSeconds(m * 60)
    fun minusMinutes(m: Long) = plusSeconds(-m * 60)
    fun plusHours(h: Long) = plusSeconds(h * 3600)
    fun minusHours(h: Long) = plusSeconds(-h * 3600)
    fun plusDays(d: Long) = LocalDateTime(date.plusDays(d), time)
    fun minusDays(d: Long) = LocalDateTime(date.minusDays(d), time)
    fun plusMonths(m: Long) = LocalDateTime(date.plusMonths(m), time)
    fun withHour(h: Int) = LocalDateTime(date, time.withHour(h))
    fun withMinute(m: Int) = LocalDateTime(date, time.withMinute(m))
    fun withSecond(s: Int) = LocalDateTime(date, time.withSecond(s))
    fun withNano(n: Int) = LocalDateTime(date, time.withNano(n))

    fun isBefore(other: LocalDateTime) = this < other
    fun isAfter(other: LocalDateTime) = this > other
    override fun compareTo(other: LocalDateTime): Int = date.compareTo(other.date).takeIf { it != 0 } ?: time.compareTo(other.time)
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    override fun equals(other: Any?) = other is LocalDateTime && other.date == date && other.time == time
    override fun hashCode() = date.hashCode() * 31 + time.hashCode()
    override fun toString() = "${date}T$time"

    companion object {
        fun of(date: LocalDate, time: LocalTime) = LocalDateTime(date, time)
        fun of(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int = 0) = LocalDateTime(LocalDate.of(y, m, d), LocalTime.of(h, min, s))
        fun now(): LocalDateTime = ZonedDateTime.now().toLocalDateTime()
        fun ofInstant(instant: Instant, zone: ZoneId): LocalDateTime = instant.atZone(zone).toLocalDateTime()
    }
}

class Instant private constructor(internal val k: KInstant) : Temporal, Comparable<Instant> {
    val epochSecond: Long get() = k.epochSeconds
    val nano: Int get() = k.nanosecondsOfSecond
    fun toEpochMilli(): Long = k.toEpochMilliseconds()
    fun atZone(zone: ZoneId): ZonedDateTime = ZonedDateTime(this, zone)
    fun plusSeconds(s: Long) = Instant(KInstant.fromEpochSeconds(k.epochSeconds + s, k.nanosecondsOfSecond))
    fun minusSeconds(s: Long) = plusSeconds(-s)
    fun plusMillis(ms: Long) = ofEpochMilli(toEpochMilli() + ms)
    fun minusMillis(ms: Long) = ofEpochMilli(toEpochMilli() - ms)
    fun plus(d: Duration) = plusMillis(d.toMillis())
    fun minus(d: Duration) = minusMillis(d.toMillis())
    fun isBefore(other: Instant) = k < other.k
    fun isAfter(other: Instant) = k > other.k
    override fun compareTo(other: Instant): Int = k.compareTo(other.k)
    override fun equals(other: Any?) = other is Instant && other.k == k
    override fun hashCode() = k.hashCode()
    override fun toString() = k.toString()

    companion object {
        val EPOCH = Instant(KInstant.fromEpochMilliseconds(0))
        fun now(): Instant = Instant(Clock.System.now())
        fun ofEpochMilli(ms: Long): Instant = Instant(KInstant.fromEpochMilliseconds(ms))
        fun ofEpochSecond(s: Long): Instant = Instant(KInstant.fromEpochSeconds(s, 0))
        fun ofEpochSecond(s: Long, nanos: Long): Instant = Instant(KInstant.fromEpochSeconds(s, nanos))
        fun parse(text: CharSequence): Instant = Instant(KInstant.parse(text.toString()))
        internal fun of(k: KInstant) = Instant(k)
    }
}

class ZonedDateTime internal constructor(private val instant: Instant, val zone: ZoneId) : Temporal, Comparable<ZonedDateTime> {
    private val local: LocalDateTime by lazy {
        val k = instant.k.toLocalDateTime(zone.tz)
        LocalDateTime(LocalDate.of(k.year, k.monthNumber, k.dayOfMonth), LocalTime.of(k.hour, k.minute, k.second, k.nanosecond))
    }

    val year get() = local.year
    val monthValue get() = local.monthValue
    val month get() = local.month
    val dayOfMonth get() = local.dayOfMonth
    val dayOfWeek get() = local.dayOfWeek
    val dayOfYear get() = local.dayOfYear
    val hour get() = local.hour
    val minute get() = local.minute
    val second get() = local.second
    val nano get() = local.nano
    val offset: ZoneOffset get() = ZoneOffset.ofTotalSeconds(zone.tz.offsetAt(instant.k).totalSeconds)

    fun toLocalDate(): LocalDate = local.date
    fun toLocalTime(): LocalTime = local.time
    fun toLocalDateTime(): LocalDateTime = local
    fun toInstant(): Instant = instant
    fun toEpochSecond(): Long = instant.epochSecond
    fun withZoneSameInstant(z: ZoneId) = ZonedDateTime(instant, z)
    /** The same time of day on another date. */
    fun with(date: LocalDate) = ofLocal(LocalDateTime(date, local.time), zone)
    fun with(time: LocalTime) = ofLocal(LocalDateTime(local.date, time), zone)
    fun withZoneSameLocal(z: ZoneId) = ofLocal(local, z)

    private fun local(transform: (LocalDateTime) -> LocalDateTime) = ofLocal(transform(local), zone)
    fun plusSeconds(s: Long) = ZonedDateTime(instant.plusSeconds(s), zone)
    fun minusSeconds(s: Long) = plusSeconds(-s)
    fun plusMinutes(m: Long) = plusSeconds(m * 60)
    fun minusMinutes(m: Long) = plusSeconds(-m * 60)
    fun plusHours(h: Long) = plusSeconds(h * 3600)
    fun minusHours(h: Long) = plusSeconds(-h * 3600)
    fun plusDays(d: Long) = local { it.plusDays(d) }
    fun minusDays(d: Long) = local { it.minusDays(d) }
    fun plusWeeks(w: Long) = local { it.plusDays(w * 7) }
    fun plusMonths(m: Long) = local { it.plusMonths(m) }
    fun minusMonths(m: Long) = local { it.plusMonths(-m) }
    fun plus(d: Duration) = ZonedDateTime(instant.plus(d), zone)
    fun minus(d: Duration) = ZonedDateTime(instant.minus(d), zone)
    fun withHour(h: Int) = local { it.withHour(h) }
    fun withMinute(m: Int) = local { it.withMinute(m) }
    fun withSecond(s: Int) = local { it.withSecond(s) }
    fun withNano(n: Int) = local { it.withNano(n) }
    fun truncatedTo(unit: ChronoUnit) = local { LocalDateTime(it.date, it.time.truncatedTo(unit)) }

    fun isBefore(other: ZonedDateTime) = instant.isBefore(other.instant)
    fun isAfter(other: ZonedDateTime) = instant.isAfter(other.instant)
    fun isEqual(other: ZonedDateTime) = instant == other.instant
    override fun compareTo(other: ZonedDateTime): Int = instant.compareTo(other.instant)
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    override fun equals(other: Any?) = other is ZonedDateTime && other.instant == instant && other.zone == zone
    override fun hashCode() = instant.hashCode() * 31 + zone.hashCode()
    override fun toString() = "$local[$zone]"

    companion object {
        fun now(): ZonedDateTime = now(ZoneId.systemDefault())
        fun now(zone: ZoneId): ZonedDateTime = ZonedDateTime(Instant.now(), zone)
        fun ofInstant(instant: Instant, zone: ZoneId) = ZonedDateTime(instant, zone)
        fun of(date: LocalDate, time: LocalTime, zone: ZoneId) = ofLocal(LocalDateTime(date, time), zone)
        fun of(ldt: LocalDateTime, zone: ZoneId) = ofLocal(ldt, zone)
        fun of(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int, nano: Int, zone: ZoneId) =
            ofLocal(LocalDateTime(LocalDate.of(y, m, d), LocalTime.of(h, min, s, nano)), zone)

        internal fun ofLocal(ldt: LocalDateTime, zone: ZoneId): ZonedDateTime {
            val k = KLocalDateTime(ldt.year, ldt.monthValue, ldt.dayOfMonth, ldt.hour, ldt.minute, ldt.second, ldt.nano)
            return ZonedDateTime(Instant.of(k.toInstant(zone.tz)), zone)
        }
    }
}

class Duration private constructor(val seconds: Long, val nano: Int) : Comparable<Duration> {
    fun toMillis(): Long = seconds * 1000 + nano / 1_000_000
    fun toNanos(): Long = seconds * 1_000_000_000 + nano
    fun toMinutes(): Long = seconds / 60
    fun toHours(): Long = seconds / 3600
    fun toDays(): Long = seconds / 86_400
    fun toSeconds(): Long = seconds
    fun toMinutesPart(): Int = (toMinutes() % 60).toInt()
    fun toSecondsPart(): Int = (seconds % 60).toInt()
    val isNegative: Boolean get() = seconds < 0 || (seconds == 0L && nano < 0)
    val isZero: Boolean get() = seconds == 0L && nano == 0
    fun plus(o: Duration) = ofNanos(toNanos() + o.toNanos())
    fun minus(o: Duration) = ofNanos(toNanos() - o.toNanos())
    fun negated() = ofNanos(-toNanos())
    fun dividedBy(divisor: Long) = ofNanos(toNanos() / divisor)
    fun multipliedBy(factor: Long) = ofNanos(toNanos() * factor)
    fun abs() = if (isNegative) negated() else this
    override fun compareTo(other: Duration): Int = toNanos().compareTo(other.toNanos())
    override fun equals(other: Any?) = other is Duration && other.toNanos() == toNanos()
    override fun hashCode() = toNanos().hashCode()

    companion object {
        val ZERO = Duration(0, 0)
        fun ofNanos(n: Long) = Duration(floorDiv(n, 1_000_000_000L), floorMod(n, 1_000_000_000L).toInt())
        fun ofMillis(ms: Long) = ofNanos(ms * 1_000_000)
        fun ofSeconds(s: Long) = Duration(s, 0)
        fun ofMinutes(m: Long) = Duration(m * 60, 0)
        fun ofHours(h: Long) = Duration(h * 3600, 0)
        fun ofDays(d: Long) = Duration(d * 86_400, 0)
        fun between(start: Temporal, end: Temporal): Duration = ofNanos(nanosOf(end) - nanosOf(start))

        private fun nanosOf(t: Temporal): Long = when (t) {
            is Instant -> t.epochSecond * 1_000_000_000 + t.nano
            is ZonedDateTime -> nanosOf(t.toInstant())
            is LocalTime -> t.toNanoOfDay()
            is LocalDateTime -> t.date.toEpochDay() * LocalTime.NANOS_PER_DAY + t.time.toNanoOfDay()
            else -> error("Duration between $t")
        }
    }
}

class YearMonth private constructor(val year: Int, val monthValue: Int) : Temporal, Comparable<YearMonth> {
    val month: Month get() = Month.of(monthValue)
    fun lengthOfMonth(): Int = month.length(LocalDate.isLeap(year))
    fun atDay(day: Int): LocalDate = LocalDate.of(year, monthValue, day)
    fun atEndOfMonth(): LocalDate = atDay(lengthOfMonth())
    fun plusMonths(m: Long): YearMonth {
        val total = year * 12L + monthValue - 1 + m
        return YearMonth(floorDiv(total, 12).toInt(), floorMod(total, 12).toInt() + 1)
    }
    fun minusMonths(m: Long) = plusMonths(-m)
    fun plusYears(y: Long) = plusMonths(y * 12)
    fun minusYears(y: Long) = plusMonths(-y * 12)
    fun isBefore(other: YearMonth) = this < other
    fun isAfter(other: YearMonth) = this > other
    override fun compareTo(other: YearMonth): Int = (year * 12 + monthValue).compareTo(other.year * 12 + other.monthValue)
    fun format(formatter: DateTimeFormatter): String = formatter.format(this)
    override fun equals(other: Any?) = other is YearMonth && other.year == year && other.monthValue == monthValue
    override fun hashCode() = year * 12 + monthValue
    override fun toString() = "${year.toString().padStart(4, '0')}-${monthValue.toString().padStart(2, '0')}"

    companion object {
        fun of(year: Int, month: Int): YearMonth {
            require(month in 1..12) { "Invalid month $month" }
            return YearMonth(year, month)
        }
        fun of(year: Int, month: Month) = of(year, month.value)
        fun now(): YearMonth = from(LocalDate.now())
        fun from(date: Temporal): YearMonth = when (date) {
            is LocalDate -> YearMonth(date.year, date.monthValue)
            is LocalDateTime -> YearMonth(date.year, date.monthValue)
            is ZonedDateTime -> YearMonth(date.year, date.monthValue)
            is YearMonth -> date
            else -> error("YearMonth from $date")
        }
        fun parse(text: CharSequence): YearMonth {
            val m = Regex("""^(-?\d{4,})-(\d{2})$""").find(text.toString().trim()) ?: throw DateTimeParseException("Text '$text' could not be parsed")
            return of(m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
    }
}

class WeekFields private constructor(val firstDayOfWeek: DayOfWeek) {
    companion object {
        /** Sunday first where that is the custom, Saturday in much of the Arab world, Monday elsewhere. */
        fun of(locale: Locale): WeekFields = WeekFields(
            when (locale.country.uppercase()) {
                "US", "CA", "MX", "BR", "JP", "KR", "TW", "HK", "IL", "PH", "ZA", "IN", "PK", "SA", "ID", "KE", "NG", "GH" -> DayOfWeek.SUNDAY
                "AE", "BH", "DZ", "EG", "IQ", "JO", "KW", "LY", "OM", "QA", "SD", "SY", "AF", "IR" -> DayOfWeek.SATURDAY
                else -> DayOfWeek.MONDAY
            },
        )
        val ISO = WeekFields(DayOfWeek.MONDAY)
    }
}

/**
 * Formats dates and times with java.time pattern letters (y M d E H h m s a and quoted text),
 * or in the usual English styles.
 */
class DateTimeFormatter private constructor(private val pattern: String) {
    fun withLocale(locale: Locale): DateTimeFormatter = this
    fun withZone(zone: ZoneId): DateTimeFormatter = DateTimeFormatter(pattern).also { it.zone = zone }
    private var zone: ZoneId? = null

    fun format(t: Temporal): String {
        var date: LocalDate? = null
        var time: LocalTime? = null
        when (t) {
            is LocalDate -> date = t
            is LocalTime -> time = t
            is LocalDateTime -> { date = t.date; time = t.time }
            is ZonedDateTime -> { date = t.toLocalDate(); time = t.toLocalTime() }
            is Instant -> { val z = t.atZone(zone ?: ZoneOffset.UTC); date = z.toLocalDate(); time = z.toLocalTime() }
            is YearMonth -> date = t.atDay(1)
        }
        val out = StringBuilder()
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            if (c == '\'') {
                val end = pattern.indexOf('\'', i + 1).let { if (it < 0) pattern.length else it }
                if (end == i + 1) out.append('\'') else out.append(pattern, i + 1, end)
                i = end + 1
                continue
            }
            if (!c.isLetter()) { out.append(c); i++; continue }
            var n = 1
            while (i + n < pattern.length && pattern[i + n] == c) n++
            i += n
            fun d() = date ?: error("No date to format with '$c'")
            fun tm() = time ?: error("No time to format with '$c'")
            when (c) {
                'y', 'u' -> { val y = d().year; out.append(if (n == 2) (y % 100).toString().padStart(2, '0') else y.toString().padStart(n, '0')) }
                'M', 'L' -> out.append(
                    when {
                        n >= 4 -> d().month.getDisplayName(TextStyle.FULL)
                        n == 3 -> d().month.getDisplayName(TextStyle.SHORT)
                        else -> d().monthValue.toString().padStart(n, '0')
                    },
                )
                'd' -> out.append(d().dayOfMonth.toString().padStart(n, '0'))
                'D' -> out.append(d().dayOfYear.toString().padStart(n, '0'))
                'E', 'e', 'c' -> out.append(if (n >= 4) d().dayOfWeek.getDisplayName(TextStyle.FULL) else d().dayOfWeek.getDisplayName(TextStyle.SHORT))
                'H' -> out.append(tm().hour.toString().padStart(n, '0'))
                'k' -> out.append((if (tm().hour == 0) 24 else tm().hour).toString().padStart(n, '0'))
                'h' -> out.append((if (tm().hour % 12 == 0) 12 else tm().hour % 12).toString().padStart(n, '0'))
                'K' -> out.append((tm().hour % 12).toString().padStart(n, '0'))
                'm' -> out.append(tm().minute.toString().padStart(n, '0'))
                's' -> out.append(tm().second.toString().padStart(n, '0'))
                'S' -> out.append(tm().nano.toString().padStart(9, '0').take(n))
                'a' -> out.append(if (tm().hour < 12) "AM" else "PM")
                else -> out.append(c.toString().repeat(n))
            }
        }
        return out.toString()
    }

    companion object {
        fun ofPattern(pattern: String): DateTimeFormatter = DateTimeFormatter(pattern)
        fun ofPattern(pattern: String, locale: Locale): DateTimeFormatter = DateTimeFormatter(pattern)
        fun ofLocalizedDate(style: FormatStyle): DateTimeFormatter = DateTimeFormatter(datePattern(style))
        fun ofLocalizedTime(style: FormatStyle): DateTimeFormatter = DateTimeFormatter(if (style == FormatStyle.SHORT) "h:mm a" else "h:mm:ss a")
        fun ofLocalizedDateTime(style: FormatStyle): DateTimeFormatter = ofLocalizedDateTime(style, style)
        fun ofLocalizedDateTime(dateStyle: FormatStyle, timeStyle: FormatStyle): DateTimeFormatter =
            DateTimeFormatter(datePattern(dateStyle) + (if (dateStyle == FormatStyle.SHORT) ", " else " 'at' ") + if (timeStyle == FormatStyle.SHORT) "h:mm a" else "h:mm:ss a")
        val ISO_LOCAL_DATE = DateTimeFormatter("yyyy-MM-dd")
        val ISO_DATE = ISO_LOCAL_DATE

        private fun datePattern(style: FormatStyle) = when (style) {
            FormatStyle.FULL -> "EEEE, MMMM d, y"
            FormatStyle.LONG -> "MMMM d, y"
            FormatStyle.MEDIUM -> "MMM d, y"
            FormatStyle.SHORT -> "M/d/yy"
        }
    }
}
