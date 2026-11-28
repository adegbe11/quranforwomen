package com.quranforwomen.app.feature.cards

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.ContentStore
import com.quranforwomen.app.data.VerseRef
import com.quranforwomen.app.data.arabicIndic
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.CardArt
import com.quranforwomen.app.ui.components.shareFile
import com.quranforwomen.app.ui.components.Chip
import com.quranforwomen.app.ui.components.PrimaryButton
import com.quranforwomen.app.ui.components.TintedButton
import com.quranforwomen.app.ui.components.pressable
import com.quranforwomen.app.ui.components.rememberHaptics
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** One card in the deck: a short surah, a few verses, or a dua. Text always comes from the app's own sources. */
data class DeckCard(
    val id: String,
    val title: String,
    val bandTitle: String,
    val bandIsArabic: Boolean,
    val subtitle: String,
    val arabic: String,
    val meaning: String?,
    val source: String,
    val isSurah: Boolean,
)

object Deck {
    /** Short surahs most women pray with, in the order they are usually learned. */
    private val surahIds = listOf(1, 112, 113, 114, 108, 103, 109, 110, 105, 106, 107, 111, 104, 102, 97, 95, 94, 93)

    fun cards(graph: AppGraph): List<DeckCard> {
        val quran = graph.quran
        val translations = graph.translations
        fun meaning(refs: List<VerseRef>): String? {
            val parts = refs.map { translations.text(it) ?: return null }
            return if (parts.size == 1) parts[0] else parts.mapIndexed { i, t -> "(${refs[i].ayah}) $t" }.joinToString(" ")
        }
        fun arabic(refs: List<VerseRef>) = refs.joinToString(" ") { "${quran.text(it)} ﴿${it.ayah.arabicIndic}﴾" }

        val surahs = surahIds.map { id ->
            val s = quran.surah(id)
            val refs = (1..s.verseCount).map { VerseRef(id, it) }
            val body = arabic(refs)
            DeckCard(
                id = "surah-$id", title = s.name, bandTitle = s.arabicName, bandIsArabic = true,
                subtitle = "Surah ${s.name} · ${s.meaning}",
                arabic = if (id == 1 || id == 9) body else "${quran.basmala}\n$body",
                meaning = meaning(refs), source = "Quran, surah $id", isSurah = true,
            )
        } + listOf(
            VerseCardSpec("ayat-al-kursi", "Ayat al-Kursi", "Al-Baqarah 2:255", listOf(VerseRef(2, 255))),
            VerseCardSpec("baqarah-end", "End of Al-Baqarah", "Al-Baqarah 2:285 to 286", listOf(VerseRef(2, 285), VerseRef(2, 286))),
        ).map { v ->
            DeckCard(
                id = v.id, title = v.title, bandTitle = quran.surah(2).arabicName, bandIsArabic = true,
                subtitle = v.subtitle, arabic = arabic(v.refs), meaning = meaning(v.refs), source = "Quran ${v.subtitle.substringAfter(' ')}", isSurah = true,
            )
        }
        val duas = graph.content.duas.filter { it.arabic.isNotBlank() }.map { d ->
            DeckCard(
                id = "dua-${d.id}", title = d.title, bandTitle = d.title, bandIsArabic = false,
                subtitle = d.source, arabic = d.arabic, meaning = d.translation, source = d.source, isSurah = false,
            )
        }
        // Surahs and duas take turns, so the card of the day changes kind.
        val out = ArrayList<DeckCard>()
        val a = surahs.iterator()
        val b = duas.iterator()
        while (a.hasNext() || b.hasNext()) {
            if (a.hasNext()) out += a.next()
            if (b.hasNext()) out += b.next()
        }
        return out
    }

    fun ofTheDay(cards: List<DeckCard>, date: LocalDate = LocalDate.now()): DeckCard? =
        cards.takeIf { it.isNotEmpty() }?.let { it[Math.floorMod(ContentStore.dayNumber(date), it.size)] }

    private data class VerseCardSpec(val id: String, val title: String, val subtitle: String, val refs: List<VerseRef>)

    /** The front shows the Arabic; the back shows the meaning. */
    fun render(context: Context, card: DeckCard, back: Boolean, width: Int): Bitmap =
        if (!back) CardArt.renderMosqueCard(context, card.bandTitle, card.bandIsArabic, card.subtitle, card.arabic, bodyIsArabic = true, footnote = null, width = width)
        else CardArt.renderMosqueCard(
            context, card.title, bandIsArabic = false, subtitle = "Meaning",
            body = card.meaning ?: "Download a translation in Settings to read the meaning here.",
            bodyIsArabic = false, footnote = card.source, width = width,
        )
}

/** Shares or saves a picture, falling back to the share sheet on phones that cannot save directly. Call from a coroutine. */
internal suspend fun shareOrSave(context: Context, bitmap: Bitmap, name: String, save: Boolean) {
    if (save) {
        val saved = withContext(Dispatchers.IO) { CardArt.saveToPhotos(context, bitmap, name) }
        if (saved) {
            Toast.makeText(context, "Saved to Photos", Toast.LENGTH_SHORT).show()
            return
        }
    }
    val file = withContext(Dispatchers.IO) { CardArt.writeShareFile(context, bitmap, name) }
    context.shareFile(file, "image/png", "Share card")
}

private enum class DeckFilter(val title: String) { All("All"), Surahs("Surahs"), Duas("Duas") }

/** The deck: swipe through surah and dua cards, turn one over for its meaning, share or save it. */
@Composable
fun CardsScreen(startId: String? = null) {
    val graph = LocalGraph.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val all = remember { Deck.cards(graph) }
    var filter by rememberSaveable { mutableStateOf(DeckFilter.All) }
    val cards = remember(filter) {
        when (filter) {
            DeckFilter.All -> all
            DeckFilter.Surahs -> all.filter { it.isSurah }
            DeckFilter.Duas -> all.filter { !it.isSurah }
        }
    }
    val startIndex = remember(cards) {
        val id = startId ?: Deck.ofTheDay(all)?.id
        cards.indexOfFirst { it.id == id }.coerceAtLeast(0)
    }
    val pager = rememberPagerState(initialPage = startIndex) { cards.size }
    LaunchedEffect(cards) { pager.scrollToPage(startIndex) }
    val flipped = remember { mutableStateMapOf<String, Boolean>() }
    val current = cards.getOrNull(pager.currentPage)

    AppScreen(title = "Cards", spacing = Space.l) {
        item(key = "filters") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                DeckFilter.entries.forEach { f -> Chip(f.title, selected = f == filter, onClick = { filter = f }) }
            }
        }
        item(key = "pager") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cardWidth = maxWidth - 96.dp
                val px = with(LocalDensity.current) { cardWidth.roundToPx() }
                HorizontalPager(
                    state = pager,
                    contentPadding = PaddingValues(horizontal = 48.dp),
                    pageSpacing = Space.s,
                    key = { cards[it].id },
                ) { page ->
                    val card = cards[page]
                    DeckCardView(card, back = flipped[card.id] == true, widthPx = px) {
                        haptics.tick(); flipped[card.id] = flipped[card.id] != true
                    }
                }
            }
        }
        item(key = "count") {
            Text(
                "${pager.currentPage + 1} of ${cards.size}",
                style = TextStyles.footnote, color = Ink.secondary,
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        item(key = "actions") {
            if (current != null) {
                val back = flipped[current.id] == true
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    PrimaryButton("Share", onClick = {
                        scope.launch {
                            val bmp = withContext(Dispatchers.Default) { CardArt.onPaper(Deck.render(context, current, back, 1080)) }
                            shareOrSave(context, bmp, current.id, save = false)
                        }
                    })
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        TintedButton(if (back) "Show Arabic" else "Show meaning", onClick = { flipped[current.id] = !back }, modifier = Modifier.weight(1f))
                        TintedButton("Save image", onClick = {
                            scope.launch {
                                val bmp = withContext(Dispatchers.Default) { CardArt.onPaper(Deck.render(context, current, back, 1080)) }
                                shareOrSave(context, bmp, current.id, save = true)
                            }
                        }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** One card, drawn off the main thread, that turns over when tapped. */
@Composable
private fun DeckCardView(card: DeckCard, back: Boolean, widthPx: Int, onFlip: () -> Unit) {
    val context = LocalContext.current
    FlipCard(card.id, card.title, back, widthPx, { b, w -> Deck.render(context, card, b, w) }, onFlip)
}

/** A card drawn off the main thread by [render] (front or back), that turns over when tapped. */
@Composable
internal fun FlipCard(key: Any, title: String, back: Boolean, widthPx: Int, render: (Boolean, Int) -> Bitmap, onFlip: () -> Unit) {
    val rotation by animateFloatAsState(if (back) 180f else 0f, tween(450), label = "flip")
    val showBack = rotation > 90f
    val front by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, key, widthPx) {
        value = withContext(Dispatchers.Default) { render(false, widthPx).asImageBitmap() }
    }
    val reverse by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, key, widthPx, showBack) {
        if (showBack) value = withContext(Dispatchers.Default) { render(true, widthPx).asImageBitmap() }
    }
    val image = if (showBack) reverse ?: front else front
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14 * density
            }
            .pressable(scale = 0.985f, onClick = onFlip)
            .semantics { contentDescription = "$title. Tap to turn the card over." },
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(
                image, null, contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).graphicsLayer { if (showBack) rotationY = 180f },
            )
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(1f / 1.4f))
        }
    }
}
