package com.quranforwomen.app.data

import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.platform.PlatformContext
import com.quranforwomen.app.platform.is24HourClock
import com.quranforwomen.app.platform.onMain
import com.quranforwomen.app.time.DateTimeFormatter
import com.quranforwomen.app.time.ZonedDateTime
import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationAction
import platform.UserNotifications.UNNotificationActionOptionNone
import platform.UserNotifications.UNNotificationCategory
import platform.UserNotifications.UNNotificationCategoryOptionNone
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

/** Whether she allows notifications, read from iOS at launch and on every return to the app. */
object IosNotificationState {
    var allowed: Boolean = false

    fun refresh() {
        UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { settings ->
            val status = settings?.authorizationStatus
            onMain {
                allowed = status == UNAuthorizationStatusAuthorized || status == UNAuthorizationStatusProvisional ||
                    status == UNAuthorizationStatusEphemeral
            }
        }
    }
}

private val center get() = UNUserNotificationCenter.currentNotificationCenter()

private const val PRAYER_CATEGORY = "PRAYER"
const val PRAYED_ACTION = "PRAYED"

/** Hands iOS one dated notification. [link] opens a screen when it is tapped. */
private fun add(
    id: String,
    title: String,
    body: String,
    at: ZonedDateTime,
    link: String,
    sound: UNNotificationSound? = UNNotificationSound.defaultSound,
    category: String? = null,
    extra: Map<String, Any> = emptyMap(),
) {
    val content = UNMutableNotificationContent().apply {
        setTitle(title)
        setBody(body)
        setSound(sound)
        category?.let { setCategoryIdentifier(it) }
        setUserInfo(mapOf<Any?, Any?>("link" to link) + extra.mapKeys { it.key as Any? })
    }
    val parts = NSDateComponents().apply {
        year = at.year.toLong(); month = at.monthValue.toLong(); day = at.dayOfMonth.toLong()
        hour = at.hour.toLong(); minute = at.minute.toLong(); second = at.second.toLong()
    }
    val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(parts, repeats = false)
    center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, content, trigger), withCompletionHandler = null)
}

/** A notification every day at the same time. */
private fun addDaily(id: String, title: String, body: String, minutes: Int, link: String) {
    val content = UNMutableNotificationContent().apply {
        setTitle(title)
        setBody(body)
        setSound(UNNotificationSound.defaultSound)
        setUserInfo(mapOf<Any?, Any?>("link" to link))
    }
    val parts = NSDateComponents().apply { hour = (minutes / 60).toLong(); minute = (minutes % 60).toLong() }
    val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(parts, repeats = true)
    center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, content, trigger), withCompletionHandler = null)
}

actual object Notifications {
    /** The "I prayed" button on prayer notifications. */
    actual fun createChannels(context: PlatformContext) {
        val prayed = UNNotificationAction.actionWithIdentifier(PRAYED_ACTION, "I prayed", UNNotificationActionOptionNone)
        val category = UNNotificationCategory.categoryWithIdentifier(
            PRAYER_CATEGORY, listOf(prayed), emptyList<String>(), UNNotificationCategoryOptionNone,
        )
        center.setNotificationCategories(setOf(category))
        IosNotificationState.refresh()
    }

    actual fun allowed(context: PlatformContext): Boolean = IosNotificationState.allowed
}

/** iPhone delivers notifications on the minute. */
actual fun canScheduleExact(context: PlatformContext): Boolean = true

actual object PrayerAlarms {
    /** iOS keeps 64 waiting notifications; prayers take the next two days, about ten. */
    private const val MAX = 12

    actual fun scheduleNext(context: PlatformContext, store: PrayerStore) {
        center.removePendingNotificationRequestsWithIdentifiers((0 until MAX).map { "prayer-$it" })
        var after = ZonedDateTime.now()
        val sound = if (store.sound == PrayerSound.bell) UNNotificationSound.soundNamed("prayer-bell.wav") else UNNotificationSound.defaultSound
        for (i in 0 until MAX) {
            val (prayer, time) = store.nextAlarm(after) ?: break
            add(
                "prayer-$i", "Time for ${prayer.title}", "Hayya 'ala as-salah. Come to prayer.", time,
                link = "quranforwomen://prayer", sound = sound, category = PRAYER_CATEGORY,
                extra = mapOf("prayer" to prayer.name, "time" to time.toInstant().toEpochMilli().toDouble()),
            )
            after = time.plusSeconds(1)
        }
    }

    /** The "I prayed" button: marks the prayer in her log for that day. */
    fun markPrayed(prayerName: String, timeMillis: Long) {
        val prayer = Prayer.entries.firstOrNull { it.name == prayerName } ?: return
        val day = com.quranforwomen.app.time.Instant.ofEpochMilli(timeMillis).atZone(com.quranforwomen.app.time.ZoneId.systemDefault()).toLocalDate()
        AppGraph.get(com.quranforwomen.app.platform.IosContext).library.setPrayed(prayer.name, day)
    }
}

actual object ReminderScheduler {
    private fun id(kind: ReminderKind) = "reminder-${kind.name}"

    actual fun enable(context: PlatformContext, minutes: Int, kind: ReminderKind) {
        disable(context, kind)
        val link = if (kind == ReminderKind.quran) "quranforwomen://today" else "quranforwomen://dhikr"
        addDaily(id(kind), kind.title, kind.body, minutes, link)
    }

    actual fun disable(context: PlatformContext, kind: ReminderKind) {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(id(kind)))
    }

    actual fun restoreAll(context: PlatformContext) {
        val prefs = AppGraph.get(context).prefs
        if (prefs.reminderEnabled) enable(context, prefs.reminderMinutes, ReminderKind.quran)
        if (prefs.eveningReminderEnabled) enable(context, prefs.eveningReminderMinutes, ReminderKind.evening)
    }
}

actual object GentleReminders {
    private fun id(reminder: GentleReminder) = "gentle-${reminder.name}"

    actual fun enable(context: PlatformContext, reminder: GentleReminder, minutes: Int) {
        disable(context, reminder)
        addDaily(id(reminder), reminder.title, reminder.body, minutes, "quranforwomen://today")
    }

    actual fun disable(context: PlatformContext, reminder: GentleReminder) {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(id(reminder)))
    }

    actual fun turnOff(context: PlatformContext, reminder: GentleReminder) {
        disable(context, reminder)
        AppGraph.get(context).gentleReminders.setOn(reminder, false)
    }

    actual fun restoreAll(context: PlatformContext) {
        val prefs = AppGraph.get(context).gentleReminders
        GentleReminder.entries.forEach { if (prefs.isOn(it)) enable(context, it, prefs.minutes(it)) }
    }
}

actual object RamadanAlarms {
    private const val MAX = 6

    actual fun scheduleNext(context: PlatformContext, store: FastingStore) {
        center.removePendingNotificationRequestsWithIdentifiers((0 until MAX).map { "ramadan-$it" })
        val format = DateTimeFormatter.ofPattern(if (is24HourClock(context)) "HH:mm" else "h:mm a")
        // Never AppGraph.get here: this runs while the graph is being built (FastingStore init).
        val prayer = store.prayer
        var after = ZonedDateTime.now()
        for (i in 0 until MAX) {
            val (moment, time) = store.nextReminder(after) ?: break
            val body = when (moment) {
                RamadanMoment.suhoor -> prayer.schedule(time.toLocalDate())?.time(Prayer.fajr)
                    ?.let { "Fajr is at ${it.format(format)}." } ?: "Fajr is coming soon."
                RamadanMoment.iftar -> "It is Maghrib time."
            }
            add("ramadan-$i", moment.title, body, time, link = "quranforwomen://today")
            after = time.plusSeconds(1)
        }
    }
}
