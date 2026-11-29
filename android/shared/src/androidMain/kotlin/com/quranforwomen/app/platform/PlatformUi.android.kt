package com.quranforwomen.app.platform

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.SoundPool
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.quranforwomen.app.shared.R
import com.quranforwomen.app.ui.components.shareFile
import com.quranforwomen.app.ui.theme.LocalDark

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
actual fun SystemStatusBarHidden(hidden: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(hidden) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hidden) controller.hide(WindowInsetsCompat.Type.statusBars())
            else controller.show(WindowInsetsCompat.Type.statusBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

@Composable
actual fun SystemBarIcons(light: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val dark = LocalDark.current
    DisposableEffect(light, dark) {
        val window = view.context.findActivity()?.window ?: return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !light
        controller.isAppearanceLightNavigationBars = !light
        // Leaving a dark screen hands the icons back to the app's normal colour for the theme.
        onDispose {
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
}

@Composable
actual fun StatusBarIcons(light: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val dark = LocalDark.current
    DisposableEffect(light, dark) {
        val window = view.context.findActivity()?.window ?: return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !light
        onDispose { controller.isAppearanceLightStatusBars = !dark }
    }
}

@Composable
actual fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

actual fun locationBlocked(context: PlatformContext): Boolean {
    val activity = context.findActivity() ?: return false
    return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
        !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
}

@Composable
actual fun rememberSaveTextFile(mimeType: String, onDone: (Boolean) -> Unit): (name: String, text: String) -> Unit {
    val context = LocalContext.current
    val pending = androidx.compose.runtime.remember { arrayOfNulls<String>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
        val text = pending[0]
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
        }.isSuccess
        onDone(ok)
    }
    return { name, text ->
        pending[0] = text
        launcher.launch(name)
    }
}

@Composable
actual fun rememberOpenTextFile(onText: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        onText(runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull())
    }
    return { launcher.launch(arrayOf("application/json", "*/*")) }
}

actual val needsExactAlarmPermission: Boolean get() = Build.VERSION.SDK_INT >= 31

actual object Sounds {
    private var pool: SoundPool? = null
    private var clickId = 0
    private var clickReady = false

    actual fun prepareClick(context: PlatformContext) {
        if (pool != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attributes).build()
        created.setOnLoadCompleteListener { _, _, status -> clickReady = status == 0 }
        clickId = created.load(context.applicationContext, R.raw.dhikr_click, 1)
        pool = created
    }

    actual fun click(context: PlatformContext) {
        prepareClick(context)
        if (clickReady) pool?.play(clickId, 0.7f, 0.7f, 1, 0, 1f)
    }

    private var wordPlayer: MediaPlayer? = null

    actual fun playWord(url: String) {
        wordPlayer?.release()
        wordPlayer = MediaPlayer().apply {
            setDataSource(url)
            setOnPreparedListener { it.start() }
            setOnCompletionListener { it.release(); if (wordPlayer === it) wordPlayer = null }
            setOnErrorListener { mp, _, _ -> mp.release(); if (wordPlayer === mp) wordPlayer = null; true }
            prepareAsync()
        }
    }
}

actual class PrayerSoundPlayer actual constructor(private val context: PlatformContext) {
    private var player: MediaPlayer? = null
    private var ringtone: Ringtone? = null

    actual fun play(bell: Boolean): Long {
        stop()
        return runCatching {
            if (bell) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val p = MediaPlayer.create(context, R.raw.prayer_bell, attrs, 0) ?: return@runCatching 1200L
                player = p
                p.setOnCompletionListener { it.release(); if (player === it) player = null }
                p.start()
                p.duration.toLong().takeIf { it > 0 } ?: 1200L
            } else {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ringtone = RingtoneManager.getRingtone(context, uri)?.also { it.play() }
                1200L
            }
        }.getOrDefault(1200L)
    }

    actual fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { ringtone?.stop() }
        ringtone = null
    }
}

actual fun PlatformContext.openCalendarFile(file: File) {
    // A calendar app opens the file directly; if none does, the share sheet offers other ways.
    val uri = FileProvider.getUriForFile(this, "$packageName.files", java.io.File(file.path))
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "text/calendar")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { startActivity(view) }.isFailure) shareFile(file, "text/calendar", "Add prayer times")
}

actual val appVersionName: String get() = AppVersion.name

/** Set by the app at launch from its BuildConfig. */
object AppVersion {
    var name: String = ""
}

@Composable
actual fun stableStatusBars(): androidx.compose.foundation.layout.WindowInsets =
    androidx.compose.foundation.layout.WindowInsets.statusBarsIgnoringVisibility

@Composable
actual fun stableNavigationBars(): androidx.compose.foundation.layout.WindowInsets =
    androidx.compose.foundation.layout.WindowInsets.navigationBarsIgnoringVisibility
