package com.quranforwomen.app

import com.quranforwomen.app.platform.*

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.quranforwomen.app.data.TranslationStore
import com.quranforwomen.app.feature.onboarding.OnboardingFlow
import com.quranforwomen.app.feature.splash.LaunchBloom
import com.quranforwomen.app.nav.LocalRouter
import com.quranforwomen.app.nav.MainScaffold
import com.quranforwomen.app.platform.SystemBarIcons
import com.quranforwomen.app.platform.quranFontFamily
import com.quranforwomen.app.ui.components.LocalUndo
import com.quranforwomen.app.ui.components.UndoState
import com.quranforwomen.app.ui.draw.CardFonts
import com.quranforwomen.app.ui.theme.LocalDark
import com.quranforwomen.app.ui.theme.QuranTheme

/**
 * The whole app, the same on Android and iPhone. The host provides LocalPlatformContext.
 * [onVerseChanged] lets Android redraw its home screen widgets; [extras] adds host only pieces.
 */
@Composable
fun QuranForWomenApp(
    graph: AppGraph,
    coldStart: Boolean,
    onVerseChanged: suspend () -> Unit = {},
    extras: @Composable () -> Unit = {},
) {
    QuranTheme(graph.prefs.appearance) {
        CompositionLocalProvider(
            LocalGraph provides graph,
            LocalRouter provides graph.router,
            LocalUndo provides remember { UndoState() },
        ) {
            AppRoot(coldStart, onVerseChanged)
            extras()
        }
    }
}

@Composable
private fun AppRoot(coldStart: Boolean, onVerseChanged: suspend () -> Unit) {
    val graph = LocalGraph.current
    val prefs = graph.prefs
    var launching by rememberSaveable { mutableStateOf(coldStart) }

    // Share cards lay out their text with the app's fonts.
    CardFonts.resolver = LocalFontFamilyResolver.current
    CardFonts.arabic = quranFontFamily

    SystemBarIcons(light = launching || (LocalDark.current && prefs.hasOnboarded))

    Box(Modifier.fillMaxSize()) {
        Crossfade(prefs.hasOnboarded, animationSpec = tween(500), label = "root") { onboarded ->
            if (onboarded) MainScaffold() else OnboardingFlow(onDone = { prefs.hasOnboarded = true })
        }
        if (launching) LaunchBloom { launching = false }
    }

    // The translation language is chosen during onboarding, so fetch it after that.
    LaunchedEffect(prefs.hasOnboarded) {
        if (prefs.hasOnboarded) {
            graph.translations.prepareSelected()
            onVerseChanged()
        }
    }
    LaunchedEffect(graph.translations.selectedState) {
        if (graph.translations.selectedState == TranslationStore.State.Ready) onVerseChanged()
    }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                // Keep the next prayer notification set.
                Lifecycle.Event.ON_RESUME -> graph.prayer.refreshNotifications()
                Lifecycle.Event.ON_STOP -> if (graph.journal.lockEnabled) {
                    graph.journal.relock()
                    // Close every private page, wherever it was opened from.
                    graph.router.closePrivatePages(cycleLocked = graph.cycle.locked)
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
