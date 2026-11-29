package com.quranforwomen.app.feature.wellbeing

import com.quranforwomen.app.platform.*

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.GentleReminder
import com.quranforwomen.app.feature.reminders.GentleReminderSection
import com.quranforwomen.app.nav.LocalRouter
import com.quranforwomen.app.nav.Route
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.AppTextField
import com.quranforwomen.app.ui.components.Arabesque
import com.quranforwomen.app.ui.components.ArabicText
import com.quranforwomen.app.ui.components.CardSurface
import com.quranforwomen.app.ui.components.GroupedSection
import com.quranforwomen.app.ui.components.ListRow
import com.quranforwomen.app.ui.components.PrimaryButton
import com.quranforwomen.app.ui.components.RowDivider
import com.quranforwomen.app.ui.components.TintedButton
import com.quranforwomen.app.ui.components.rememberHaptics
import com.quranforwomen.app.ui.components.symbol
import com.quranforwomen.app.ui.theme.AppFont
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles
import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.DateTimeFormatter

/** Body and heart: calm breathing with dhikr, water, and her charity. */
@Composable
fun WellbeingScreen() {
    val router = LocalRouter.current
    AppScreen(title = "Wellbeing") {
        item {
            GroupedSection {
                ListRow("Breathe with dhikr", icon = symbol("wind")) { router.push(Route.Breathe) }
                RowDivider()
                ListRow("My sadaqah", icon = symbol("heart")) { router.push(Route.Sadaqah) }
            }
        }
        item { GentleReminderSection(GentleReminder.waterMorning, "Water in the morning") }
        item { GentleReminderSection(GentleReminder.waterAfternoon, "Water in the afternoon") }
        item { GentleReminderSection(GentleReminder.waterEvening, "Water in the evening") }
    }
}

/** A slow breathing circle. Breathe in, hold, breathe out, with a word of dhikr on each breath out. */
@Composable
fun BreatheScreen() {
    val haptics = rememberHaptics()
    val words = listOf(
        "سُبْحَانَ ٱللَّهِ" to "SubhanAllah",
        "ٱلْحَمْدُ لِلَّهِ" to "Alhamdulillah",
        "لَا إِلَٰهَ إِلَّا ٱللَّهُ" to "La ilaha illallah",
        "ٱللَّهُ أَكْبَرُ" to "Allahu Akbar",
    )
    var running by rememberSaveable { mutableStateOf(false) }
    var phase by remember { mutableStateOf("Tap start when you are ready") }
    var breaths by rememberSaveable { mutableIntStateOf(0) }
    val scale = remember { Animatable(0.55f) }
    LaunchedEffect(running) {
        while (running) {
            phase = "Breathe in"
            scale.animateTo(1f, tween(4000, easing = LinearEasing))
            phase = "Hold"
            kotlinx.coroutines.delay(4000)
            phase = "Breathe out"
            haptics.tick()
            scale.animateTo(0.55f, tween(6000, easing = LinearEasing))
            breaths += 1
        }
        phase = "Tap start when you are ready"
    }
    val word = words[breaths % words.size]
    AppScreen(title = "Breathe") {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.l)) {
                Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(260.dp)
                            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(Arabesque.gold.copy(alpha = 0.55f), Arabesque.gold.copy(alpha = 0.08f)))),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ArabicText(word.first, size = 30f, center = true)
                        Text(word.second, style = TextStyles.subheadline, color = Ink.secondary)
                    }
                }
                Text(phase, style = TextStyles.title2.copy(fontFamily = AppFont.serif), color = Ink.text)
                if (breaths > 0) Text("$breaths breaths", style = TextStyles.footnote, color = Ink.secondary)
            }
        }
        item {
            PrimaryButton(if (running) "Stop" else "Start", onClick = { running = !running })
        }
        item {
            Text(
                "Unquestionably, by the remembrance of Allah hearts are assured. Quran 13:28",
                style = TextStyles.footnote, color = Ink.secondary,
            )
        }
    }
}

/** What she gave, for her own eyes. */
@Composable
fun SadaqahScreen() {
    val store = LocalGraph.current.sadaqah
    val router = LocalRouter.current
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now()
    val format = DateTimeFormatter.ofPattern("d MMM yyyy")
    AppScreen(title = "My sadaqah") {
        item {
            CardSurface {
                Text("This month", style = TextStyles.subheadline, color = Ink.secondary)
                Text(store.total(today.withDayOfMonth(1)).grouped(2), style = TextStyles.largeTitle.copy(fontFamily = AppFont.serif), color = Ink.text)
                Text("This year: ${store.total(today.withDayOfYear(1)).grouped(2)}", style = TextStyles.footnote, color = Ink.secondary)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                AppTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10) }, "Amount")
                AppTextField(note, { note = it.take(80) }, "Note (optional)")
                PrimaryButton("Add", onClick = {
                    (if (amount.contains('.')) amount.replace(",", "") else amount.replace(',', '.')).toDoubleOrNull()?.takeIf { it > 0 }?.let { store.add(it, note.trim()); amount = ""; note = "" }
                })
            }
        }
        val gifts = store.gifts.take(30)
        if (gifts.isNotEmpty()) item {
            GroupedSection(title = "Given") {
                gifts.forEachIndexed { i, g ->
                    if (i > 0) RowDivider()
                    ListRow(
                        g.amount.grouped(2), subtitle = listOfNotNull(runCatching { LocalDate.parse(g.date).format(format) }.getOrNull(), g.note.ifBlank { null }).joinToString(" · "),
                        showsChevron = false, trailing = { TintedButtonSmall { store.remove(g) } },
                    )
                }
            }
        }
        item {
            TintedButton("The reward of charity, Quran 2:261", onClick = { router.push(Route.Reader(2, 261)) })
        }
    }
}

@Composable
private fun TintedButtonSmall(onClick: () -> Unit) {
    com.quranforwomen.app.ui.components.TextAction("Remove", onClick = onClick)
}
