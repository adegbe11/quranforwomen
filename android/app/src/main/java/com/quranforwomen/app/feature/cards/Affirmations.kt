package com.quranforwomen.app.feature.cards

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.AppJson
import com.quranforwomen.app.data.VerseRef
import com.quranforwomen.app.data.arabicIndic
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.CardArt
import com.quranforwomen.app.ui.components.PrimaryButton
import com.quranforwomen.app.ui.components.TintedButton
import com.quranforwomen.app.ui.components.rememberHaptics
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** One affirmation: an exact phrase of the Saheeh International translation of one verse. */
@Serializable
data class Affirmation(val surah: Int, val ayah: Int, val text: String) {
    val ref: VerseRef get() = VerseRef(surah, ayah)
}

@Serializable
private data class AffirmationFile(val translation: String, val cards: List<Affirmation>)

/**
 * 365 affirmations from the Quran, one for each day of the year.
 * Each phrase was checked word for word against the translation (content/check_affirmations.py).
 */
object Affirmations {
    @Volatile private var cache: List<Affirmation>? = null

    fun all(context: Context): List<Affirmation> = cache ?: synchronized(this) {
        cache ?: runCatching {
            val text = context.assets.open("affirmations.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            AppJson.decodeFromString(AffirmationFile.serializer(), text).cards
        }.getOrDefault(emptyList()).also { cache = it }
    }

    /** Day 1 is the first of January. In a leap year the last day starts again from day 1. */
    fun dayIndex(date: LocalDate = LocalDate.now()): Int = (date.dayOfYear - 1) % 365

    fun reference(graph: AppGraph, a: Affirmation) = "${graph.quran.surah(a.surah).name} · ${a.surah}:${a.ayah}"

    /** Front: the affirmation. Back: the whole verse in Arabic with its translation. */
    fun render(context: Context, graph: AppGraph, a: Affirmation, day: Int, back: Boolean, width: Int): Bitmap =
        if (!back) CardArt.renderTileCard(context, "Day $day", null, a.text, reference(graph, a), width, large = true)
        else CardArt.renderTileCard(
            context, "The whole verse",
            "${graph.quran.text(a.ref)} ﴿${a.ayah.arabicIndic}﴾",
            graph.translations.text(a.ref),
            reference(graph, a), width,
        )
}

/** All 365 cards, opened at today's. Swipe for other days, tap a card for the whole verse. */
@Composable
fun AffirmationsScreen(startDay: Int? = null) {
    val graph = LocalGraph.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val cards = remember { Affirmations.all(context) }
    val start = (startDay ?: (Affirmations.dayIndex() + 1)) - 1
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (cards.size - 1).coerceAtLeast(0))) { cards.size }
    val flipped = remember { mutableStateMapOf<Int, Boolean>() }
    val page = pager.currentPage
    val current = cards.getOrNull(page)

    AppScreen(title = "Affirmations", spacing = Space.l) {
        item(key = "pager") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val px = with(LocalDensity.current) { (maxWidth - 96.dp).roundToPx() }
                HorizontalPager(
                    state = pager,
                    contentPadding = PaddingValues(horizontal = 48.dp),
                    pageSpacing = Space.s,
                ) { i ->
                    val a = cards[i]
                    FlipCard(
                        key = i, title = a.text, back = flipped[i] == true, widthPx = px,
                        render = { b, w -> Affirmations.render(context, graph, a, i + 1, b, w) },
                    ) { haptics.tick(); flipped[i] = flipped[i] != true }
                }
            }
        }
        item(key = "count") {
            Text(
                if (page == Affirmations.dayIndex()) "Today · day ${page + 1} of ${cards.size}" else "Day ${page + 1} of ${cards.size}",
                style = TextStyles.footnote, color = Ink.secondary,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        }
        item(key = "actions") {
            if (current != null) {
                val back = flipped[page] == true
                fun picture(save: Boolean) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.Default) { Affirmations.render(context, graph, current, page + 1, back, 1080) }
                        shareOrSave(context, bmp, "affirmation-day-${page + 1}", save)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    PrimaryButton("Share", onClick = { picture(save = false) })
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        TintedButton(if (back) "Show affirmation" else "Show whole verse", onClick = { flipped[page] = !back }, modifier = Modifier.weight(1f))
                        TintedButton("Save image", onClick = { picture(save = true) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
