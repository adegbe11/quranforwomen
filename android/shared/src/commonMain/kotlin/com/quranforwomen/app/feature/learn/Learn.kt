package com.quranforwomen.app.feature.learn

import com.quranforwomen.app.platform.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.nav.LocalRouter
import com.quranforwomen.app.nav.Route
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.ArabicText
import com.quranforwomen.app.ui.components.CardSurface
import com.quranforwomen.app.ui.components.GroupedSection
import com.quranforwomen.app.ui.components.ListRow
import com.quranforwomen.app.ui.components.RowDivider
import com.quranforwomen.app.ui.components.TextAction
import com.quranforwomen.app.ui.components.symbol
import com.quranforwomen.app.ui.theme.AppFont
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.TextStyles
import com.quranforwomen.app.ui.theme.Space

/** The verses she stumbled on while reciting from memory, most mistakes first. */
@Composable
fun MemoriseReviewScreen() {
    val graph = LocalGraph.current
    val router = LocalRouter.current
    val list = graph.hifz.toReview()
    AppScreen(title = "Verses to review") {
        if (list.isEmpty()) {
            item {
                Text(
                    "No verses to review",
                    style = TextStyles.body, color = Ink.secondary,
                )
            }
        } else item {
            GroupedSection {
                list.forEachIndexed { i, (ref, count) ->
                    if (i > 0) RowDivider()
                    ListRow(
                        graph.quran.displayName(ref),
                        subtitle = "$count ${if (count == 1) "mistake" else "mistakes"}",
                        trailing = { TextAction("Done", onClick = { graph.hifz.clearMistakes(ref) }) },
                    ) { router.push(Route.Reader(ref.surah, ref.ayah)) }
                }
            }
        }
    }
}

private data class Step(val title: String, val body: String, val arabic: String? = null, val source: String? = null)

@Composable
private fun StepCard(n: Int, s: Step) {
    CardSurface {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Text("$n. ${s.title}", style = TextStyles.headline, color = Ink.text)
            Text(s.body, style = TextStyles.body.copy(fontFamily = AppFont.serif), color = Ink.text)
            s.arabic?.let { ArabicText(it, size = 23f) }
            s.source?.let { Text(it, style = TextStyles.footnote, color = Ink.secondary) }
        }
    }
}

/** Umrah step by step, and the days of Hajj, with what is different for women. Listed in CONTENT_REVIEW.md. */
@Composable
fun UmrahGuideScreen() {
    val umrah = listOf(
        Step("Ihram", "Make ghusl, even if you are on your period or in nifas. Wear your normal modest clothes in any colour. In ihram a woman does not wear a niqab or gloves. Make the intention for Umrah.", source = "Sahih Muslim 1209, Sahih al-Bukhari 1838"),
        Step("Talbiyah", "Say it often on the way to Makkah. Women say it quietly.", "لَبَّيْكَ ٱللَّهُمَّ لَبَّيْكَ، لَبَّيْكَ لَا شَرِيكَ لَكَ لَبَّيْكَ، إِنَّ ٱلْحَمْدَ وَٱلنِّعْمَةَ لَكَ وَٱلْمُلْكَ، لَا شَرِيكَ لَكَ", "Sahih al-Bukhari 1549"),
        Step("Tawaf", "Walk around the Kaaba seven times, starting at the Black Stone, with the Kaaba on your left. Between the Yemeni corner and the Black Stone say: Our Lord, give us good in this world and good in the Hereafter, and protect us from the punishment of the Fire.", "رَبَّنَا آتِنَا فِي ٱلدُّنْيَا حَسَنَةً وَفِي ٱلْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ ٱلنَّارِ", "Sunan Abi Dawud 1892"),
        Step("If your period comes", "Do every rite except tawaf. Wait until you are pure and have made ghusl, then make your tawaf.", source = "Sahih al-Bukhari 305"),
        Step("Two rakahs", "Pray two rakahs behind the Station of Ibrahim, or anywhere in the mosque if it is crowded.", source = "Quran 2:125"),
        Step("Zamzam", "Drink Zamzam water and make dua."),
        Step("Sa'i", "Walk seven times between Safa and Marwa, starting at Safa and ending at Marwa. Women walk the whole way; the quicker pace between the green lights is for men.", source = "Quran 2:158"),
        Step("Cut your hair", "Gather your hair and cut about a fingertip's length from the end. Women do not shave the head. Your Umrah is complete.", source = "Sunan Abi Dawud 1985"),
    )
    val hajj = listOf(
        "8 Dhul Hijjah" to "Enter ihram for Hajj and go to Mina.",
        "9 Dhul Hijjah" to "The day of Arafah. Stand in dua until sunset, then go to Muzdalifah for the night.",
        "10 Dhul Hijjah" to "Stone the large Jamarah, the sacrifice, cut your hair, then the tawaf of Ifadah and sa'i. If your period has come, the tawaf waits until you are pure.",
        "11 to 13 Dhul Hijjah" to "Stay in Mina and stone the three Jamarat each day.",
        "Before you leave" to "The farewell tawaf. A woman on her period is excused from it.",
    )
    AppScreen(title = "Umrah and Hajj") {
        item { Text("Umrah", style = TextStyles.title2.copy(fontFamily = AppFont.serif), color = Ink.text) }
        umrah.forEachIndexed { i, s -> item { StepCard(i + 1, s) } }
        item { Text("The days of Hajj", style = TextStyles.title2.copy(fontFamily = AppFont.serif), color = Ink.text) }
        item {
            GroupedSection(footer = "A woman on her period may leave without the farewell tawaf: Sahih al-Bukhari 1755. Safiyyah's tawaf of Ifadah: Sahih al-Bukhari 1757.") {
                hajj.forEachIndexed { i, (day, what) ->
                    if (i > 0) RowDivider()
                    ListRow(day, subtitle = what, showsChevron = false)
                }
            }
        }
        item { Text("Go with a scholar's guidance or your group's guide for the details of your school.", style = TextStyles.footnote, color = Ink.secondary) }
    }
}
