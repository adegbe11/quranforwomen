package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

/** The gentle times offered during onboarding. */
enum class ReminderMoment(val title: String, val detail: String, val minutes: Int?) {
    morning("Morning", "Around 7:00 AM", 7 * 60),
    afternoon("Afternoon", "Around 1:00 PM", 13 * 60),
    evening("Evening", "Around 8:00 PM", 20 * 60),
    later("I'll decide later", "No reminder for now", null),
}

/** Two optional gentle reminders: a Quran moment, and evening remembrance. No streaks, no guilt. */
enum class ReminderKind(val id: Int, val title: String, val body: String) {
    quran(101, "A moment with the Quran", "Your verse for today is here whenever you are ready."),
    evening(102, "Evening remembrance", "A few calm minutes of evening duas and dhikr."),
}
