package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.LocalTime
import com.quranforwomen.app.time.ZonedDateTime

/**
 * Daily reminders added after the first two: one for the reading plan, one to write in the journal.
 * Each has its own request code and notification id, so turning one off never touches another.
 */
enum class GentleReminder(val requestCode: Int, val title: String, val body: String, val defaultMinutes: Int) {
    plan(140, "Reading plan", "Today's reading is ready whenever you are.", 7 * 60),
    journal(141, "Journal", "A few minutes to write, whenever you are ready.", 21 * 60),
    waterMorning(142, "Water", "Time for a glass of water.", 10 * 60),
    waterAfternoon(143, "Water", "Time for a glass of water.", 14 * 60),
    waterEvening(144, "Water", "Time for a glass of water.", 18 * 60),
}

/** Whether each of these reminders is on, and its time, in their own preferences file. */
class GentleReminderPrefs(context: PlatformContext) {
    private val sp = context.prefsFile("gentle_reminders")
    private val enabled: Map<GentleReminder, MutableState<Boolean>> =
        GentleReminder.entries.associateWith { mutableStateOf(sp.getBoolean("${it.name}.enabled", false)) }
    private val minutes: Map<GentleReminder, MutableIntState> =
        GentleReminder.entries.associateWith { mutableIntStateOf(sp.getInt("${it.name}.minutes", it.defaultMinutes)) }

    fun isOn(reminder: GentleReminder): Boolean = enabled.getValue(reminder).value

    fun setOn(reminder: GentleReminder, on: Boolean) {
        enabled.getValue(reminder).value = on
        sp.edit().putBoolean("${reminder.name}.enabled", on).apply()
    }

    fun minutes(reminder: GentleReminder): Int = minutes.getValue(reminder).intValue

    fun setMinutes(reminder: GentleReminder, value: Int) {
        minutes.getValue(reminder).intValue = value
        sp.edit().putInt("${reminder.name}.minutes", value).apply()
    }
}
