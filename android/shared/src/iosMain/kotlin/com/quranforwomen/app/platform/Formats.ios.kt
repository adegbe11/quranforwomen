package com.quranforwomen.app.platform

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asSkiaPath
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import platform.Foundation.NSBundle
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierIslamicUmmAlQura
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.currentLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.UIImageWriteToSavedPhotosAlbum

private fun date(epochMillis: Long) = NSDate.dateWithTimeIntervalSince1970(epochMillis / 1000.0)

actual fun is24HourClock(context: PlatformContext): Boolean {
    val format = NSDateFormatter.dateFormatFromTemplate("j", 0u, NSLocale.currentLocale) ?: return false
    return !format.contains('a')
}

actual fun shortTimeText(context: PlatformContext, epochMillis: Long): String = NSDateFormatter().run {
    dateStyle = NSDateFormatterNoStyle
    timeStyle = NSDateFormatterShortStyle
    stringFromDate(date(epochMillis))
}

actual fun mediumDateText(context: PlatformContext, epochMillis: Long): String = NSDateFormatter().run {
    dateStyle = NSDateFormatterMediumStyle
    timeStyle = NSDateFormatterNoStyle
    stringFromDate(date(epochMillis))
}

actual fun hijriDateText(epochMillis: Long): String? = runCatching {
    NSDateFormatter().run {
        calendar = NSCalendar(calendarIdentifier = NSCalendarIdentifierIslamicUmmAlQura)
        locale = NSLocale(localeIdentifier = "en")
        dateFormat = "d MMMM y"
        stringFromDate(date(epochMillis))
    }
}.getOrNull()

actual val supportsBlur: Boolean = true

actual fun trimPath(path: Path, from: Float, to: Float): Path {
    val out = org.jetbrains.skia.Path()
    val start = from.coerceIn(0f, 1f)
    val end = to.coerceIn(0f, 1f)
    if (end <= start) return out.asComposePath()
    val src = path.asSkiaPath()
    // A path made of several contours is measured contour by contour.
    val measure = org.jetbrains.skia.PathMeasure(src, false)
    val lengths = mutableListOf<Float>()
    do { lengths += measure.length } while (measure.nextContour())
    val total = lengths.sum()
    val walk = org.jetbrains.skia.PathMeasure(src, false)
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

actual val quranFontFamily: FontFamily by lazy {
    val path = NSBundle.mainBundle.pathForResource("AmiriQuran-Regular", "ttf")
    val bytes = path?.let { NSData.create(contentsOfFile = it)?.toByteArray() }
    if (bytes == null) FontFamily.Serif else FontFamily(Font("AmiriQuran", bytes))
}

actual fun systemReducesMotion(context: PlatformContext): Boolean = UIAccessibilityIsReduceMotionEnabled()

actual fun PlatformContext.toast(message: String) = IosToast.show(message)

actual fun saveImageToPhotos(context: PlatformContext, png: ByteArray, name: String): Boolean {
    val image = UIImage.imageWithData(png.toNSData()) ?: return false
    UIImageWriteToSavedPhotosAlbum(image, null, null, null)
    return true
}

actual fun PlatformContext.openUrl(url: String) {
    val link = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(link, emptyMap<Any?, Any>(), null)
}

/** Bold, italic, paragraphs and line breaks; every other tag is dropped. Entities are decoded. */
actual fun htmlText(html: String): AnnotatedString {
    val built = buildAnnotatedString {
    var bold = 0
    var italic = 0
    var i = 0
    val text = html.replace(Regex("\\s+"), " ")
    fun push(s: String) {
        if (s.isEmpty()) return
        val decoded = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'")
        val start = length
        append(decoded)
        if (bold > 0 || italic > 0) {
            addStyle(
                SpanStyle(
                    fontWeight = if (bold > 0) FontWeight.Bold else null,
                    fontStyle = if (italic > 0) FontStyle.Italic else null,
                ),
                start, length,
            )
        }
    }
    while (i < text.length) {
        val open = text.indexOf('<', i)
        if (open < 0) { push(text.substring(i)); break }
        push(text.substring(i, open))
        val close = text.indexOf('>', open)
        if (close < 0) { push(text.substring(open)); break }
        val tag = text.substring(open + 1, close).trim().lowercase()
        val name = tag.trimStart('/').substringBefore(' ').trimEnd('/')
        val closing = tag.startsWith("/")
        when (name) {
            "b", "strong" -> bold += if (closing) -1 else 1
            "i", "em" -> italic += if (closing) -1 else 1
            "br" -> append("\n")
            "p", "div" -> if (closing && length > 0) append("\n\n")
        }
        i = close + 1
    }
    }
    // No trailing blank lines.
    var end = built.length
    while (end > 0 && built.text[end - 1] == '\n') end--
    return built.subSequence(0, end)
}
