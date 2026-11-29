package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.shared.R
import com.quranforwomen.app.time.Instant
import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.ZoneId
import com.quranforwomen.app.time.ZonedDateTime
import com.quranforwomen.app.time.DateTimeFormatter

/** Suhoor and iftar alarms, set one at a time like the prayer alarms, with their own request codes. */
actual object RamadanAlarms {
    const val ACTION = "com.quranforwomen.app.RAMADAN"
    private const val REQUEST = 640
    private const val EXTRA_MOMENT = "ramadan.moment"
    private const val EXTRA_AT = "ramadan.at"
    private const val EXTRA_FAJR = "ramadan.fajr"
    private const val NOTIFY_BASE = 1640

    private fun pending(context: PlatformContext, moment: RamadanMoment?, at: Long, fajr: Long): PendingIntent {
        val intent = Intent(context, RamadanReceiver::class.java).apply {
            action = ACTION
            moment?.let { putExtra(EXTRA_MOMENT, it.name) }
            putExtra(EXTRA_AT, at)
            putExtra(EXTRA_FAJR, fajr)
        }
        return PendingIntent.getBroadcast(context, REQUEST, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    actual fun scheduleNext(context: PlatformContext, store: FastingStore) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pending(context, null, 0, 0))
        val (moment, time) = store.nextReminder() ?: return
        val millis = time.toInstant().toEpochMilli()
        val fajr = if (moment == RamadanMoment.suhoor) millis + store.suhoorMinutes * 60_000L else 0L
        val intent = pending(context, moment, millis, fajr)
        runCatching {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
            } else {
                am.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60_000L, intent)
            }
        }
    }

    fun handle(context: PlatformContext, intent: Intent) {
        val graph = AppGraph.get(context)
        if (intent.action == ACTION) {
            val moment = RamadanMoment.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_MOMENT) }
            val at = intent.getLongExtra(EXTRA_AT, currentTimeMillis())
            val fajr = intent.getLongExtra(EXTRA_FAJR, 0L)
            // Dropped on rest days, and when it arrives more than half an hour late.
            if (moment != null && !graph.library.isResting && currentTimeMillis() - at < 30 * 60_000) {
                show(context, moment, at, fajr)
            }
        }
        graph.fasting.refreshReminders()
    }

    private fun show(context: PlatformContext, moment: RamadanMoment, at: Long, fajr: Long) {
        if (!Notifications.allowed(context)) return
        val is24 = android.text.format.DateFormat.is24HourFormat(context)
        val format = DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a", Locale.getDefault())
        val body = when (moment) {
            RamadanMoment.suhoor ->
                if (fajr > 0) "Fajr is at ${Instant.ofEpochMilli(fajr).atZone(ZoneId.systemDefault()).format(format)}."
                else "Fajr is coming soon."
            RamadanMoment.iftar -> "It is Maghrib time."
        }
        val notification = NotificationCompat.Builder(context, Notifications.CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF064E3B.toInt())
            .setContentTitle(moment.title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setWhen(at)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(Notifications.openAppIntent(context, 650 + moment.ordinal, "quranforwomen://today"))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFY_BASE + moment.ordinal, notification) }
    }
}

/** Fires the suhoor and iftar reminders, and sets them again after a restart, an update or a time zone change. */
class RamadanReceiver : BroadcastReceiver() {
    override fun onReceive(context: PlatformContext, intent: Intent) {
        RamadanAlarms.handle(context, intent)
    }
}
