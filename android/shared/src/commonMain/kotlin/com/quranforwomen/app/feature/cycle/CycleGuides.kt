package com.quranforwomen.app.feature.cycle

import com.quranforwomen.app.platform.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.Madhhab
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.AppTextField
import com.quranforwomen.app.ui.components.Arabesque
import com.quranforwomen.app.ui.components.CardSurface
import com.quranforwomen.app.ui.components.GroupedSection
import com.quranforwomen.app.ui.theme.AppFont
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles

// The text of these guides is listed in CONTENT_REVIEW.md for a scholar to check.

@Composable
private fun Steps(steps: List<String>) {
    CardSurface {
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            steps.forEachIndexed { i, s ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(28.dp).clip(CircleShape).background(Arabesque.goldBrush(80f)), contentAlignment = Alignment.Center) {
                        Text("${i + 1}", style = TextStyles.footnote.copy(fontWeight = FontWeight.Bold), color = Color0)
                    }
                    Text(s, style = TextStyles.body.copy(fontFamily = AppFont.serif), color = Ink.text, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private val Color0 = androidx.compose.ui.graphics.Color(0xFF2A1F0C)

@Composable
private fun Paragraph(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(title, style = TextStyles.headline, color = Ink.text)
        Text(body, style = TextStyles.body.copy(fontFamily = AppFont.serif), color = Ink.text)
    }
}

@Composable
private fun Source(text: String) {
    Text(text, style = TextStyles.footnote, color = Ink.secondary)
}

/** How to make ghusl after a period or nifas, as Aisha and Maymuna described the Prophet's ghusl. */
@Composable
fun GhuslGuideScreen() {
    val m = LocalGraph.current.cycle.madhhab
    AppScreen(title = "How to make ghusl") {
        item {
            Text(
                "When your period or nifas has ended, make ghusl before your next prayer. These are the steps from the Sunnah.",
                style = TextStyles.body, color = Ink.secondary,
            )
        }
        item {
            Steps(
                listOf(
                    "Make the intention in your heart to purify yourself from your period.",
                    "Say Bismillah.",
                    "Wash your hands three times.",
                    "Wash your private parts and remove any trace of blood.",
                    "Make wudu as you do for prayer.",
                    "Pour water over your head three times, working it into your hair so it reaches the roots.",
                    "Pour water over your whole body, starting with the right side and then the left, so that no part stays dry.",
                    "Use a piece of cloth or cotton with a pleasant scent to clean where the blood was, as the Prophet taught.",
                )
            )
        }
        item {
            Paragraph(
                "What is required",
                when (m) {
                    Madhhab.Hanafi -> "In the Hanafi school ghusl is valid when you rinse your mouth, rinse your nose, and water reaches your whole body. The other steps are Sunnah."
                    Madhhab.Hanbali -> "In the Hanbali school you need the intention, rinsing your mouth and nose, and water reaching your whole body. The other steps are Sunnah."
                    Madhhab.Shafii -> "In the Shafi'i school you need the intention and water reaching your whole body, hair and skin. The other steps are Sunnah."
                    Madhhab.Maliki -> "In the Maliki school you need the intention, water reaching your whole body, rubbing the body as you wash, and washing without long breaks. The other steps are Sunnah."
                },
            )
        }
        item {
            Paragraph(
                "Braids",
                "Water must reach the roots of your hair. If it does with your braids in, most scholars say you need not undo them. Some say a woman undoes them after her period. Follow what you were taught.",
            )
        }
        item { Source("Sahih al-Bukhari 248 and Sahih Muslim 316, how the Prophet made ghusl. Sahih al-Bukhari 314, the scented cloth. Rulings follow the ${m.title} school.") }
    }
}

/** What she does and does not do during her period, and the many ways she can stay close to Allah. */
@Composable
fun PeriodWorshipScreen() {
    val m = LocalGraph.current.cycle.madhhab
    AppScreen(title = "During your period") {
        item {
            Text(
                "Your period is not a break from Allah. Salah and fasting are lifted for these days, and every other kind of worship stays open to you.",
                style = TextStyles.body, color = Ink.secondary,
            )
        }
        item {
            GroupedSection(title = "Open to you") {
                listOf(
                    "Dua, at any time and in any language",
                    "Dhikr: SubhanAllah, Alhamdulillah, La ilaha illa Allah, Allahu Akbar",
                    "Istighfar, asking Allah's forgiveness",
                    "Sending salawat on the Prophet",
                    "Morning and evening adhkar",
                    "Listening to the Quran",
                    "Learning about your deen",
                    "Charity and kindness to others",
                ).forEach { Text("· $it", style = TextStyles.body, color = Ink.text, modifier = Modifier.padding(horizontal = Space.m, vertical = 6.dp)) }
            }
        }
        item {
            GroupedSection(title = "Lifted until you are pure") {
                listOf(
                    "Salah. These prayers are not made up afterwards.",
                    "Fasting. Missed Ramadan fasts are made up later.",
                    "Tawaf around the Kaaba.",
                ).forEach { Text("· $it", style = TextStyles.body, color = Ink.text, modifier = Modifier.padding(horizontal = Space.m, vertical = 6.dp)) }
            }
        }
        item {
            Paragraph(
                "Reciting the Quran",
                when (m) {
                    Madhhab.Maliki -> "In the Maliki school you may recite the Quran from memory during your period, so you do not forget what you have learned. Touching the Mushaf itself is avoided."
                    else -> "In the ${m.title} school you do not recite the Quran aloud as recitation during your period, and you do not touch the Mushaf. You may read Quranic duas with the intention of dua, and listen to the Quran. Some scholars today allow reading from a phone; ask your scholar."
                },
            )
        }
        item { Source("Sahih al-Bukhari 304, prayer and fasting during a period. Sahih Muslim 335, making up fasts and not prayers. Sahih al-Bukhari 305, all rites of Hajj except tawaf.") }
    }
}

/** Fidyah: the days, times what one day's food costs where she lives. */
@Composable
fun FidyahScreen() {
    var days by rememberSaveable { mutableStateOf("") }
    var perDay by rememberSaveable { mutableStateOf("") }
    val total = (days.toIntOrNull() ?: 0) * (perDay.replace(',', '.').toDoubleOrNull() ?: 0.0)
    AppScreen(title = "Fidyah") {
        item {
            Text(
                "Fidyah is feeding one poor person for each fast that cannot be made up, such as for long illness or old age. Ramadan days missed for your period are not paid with fidyah: they are made up by fasting.",
                style = TextStyles.body, color = Ink.secondary,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                AppTextField(days, { days = it.filter(Char::isDigit).take(4) }, "Number of days")
                AppTextField(perDay, { perDay = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10) }, "Cost of one day's food for one person")
            }
        }
        item {
            CardSurface {
                Text("Fidyah to give", style = TextStyles.subheadline, color = Ink.secondary)
                Text(
                    if (total > 0) total.grouped(2) else "0",
                    style = TextStyles.largeTitle.copy(fontFamily = AppFont.serif), color = Ink.text,
                )
                Text("In your own currency. Your local mosque often publishes the amount for one day.", style = TextStyles.footnote, color = Ink.secondary)
            }
        }
        item {
            Paragraph(
                "Pregnancy and nursing",
                "Scholars differ on a pregnant or nursing woman who misses fasts out of fear for herself or her baby. Some say she only makes them up, some say she makes them up and also gives fidyah. Ask your scholar.",
            )
        }
        item { Source("Quran 2:184 on fidyah. Rulings on pregnancy and nursing differ between the schools.") }
    }
}
