package com.quranforwomen.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.lifecycleScope
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.quranforwomen.app.platform.LocalPlatformContext
import com.quranforwomen.app.widget.VerseWidget
import com.quranforwomen.app.widget.WidgetSync
import kotlinx.coroutines.launch

/** AppCompat is used only so the system biometric prompt can attach for the journal lock. */
class MainActivity : AppCompatActivity() {
    private val graph by lazy { AppGraph.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The emerald launch screen stays until the Quran text is loaded, so the main thread never waits on it.
        installSplashScreen().setKeepOnScreenCondition { !graph.contentReady.isCompleted }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // A cold start plays the splash once. Rotations and returning to the app do not.
        val coldStart = savedInstanceState == null
        handle(intent)
        if (graph.contentReady.isCompleted) show(coldStart)
        else lifecycleScope.launch { graph.contentReady.await(); show(coldStart) }
    }

    private fun show(coldStart: Boolean) {
        setContent {
            CompositionLocalProvider(LocalPlatformContext provides this) {
                QuranForWomenApp(
                    graph = graph,
                    coldStart = coldStart,
                    onVerseChanged = { VerseWidget.refresh(this) },
                    extras = { WidgetSync() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "quranforwomen") {
            graph.prefs.hasOnboarded = true
            graph.router.handle(data.toString())
        }
    }
}
