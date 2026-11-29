package com.quranforwomen.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.ComposeUIViewController
import com.quranforwomen.app.data.IosNotificationState
import com.quranforwomen.app.data.Notifications
import com.quranforwomen.app.data.PrayerAlarms
import com.quranforwomen.app.platform.IosContext
import com.quranforwomen.app.platform.appFilesDir
import com.quranforwomen.app.platform.LocalPlatformContext
import com.quranforwomen.app.platform.PlatformOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.UIKit.UIViewController

/** What the Swift app hands to the shared code: launch, links, notification buttons. */
object IosApp {
    private val graph by lazy { AppGraph.get(IosContext) }
    private var pendingLink by mutableStateOf<String?>(null)

    /** Called once at launch, before the first screen. */
    fun start() {
        // An uncaught error is written out in one short line (the full trace takes minutes to
        // symbolicate in a debug build, which freezes the screen first).
        @OptIn(kotlin.experimental.ExperimentalNativeApi::class)
        kotlin.native.setUnhandledExceptionHook { t ->
            var e: Throwable? = t
            val lines = mutableListOf<String>()
            while (e != null && lines.size < 6) { lines += e.toString(); e = e.cause }
            // Kept in a file, since the app ends before buffered output is written.
            runCatching {
                val file = com.quranforwomen.app.platform.File(IosContext.appFilesDir, "last-error.txt")
                file.writeText(lines.joinToString(" <- caused by "))
                // Then where it happened. Symbolicating takes a while in a debug build.
                file.writeText(lines.joinToString(" <- caused by ") + "\n\n" + t.stackTraceToString().lines().take(60).joinToString("\n"))
            }
        }
        Notifications.createChannels(IosContext)
        val g = graph
        // Read the bundled Quran and duas off the main thread while the launch screen shows.
        MainScope().launch {
            withContext(Dispatchers.IO) {
                g.quran
                g.content
            }
            g.contentReady.complete(Unit)
        }
    }

    /** quranforwomen:// links and tapped notifications. */
    fun open(link: String) {
        pendingLink = link
    }

    /** The "I prayed" button on a prayer notification. */
    fun prayed(prayer: String, timeMillis: Double) = PrayerAlarms.markPrayed(prayer, timeMillis.toLong())

    /** The app came to the front: notification permission may have changed in Settings. */
    fun becameActive() {
        IosNotificationState.refresh()
    }

    /**
     * For App Store screenshots from the simulator (debug builds, the -demo launch argument):
     * a returning reader in London, so every screen has something on it.
     */
    fun prepareDemo() {
        val g = graph
        g.prefs.hasOnboarded = true
        if (!g.prayer.hasLocation) g.prayer.setDemoLocation(51.5072, -0.1276, "London, United Kingdom")
    }

    fun viewController(): UIViewController = ComposeUIViewController {
        var ready by androidx.compose.runtime.remember { mutableStateOf(graph.contentReady.isCompleted) }
        LaunchedEffect(Unit) {
            graph.contentReady.await()
            ready = true
        }
        CompositionLocalProvider(LocalPlatformContext provides IosContext) {
            Box(Modifier.fillMaxSize().background(Color(0xFF064E3B))) {
                if (ready) {
                    QuranForWomenApp(graph, coldStart = true)
                    val link = pendingLink
                    LaunchedEffect(link) {
                        if (link != null) {
                            graph.prefs.hasOnboarded = true
                            graph.router.handle(link)
                            pendingLink = null
                        }
                    }
                }
                PlatformOverlay()
            }
        }
    }
}

/** Swift calls MainViewControllerKt.MainViewController(). */
fun MainViewController(): UIViewController = IosApp.viewController()
