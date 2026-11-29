package com.quranforwomen.app.platform

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily

/** Whether she set the phone to a 24 hour clock. */
expect fun is24HourClock(context: PlatformContext): Boolean

/** A clock time in the phone's own short format. */
expect fun shortTimeText(context: PlatformContext, epochMillis: Long): String

/** A date in the phone's own medium format, such as 28 Nov 2026. */
expect fun mediumDateText(context: PlatformContext, epochMillis: Long): String

/** The Umm al-Qura Hijri date in English, such as 18 Rabiʻ II 1448, or null. */
expect fun hijriDateText(epochMillis: Long): String?

/** True where a real blur can be drawn (Android 12 and later, every iPhone). */
expect val supportsBlur: Boolean

/** The part of a path between two fractions of its length, contour by contour, like SwiftUI's trim. */
expect fun trimPath(path: Path, from: Float, to: Float): Path

/** The Quran's Arabic face (Amiri Quran), bundled with the app. */
expect val quranFontFamily: FontFamily

/** The system's reduce motion (or animations off) setting. */
expect fun systemReducesMotion(context: PlatformContext): Boolean

/** A short message at the foot of the screen. */
expect fun PlatformContext.toast(message: String)

/** Saves a PNG to the photo library. Returns false if it could not. */
expect fun saveImageToPhotos(context: PlatformContext, png: ByteArray, name: String): Boolean

/** Opens a web page or another app's link. */
expect fun PlatformContext.openUrl(url: String)

/** A file size such as 4.2 MB. */
fun formatFileSize(bytes: Long): String {
    if (bytes < 1000) return "$bytes B"
    val units = listOf("kB", "MB", "GB", "TB")
    var value = bytes / 1000.0
    var i = 0
    while (value >= 1000 && i < units.lastIndex) { value /= 1000; i++ }
    val text = if (value < 10) value.fixed(1) else value.fixed(0)
    return "$text ${units[i]}"
}

/** 12,345 */
fun groupThousands(n: Int): String {
    val digits = kotlin.math.abs(n).toString()
    val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
    return if (n < 0) "-$grouped" else grouped
}

/** 1,234.50 */
fun Double.grouped(decimals: Int): String {
    val text = kotlin.math.abs(this).fixed(decimals)
    val whole = text.substringBefore('.')
    val frac = text.substringAfter('.', "")
    val g = whole.reversed().chunked(3).joinToString(",").reversed()
    return (if (this < 0 && text.any { it in '1'..'9' }) "-" else "") + g + if (frac.isEmpty()) "" else ".$frac"
}

/** Simple HTML (bold, italic, paragraphs, line breaks) as styled text. */
expect fun htmlText(html: String): androidx.compose.ui.text.AnnotatedString
