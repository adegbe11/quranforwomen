package com.quranforwomen.app.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quranforwomen.app.ui.components.shareFile
import kotlinx.coroutines.delay
import platform.AVFAudio.AVAudioPlayer
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.play
import platform.AudioToolbox.AudioServicesPlaySystemSound
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.Foundation.NSBundle
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UniformTypeIdentifiers.UTTypePlainText
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** The controller on top, which is the one that can present another. */
internal fun topController(): UIViewController? {
    var top = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (top?.presentedViewController != null) top = top.presentedViewController
    return top
}

internal fun onMain(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)

/**
 * The status bar on iPhone. iOS asks the hosting view controller for its style and
 * whether it is hidden, so the Swift host reads these and is told to ask again on a change.
 */
object StatusBar {
    var onChange: () -> Unit = {}
    var lightIcons: Boolean = false
        set(value) { field = value; onChange() }
    var hidden: Boolean = false
        set(value) { field = value; onChange() }
}

@Composable
actual fun SystemStatusBarHidden(hidden: Boolean) {
    DisposableEffect(hidden) {
        StatusBar.hidden = hidden
        onDispose { StatusBar.hidden = false }
    }
}

@Composable
actual fun SystemBarIcons(light: Boolean) {
    val dark = com.quranforwomen.app.ui.theme.LocalDark.current
    DisposableEffect(light, dark) {
        StatusBar.lightIcons = light || dark
        onDispose { StatusBar.lightIcons = dark }
    }
}

@Composable
actual fun StatusBarIcons(light: Boolean) = SystemBarIcons(light)

@Composable
actual fun KeepScreenOn(on: Boolean) {
    DisposableEffect(on) {
        UIApplication.sharedApplication.idleTimerDisabled = on
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}

actual fun locationBlocked(context: PlatformContext): Boolean {
    val status = CLLocationManager().authorizationStatus
    return status == kCLAuthorizationStatusDenied || status == kCLAuthorizationStatusRestricted
}

@Composable
actual fun stableStatusBars(): WindowInsets = WindowInsets.statusBars

@Composable
actual fun stableNavigationBars(): WindowInsets = WindowInsets.navigationBars

// Files

@Composable
actual fun rememberSaveTextFile(mimeType: String, onDone: (Boolean) -> Unit): (name: String, text: String) -> Unit {
    val callback = rememberUpdatedState(onDone)
    val delegate = remember {
        object : NSObject(), UIDocumentPickerDelegateProtocol {
            override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
                callback.value(didPickDocumentsAtURLs.isNotEmpty())
            }

            override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = Unit
        }
    }
    return remember {
        { name: String, text: String ->
            // Written to the share folder first; the picker then copies it where she chooses.
            val file = File(File(IosContext.appCacheDir, "shared").apply { mkdirs() }, name)
            file.writeText(text)
            val picker = UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(file.path)), asCopy = true)
            picker.delegate = delegate
            topController()?.presentViewController(picker, animated = true, completion = null)
            Unit
        }
    }
}

@Composable
actual fun rememberOpenTextFile(onText: (String?) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onText)
    val delegate = remember {
        object : NSObject(), UIDocumentPickerDelegateProtocol {
            override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
                val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
                callback.value(url?.let { NSString.stringWithContentsOfURL(it, NSUTF8StringEncoding, null) })
            }

            override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = Unit
        }
    }
    return remember {
        {
            val picker = UIDocumentPickerViewController(
                forOpeningContentTypes = listOf(UTTypeJSON, UTTypePlainText, UTTypeData),
                asCopy = true,
            )
            picker.delegate = delegate
            topController()?.presentViewController(picker, animated = true, completion = null)
        }
    }
}

actual val needsExactAlarmPermission: Boolean = false

// Sounds

private fun bundled(name: String, ext: String): NSURL? =
    NSBundle.mainBundle.URLForResource(name, ext)

actual object Sounds {
    private var click: AVAudioPlayer? = null
    private var word: AVPlayer? = null

    actual fun prepareClick(context: PlatformContext) {
        if (click != null) return
        click = bundled("dhikr-click", "wav")?.let { AVAudioPlayer(contentsOfURL = it, error = null) }?.apply {
            volume = 0.7f
            prepareToPlay()
        }
    }

    actual fun click(context: PlatformContext) {
        prepareClick(context)
        click?.apply {
            currentTime = 0.0
            play()
        }
    }

    actual fun playWord(url: String) {
        val link = NSURL.URLWithString(url) ?: return
        word = AVPlayer(playerItem = AVPlayerItem(uRL = link)).also { it.play() }
    }
}

actual class PrayerSoundPlayer actual constructor(private val context: PlatformContext) {
    private var player: AVAudioPlayer? = null

    actual fun play(bell: Boolean): Long {
        stop()
        if (!bell) {
            // The phone's own tri-tone.
            AudioServicesPlaySystemSound(1007u)
            return 1200L
        }
        val p = bundled("prayer-bell", "wav")?.let { AVAudioPlayer(contentsOfURL = it, error = null) } ?: return 1200L
        player = p
        p.play()
        return (p.duration * 1000).toLong().takeIf { it > 0 } ?: 1200L
    }

    actual fun stop() {
        player?.stop()
        player = null
    }
}

actual fun PlatformContext.openCalendarFile(file: File) = shareFile(file, "text/calendar", "Add prayer times")

actual val appVersionName: String
    get() = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""

// Toast

internal object IosToast {
    var message by mutableStateOf<String?>(null)
    var serial by mutableStateOf(0)

    fun show(text: String) = onMain {
        message = text
        serial++
    }
}

/** What iOS draws over the app itself: the toast. */
@Composable
fun PlatformOverlay() {
    val message = IosToast.message ?: return
    LaunchedEffect(IosToast.serial) {
        delay(2_000)
        IosToast.message = null
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 110.dp), contentAlignment = Alignment.BottomCenter) {
        Text(
            message,
            color = Color.White, fontSize = 15.sp,
            modifier = Modifier.padding(horizontal = 32.dp).clip(RoundedCornerShape(22.dp))
                .background(Color(0xE6202024)).padding(horizontal = 18.dp, vertical = 11.dp),
        )
    }
}
