package com.quranforwomen.app.platform

import androidx.compose.runtime.Composable

/** Hides the status bar while the Mushaf reads full screen. */
@Composable
expect fun SystemStatusBarHidden(hidden: Boolean)

/**
 * Saves text into a file she picks (Files on iPhone, the document picker on Android).
 * Returns a function taking the suggested file name and the text; [onDone] says whether it was saved.
 */
@Composable
expect fun rememberSaveTextFile(mimeType: String, onDone: (Boolean) -> Unit): (name: String, text: String) -> Unit

/** Lets her pick a file and hands back its text, or null if she cancelled or it could not be read. */
@Composable
expect fun rememberOpenTextFile(onText: (String?) -> Unit): () -> Unit

/** True on Android 12 and later, where on-time alarms need her permission. */
expect val needsExactAlarmPermission: Boolean

/** The app's sounds: the dhikr click, word audio, and the prayer sound previews. */
expect object Sounds {
    fun prepareClick(context: PlatformContext)
    fun click(context: PlatformContext)
    /** One short sound from the web, on a player of its own so the recitation queue is untouched. */
    fun playWord(url: String)
}

/** Plays the bell (or the phone's own notification sound) so she can hear it before choosing. */
expect class PrayerSoundPlayer(context: PlatformContext) {
    /** Plays and returns roughly how long it lasts, in milliseconds. */
    fun play(bell: Boolean): Long
    fun stop()
}

/** Opens a calendar file in a calendar app, or the share sheet if there is none. */
expect fun PlatformContext.openCalendarFile(file: File)

/** The app's version, such as 1.2.0. */
expect val appVersionName: String

/** Light (white) status and navigation bar icons while on a dark surface, such as the night sky. */
@Composable
expect fun SystemBarIcons(light: Boolean)

/** Light or dark status bar icons only; the navigation bar is left alone. */
@Composable
expect fun StatusBarIcons(light: Boolean)

/** Keeps the screen awake while [on]. */
@Composable
expect fun KeepScreenOn(on: Boolean)

/** True once she has said no to location for good, so only Settings can turn it back on. */
expect fun locationBlocked(context: PlatformContext): Boolean

/** The status bar's height even while it is hidden, so the page does not jump. */
@Composable
expect fun stableStatusBars(): androidx.compose.foundation.layout.WindowInsets

/** The navigation bar's height even while it is hidden. */
@Composable
expect fun stableNavigationBars(): androidx.compose.foundation.layout.WindowInsets
