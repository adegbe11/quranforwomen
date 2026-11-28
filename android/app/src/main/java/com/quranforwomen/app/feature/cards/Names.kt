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
import com.quranforwomen.app.data.NameOfAllah
import com.quranforwomen.app.data.NamesOfAllah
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

object NameCards {
    private val invoke = VerseRef(7, 180)

    fun render(context: Context, graph: AppGraph, n: NameOfAllah, back: Boolean, width: Int): Bitmap =
        if (!back) CardArt.renderNameCard(context, n.arabic, n.transliteration, n.meaning, null, null, null, n.number, width)
        else CardArt.renderNameCard(
            context, null, n.transliteration, n.meaning,
            bodyArabic = "${graph.quran.text(invoke)} ﴿${invoke.ayah.arabicIndic}﴾",
            body = graph.translations.text(invoke),
            footnote = "Al-A'raf · 7:180",
            number = null, width = width,
        )
}

/** The 99 Names, opened at the Name of the day. */
@Composable
fun NamesScreen(start: Int? = null) {
    val graph = LocalGraph.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val names = NamesOfAllah.all
    val today = NamesOfAllah.ofTheDay().number - 1
    val pager = rememberPagerState(initialPage = ((start ?: (today + 1)) - 1).coerceIn(0, names.size - 1)) { names.size }
    val flipped = remember { mutableStateMapOf<Int, Boolean>() }
    val page = pager.currentPage
    val current = names[page]

    AppScreen(title = "99 Names of Allah", spacing = Space.l) {
        item(key = "pager") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val px = with(LocalDensity.current) { (maxWidth - 96.dp).roundToPx() }
                HorizontalPager(state = pager, contentPadding = PaddingValues(horizontal = 48.dp), pageSpacing = Space.s) { i ->
                    val n = names[i]
                    FlipCard(i, n.transliteration, flipped[i] == true, px, { b, w -> NameCards.render(context, graph, n, b, w) }) {
                        haptics.tick(); flipped[i] = flipped[i] != true
                    }
                }
            }
        }
        item(key = "count") {
            Text(
                if (page == today) "Name of the day · ${page + 1} of 99" else "${page + 1} of 99",
                style = TextStyles.footnote, color = Ink.secondary, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        }
        item(key = "actions") {
            val back = flipped[page] == true
            fun picture(save: Boolean) {
                scope.launch {
                    val bmp = withContext(Dispatchers.Default) { NameCards.render(context, graph, current, back, 1080) }
                    shareOrSave(context, bmp, "name-${current.number}", save)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                PrimaryButton("Share", onClick = { picture(false) })
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    TintedButton(if (back) "Show the Name" else "Turn over", onClick = { flipped[page] = !back }, modifier = Modifier.weight(1f))
                    TintedButton("Save image", onClick = { picture(true) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
