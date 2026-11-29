package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.shared.R
import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.LocalTime
import com.quranforwomen.app.time.ZonedDateTime

actual object GentleReminders {
    const val ACTION = "com.quranforwomen.app.GENTLE_REMINDER"
    private const val EXTRA = "gentle"

    private fun pending(context: PlatformContext, reminder: GentleReminder): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION
            putExtra(EXTRA, reminder.name)
        }
        return PendingIntent.getBroadcast(
            context, reminder.requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Sets the next daily reminder. The caller asks for notification permission first. */
    actual fun enable(context: PlatformContext, reminder: GentleReminder, minutes: Int) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val now = ZonedDateTime.now()
        var next = LocalDate.now().atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(now.zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val at = next.toInstant().toEpochMilli()
        val intent = pending(context, reminder)
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            // Without exact alarms the phone may deliver it a few minutes late.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    actual fun disable(context: PlatformContext, reminder: GentleReminder) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context, reminder))
    }

    /** Cancels the reminder and switches its setting off, for example when the plan ends. */
    actual fun turnOff(context: PlatformContext, reminder: GentleReminder) {
        disable(context, reminder)
        AppGraph.get(context).gentleReminders.setOn(reminder, false)
    }

    /** Re-sets every one of these reminders she has on, after a restart or an update. */
    actual fun restoreAll(context: PlatformContext) {
        val prefs = AppGraph.get(context).gentleReminders
        GentleReminder.entries.forEach { if (prefs.isOn(it)) enable(context, it, prefs.minutes(it)) }
    }

    /** Called by the reminder receiver: shows the reminder and sets tomorrow's. */
    fun handle(context: PlatformContext, intent: Intent) {
        val reminder = GentleReminder.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA) } ?: return
        val prefs = AppGraph.get(context).gentleReminders
        if (!prefs.isOn(reminder)) return
        show(context, reminder)
        enable(context, reminder, prefs.minutes(reminder))
    }

    private fun show(context: PlatformContext, reminder: GentleReminder) {
        if (!Notifications.allowed(context)) return
        val notification = NotificationCompat.Builder(context, Notifications.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF064E3B.toInt())
            .setContentTitle(reminder.title)
            .setContentText(reminder.body)
            .setAutoCancel(true)
            .setContentIntent(Notifications.openAppIntent(context, 500 + reminder.requestCode, "quranforwomen://today"))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(reminder.requestCode, notification) }
    }
}
