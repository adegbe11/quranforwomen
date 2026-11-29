package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import com.quranforwomen.app.platform.PlatformContext

/*
 * Reminders and prayer alerts. Android sets exact alarms and posts notifications from a
 * receiver; iPhone hands dated notifications to the system ahead of time.
 */

expect object Notifications {
    /** Android notification channels. Nothing to do on iPhone. */
    fun createChannels(context: PlatformContext)
    /** Whether notifications can be shown now. */
    fun allowed(context: PlatformContext): Boolean
}

/** True when alarms can fire on the exact minute. On Android 12 and later she can switch this off. */
expect fun canScheduleExact(context: PlatformContext): Boolean

expect object PrayerAlarms {
    /** Sets the next prayer alert (Android) or the coming days of them (iPhone). */
    fun scheduleNext(context: PlatformContext, store: PrayerStore)
}

expect object ReminderScheduler {
    fun enable(context: PlatformContext, minutes: Int, kind: ReminderKind)
    fun disable(context: PlatformContext, kind: ReminderKind)
    fun restoreAll(context: PlatformContext)
}

expect object GentleReminders {
    fun enable(context: PlatformContext, reminder: GentleReminder, minutes: Int)
    fun disable(context: PlatformContext, reminder: GentleReminder)
    fun turnOff(context: PlatformContext, reminder: GentleReminder)
    fun restoreAll(context: PlatformContext)
}

expect object RamadanAlarms {
    fun scheduleNext(context: PlatformContext, store: FastingStore)
}
