package com.quranforwomen.app.feature.cards

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quranforwomen.app.AppGraph
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.NamesOfAllah
import com.quranforwomen.app.nav.LocalRouter
import com.quranforwomen.app.nav.Route
import com.quranforwomen.app.ui.components.pressable
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** One tile on the shelf: a miniature of the real card, a label and a line under it. */
private class ShelfItem(
    val key: String,
    val label: String,
    val line: String,
    val route: Route,
    val draw: (android.content.Context, AppGraph, Int) -> android.graphics.Bitmap,
)

private fun todaysItems(context: android.content.Context, graph: AppGraph, today: LocalDate): List<ShelfItem> {
    val out = ArrayList<ShelfItem>()
    val dayIndex = Affirmations.dayIndex(today)
    Affirmations.all(context).getOrNull(dayIndex)?.let { a ->
        out += ShelfItem("affirmation-$dayIndex", "Affirmation", "Day ${dayIndex + 1}", Route.Affirmations()) { c, g, w ->
            Affirmations.render(c, g, a, dayIndex + 1, back = false, width = w)
        }
    }
    val name = NamesOfAllah.ofTheDay(today)
    out += ShelfItem("name-${name.number}", "Name of Allah", name.transliteration, Route.Names()) { c, g, w ->
        NameCards.render(c, g, name, back = false, width = w)
    }
    Deck.ofTheDay(Deck.cards(graph), today)?.let { card ->
        out += ShelfItem("deck-${card.id}", if (card.isSurah) "Surah" else "Dua", card.title, Route.Cards(card.id)) { c, _, w ->
            Deck.render(c, card, back = false, width = w)
        }
    }
    return out
}

/**
 * Today's three cards side by side: the affirmation, the Name of Allah and the surah or dua card,
 * each a small copy of the real card. Tap one to open its deck.
 */
@Composable
fun TodaysCardsShelf(modifier: Modifier = Modifier, tileWidth: Dp = 128.dp, contentPadding: PaddingValues = PaddingValues(0.dp)) {
    val graph = LocalGraph.current
    val context = LocalContext.current
    val router = LocalRouter.current
    val today = LocalDate.now()
    val items = remember(today) { todaysItems(context, graph, today) }
    val px = with(LocalDensity.current) { tileWidth.roundToPx() }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        contentPadding = contentPadding,
    ) {
        items(items, key = { it.key }) { item ->
            val image by produceState<ImageBitmap?>(null, item.key, px) {
                // Drawn at twice the size so the miniature stays sharp.
                value = withContext(Dispatchers.Default) { item.draw(context, graph, px * 2).asImageBitmap() }
            }
            Column(
                Modifier
                    .width(tileWidth)
                    .pressable(scale = 0.96f) { router.push(item.route) }
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = "${item.label}: ${item.line}"
                    },
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                val shape = RoundedCornerShape(14.dp)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f / 1.4f)
                        .shadow(10.dp, shape, ambientColor = Ink.text.copy(alpha = 0.25f), spotColor = Ink.text.copy(alpha = 0.25f))
                        .clip(shape)
                        .background(Ink.wash),
                ) {
                    image?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(1f / 1.4f)) }
                }
                Text(item.label.uppercase(), style = TextStyles.caption.copy(fontWeight = FontWeight.SemiBold), color = Ink.secondary, maxLines = 1)
                Text(item.line, style = TextStyles.subheadline.copy(fontWeight = FontWeight.SemiBold), color = Ink.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
