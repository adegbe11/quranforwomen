package com.quranforwomen.app.platform

import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.fromHtml
import com.quranforwomen.app.shared.R
import java.util.Date

actual fun is24HourClock(context: PlatformContext): Boolean = android.text.format.DateFormat.is24HourFormat(context)

actual fun shortTimeText(context: PlatformContext, epochMillis: Long): String =
    android.text.format.DateFormat.getTimeFormat(context).format(Date(epochMillis))

actual fun mediumDateText(context: PlatformContext, epochMillis: Long): String =
    android.text.format.DateFormat.getMediumDateFormat(context).format(Date(epochMillis))

actual fun hijriDateText(epochMillis: Long): String? = runCatching {
    val locale = android.icu.util.ULocale("en@calendar=islamic-umalqura")
    android.icu.text.SimpleDateFormat("d MMMM y", locale).format(Date(epochMillis))
}.getOrNull()

actual val supportsBlur: Boolean get() = Build.VERSION.SDK_INT >= 31

actual fun trimPath(path: Path, from: Float, to: Float): Path {
    val out = android.graphics.Path()
    val start = from.coerceIn(0f, 1f)
    val end = to.coerceIn(0f, 1f)
    if (end <= start) return out.asComposePath()
    val src = path.asAndroidPath()
    // A path made of several contours is measured contour by contour.
    val measure = android.graphics.PathMeasure(src, false)
    val lengths = mutableListOf<Float>()
    do { lengths += measure.length } while (measure.nextContour())
    val total = lengths.sum()
    val walk = android.graphics.PathMeasure(src, false)
    var walked = 0f
    for (len in lengths) {
        val s = (start * total - walked).coerceIn(0f, len)
        val e = (end * total - walked).coerceIn(0f, len)
        if (e > s) walk.getSegment(s, e, out, true)
        walked += len
        if (!walk.nextContour()) break
    }
    return out.asComposePath()
}

actual val quranFontFamily: FontFamily = FontFamily(Font(R.font.amiri_quran))

actual fun systemReducesMotion(context: PlatformContext): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

actual fun PlatformContext.toast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

actual fun saveImageToPhotos(context: PlatformContext, png: ByteArray, name: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$name-${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Quran for Women")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = runCatching { resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
    val written = runCatching {
        resolver.openOutputStream(uri)?.use { it.write(png); true } ?: false
    }.getOrDefault(false)
    if (!written) {
        runCatching { resolver.delete(uri, null, null) }
        return false
    }
    values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
    runCatching { resolver.update(uri, values, null, null) }
    return true
}

actual fun PlatformContext.openUrl(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

actual fun htmlText(html: String): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.AnnotatedString.fromHtml(html)
