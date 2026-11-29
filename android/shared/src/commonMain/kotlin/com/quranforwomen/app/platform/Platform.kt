package com.quranforwomen.app.platform

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.datetime.Clock
import kotlin.uuid.Uuid

/**
 * What the shared code needs from the phone. On Android this is the Context itself;
 * on iPhone a single object. Everything Android or iOS specific sits behind the
 * expect declarations in this package.
 */
expect abstract class PlatformContext

/** The context the screens run in (the Activity on Android). */
val LocalPlatformContext = staticCompositionLocalOf<PlatformContext> { error("No platform context") }

/** The context that lives as long as the app. */
expect val PlatformContext.appContext: PlatformContext

/** True on iPhone. Lets a screen leave out what only Android has (home screen widgets, alarm permission). */
expect val isIos: Boolean

/** App private files that are backed up. */
expect val PlatformContext.appFilesDir: File
/** App private files that are never backed up (downloads that can be fetched again). */
expect val PlatformContext.appNoBackupDir: File
/** Files that may be cleared by the system. */
expect val PlatformContext.appCacheDir: File
/** Reads a text file bundled with the app (Android assets, the iPhone app bundle). */
expect fun PlatformContext.readAssetText(name: String): String

/** A named settings file. Same names and keys as the Android SharedPreferences, so data carries over. */
expect fun PlatformContext.prefsFile(name: String): SharedPreferences

/**
 * Where share cards are drawn. Android: a background thread. iPhone: the main thread, since the
 * iPhone text engine's font cache is shared with the screen and is not safe across threads.
 */
expect val cardDispatcher: CoroutineDispatcher

/** A dispatcher for disk and network work. */
expect val ioDispatcher: CoroutineDispatcher

fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()

/** A monotonic clock in milliseconds, for timing (never goes back). */
expect fun elapsedRealtime(): Long

fun newUuid(): String = Uuid.random().toString()

/** Blocking GET of a text body. Throws on a network error or a status other than 2xx. Call off the main thread. */
expect fun httpGetText(url: String, timeoutMs: Int = 20_000): String

/** Blocking download of a URL into a file. Throws on failure. Call off the main thread. */
expect fun httpDownload(url: String, target: File, timeoutMs: Int = 30_000)

/** Unicode canonical decomposition (NFD). */
expect fun nfd(text: String): String

object Normalizer {
    enum class Form { NFD, NFC, NFKD, NFKC }
    fun normalize(text: CharSequence, form: Form): String = nfd(text.toString())
}

/** The device language and region, for the few places that adapt to it. */
class Locale(val language: String, val country: String = "") {
    fun toLanguageTag(): String = if (country.isEmpty()) language else "$language-$country"
    override fun toString() = if (country.isEmpty()) language else "${language}_$country"

    companion object {
        val US = Locale("en", "US")
        val ENGLISH = Locale("en")
        val ROOT = Locale("")
        fun getDefault(): Locale {
            val parts = systemLocaleTag().replace('_', '-').split('-')
            val country = parts.drop(1).firstOrNull { it.length == 2 && it.all { c -> c.isLetter() } } ?: ""
            return Locale(parts.firstOrNull().orEmpty().lowercase(), country.uppercase())
        }
    }
}

/** The device locale as a BCP 47 tag, such as en-GB. */
expect fun systemLocaleTag(): String

/** A number with a fixed count of decimals, as String.format("%.2f") gives in English. */
fun Double.fixed(decimals: Int): String {
    var factor = 1.0
    repeat(decimals) { factor *= 10 }
    val scaled = kotlin.math.round(kotlin.math.abs(this) * factor).toLong()
    val sign = if (this < 0 && scaled != 0L) "-" else ""
    if (decimals == 0) return sign + scaled
    val f = factor.toLong()
    return sign + (scaled / f) + "." + (scaled % f).toString().padStart(decimals, '0')
}

fun Int.pad(width: Int): String = toString().padStart(width, '0')
fun Long.pad(width: Int): String = toString().padStart(width, '0')

fun toRadians(deg: Double): Double = deg / 180.0 * kotlin.math.PI
fun toDegrees(rad: Double): Double = rad * 180.0 / kotlin.math.PI
fun floorMod(a: Int, b: Int): Int = ((a % b) + b) % b
fun floorMod(a: Long, b: Long): Long = ((a % b) + b) % b
fun floorMod(a: Long, b: Int): Int = (((a % b) + b) % b).toInt()
