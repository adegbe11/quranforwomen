@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.quranforwomen.app.feature.pregnancy

import com.quranforwomen.app.platform.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.Contraction
import com.quranforwomen.app.data.Feed
import com.quranforwomen.app.data.KickSession
import com.quranforwomen.app.data.Madhhab
import com.quranforwomen.app.data.Nappy
import com.quranforwomen.app.data.Pregnancy
import com.quranforwomen.app.feature.journal.EntryDatePicker
import com.quranforwomen.app.nav.LocalRouter
import com.quranforwomen.app.nav.Route
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.AppSheet
import com.quranforwomen.app.ui.components.AppTextField
import com.quranforwomen.app.ui.components.Arabesque
import com.quranforwomen.app.ui.components.CardSurface
import com.quranforwomen.app.ui.components.GroupedSection
import com.quranforwomen.app.ui.components.ListRow
import com.quranforwomen.app.ui.components.PrimaryButton
import com.quranforwomen.app.ui.components.RowDivider
import com.quranforwomen.app.ui.components.TintedButton
import com.quranforwomen.app.ui.components.arabesque
import com.quranforwomen.app.ui.components.pressable
import com.quranforwomen.app.ui.components.rememberHaptics
import com.quranforwomen.app.ui.components.symbol
import com.quranforwomen.app.ui.theme.AppFont
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles
import kotlinx.coroutines.delay
import com.quranforwomen.app.time.Instant
import com.quranforwomen.app.time.LocalDate
import com.quranforwomen.app.time.ZoneId
import com.quranforwomen.app.time.DateTimeFormatter

private val Amethyst = Color(0xFF563A7E) to Color(0xFF2E1F4A)
private val Rose = Color(0xFF8E2D4C) to Color(0xFF4A1528)
private val longDate = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val shortDate = DateTimeFormatter.ofPattern("d MMM")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

private fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
private fun LocalDate.millis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
private fun Long.time(): String = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(clock)

private fun duration(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "${s / 3600}:${((s / 60) % 60).pad(2)}:${(s % 60).pad(2)}" else "${s / 60}:${(s % 60).pad(2)}"
}

private fun ago(ms: Long, now: Long): String {
    val m = ((now - ms) / 60_000).toInt()
    return when {
        m < 1 -> "just now"
        m < 60 -> "$m min ago"
        else -> "${m / 60} h ${m % 60} min ago"
    }
}

/** A jewel card with the gold lattice and a fine gold frame, like the rest of the app. */
@Composable
private fun JewelCard(colors: Pair<Color, Color>, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.first, colors.second)))
            .arabesque(Arabesque.gold, alpha = 0.12f, cell = 42.dp)
            .drawBehind {
                val inset = 6.dp.toPx()
                drawRoundRect(
                    Arabesque.goldBrush(size.width), topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                    cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(1.dp.toPx()), alpha = 0.6f,
                )
            }
            .padding(horizontal = Space.l, vertical = 22.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) { content() }
}

@Composable
private fun Gold(text: String) = Text(text, style = TextStyles.footnote.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp), color = Arabesque.gold)

@Composable
private fun Big(text: String) = Text(text, style = TextStyles.title2.copy(fontFamily = AppFont.serif), color = Arabesque.ivory)

@Composable
private fun Soft(text: String) = Text(text, style = TextStyles.subheadline, color = Arabesque.ivory.copy(alpha = 0.88f))

@Composable
private fun Paragraph(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(title, style = TextStyles.headline, color = Ink.text)
        Text(body, style = TextStyles.body.copy(fontFamily = AppFont.serif), color = Ink.text)
    }
}

/** Opens the right screen: the pregnancy, the baby, or the first question. */
@Composable
fun PregnancyScreen() {
    val graph = LocalGraph.current
    val store = graph.pregnancy
    val router = LocalRouter.current
    val haptics = rememberHaptics()
    val today = LocalDate.now()
    var picking by remember { mutableStateOf<String?>(null) }
    var confirmStop by remember { mutableStateOf(false) }
    val due = store.dueDate

    if (store.hasBaby) { BabyScreen(); return }

    AppScreen(title = "Pregnancy") {
        if (due == null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    PrimaryButton("I know my due date", onClick = { picking = "due" })
                    TintedButton("Work it out from my last period", onClick = { picking = "last" })
                }
            }
        } else {
            val (week, day) = Pregnancy.weekAndDay(due, today)
            val left = Pregnancy.daysToGo(due, today)
            item {
                JewelCard(Amethyst) {
                    Gold(today.format(longDate))
                    Big("Week $week" + if (day > 0) " and $day ${if (day == 1) "day" else "days"}" else "")
                    if (week >= 4) Soft("Your baby is about the size of ${Pregnancy.size(week)}.")
                    Soft(
                        when {
                            left > 0 -> "$left days to go. Due ${due.format(shortDate)}."
                            left == 0 -> "Your due date is today."
                            else -> "${-left} days past your due date."
                        }
                    )
                    Text(
                        listOf("First", "Second", "Third")[Pregnancy.trimester(week) - 1] + " trimester",
                        style = TextStyles.caption, color = Arabesque.gold.copy(alpha = 0.85f),
                    )
                    val progress = (Pregnancy.daysPregnant(due, today) / Pregnancy.LENGTH_DAYS.toFloat()).coerceIn(0f, 1f)
                    Box(Modifier.padding(top = Space.s).fillMaxWidth().height(4.dp).clip(CircleShape).background(Arabesque.ivory.copy(alpha = 0.18f))) {
                        Box(Modifier.fillMaxWidth(progress).height(4.dp).clip(CircleShape).background(Arabesque.goldBrush(600f)))
                    }
                }
            }
            item {
                GroupedSection(title = "Tools") {
                    ListRow("Kick counter", icon = symbol("hand.tap"), subtitle = store.kicks.lastOrNull()?.let { "Last time: ${it.kicks} kicks in ${duration(it.end - it.start)}" }) { router.push(Route.KickCounter) }
                    RowDivider()
                    ListRow("Contraction timer", icon = symbol("clock")) { router.push(Route.Contractions) }
                }
            }
            item {
                GroupedSection(title = "Duas and Quran") {
                    ListRow("Duas for you and your baby", icon = symbol("hands.and.sparkles")) { router.push(Route.DuaCategory("motherhood")) }
                    RowDivider()
                    ListRow("Maryam and the birth of Isa", icon = symbol("book"), subtitle = "Surah Maryam 19:16 to 26") { router.push(Route.Reader(19, 16)) }
                    RowDivider()
                    ListRow("Carried with hardship", icon = symbol("book"), subtitle = "Surah Al-Ahqaf 46:15") { router.push(Route.Reader(46, 15)) }
                }
            }
            item {
                GroupedSection(title = "Prayer and fasting") {
                    ListRow("Fasting while pregnant", icon = symbol("moon")) { router.push(Route.Fidyah) }
                }
            }
            item {
                val m = graph.cycle.madhhab
                Paragraph(
                    "Bleeding while pregnant",
                    when (m) {
                        Madhhab.Hanafi, Madhhab.Hanbali ->
                            "In the ${m.title} school, bleeding during pregnancy is not a period. Keep praying and fasting, and make wudu for each prayer time. Call your midwife or doctor about any bleeding."
                        else ->
                            "In the ${m.title} school, bleeding during pregnancy can count as a period when it comes as a period would. Ask your scholar, and call your midwife or doctor about any bleeding."
                    },
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    PrimaryButton("My baby is here", onClick = { picking = "born" })
                    TintedButton("Change due date", onClick = { picking = "due" })
                    TintedButton("Stop tracking this pregnancy", onClick = { confirmStop = true })
                }
            }
        }
    }

    picking?.let { kind ->
        val initial = when (kind) {
            "due" -> (due ?: today.plusMonths(6)).millis()
            "last" -> (graph.cycle.bleeds.lastOrNull { !it.afterBirth }?.start ?: today.minusWeeks(6)).millis()
            else -> today.millis()
        }
        EntryDatePicker(initial, onDismiss = { picking = null }, upToToday = kind != "due") { ms ->
            val d = ms.toDate()
            when (kind) {
                "due" -> store.setDueDate(d)
                "last" -> store.setDueFromLastPeriod(d)
                "born" -> {
                    haptics.success()
                    store.babyBorn(d)
                    // Nifas begins with the bleeding after birth. She can remove it in My cycle.
                    if (graph.cycle.ongoing == null) graph.cycle.startBleeding(d, afterBirth = true)
                }
            }
            picking = null
        }
    }
    if (confirmStop) {
        AppSheet(onDismiss = { confirmStop = false }) {
            Column(Modifier.padding(Space.page), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Text("Stop tracking this pregnancy?", style = TextStyles.headline, color = Ink.text)
                Text("Your weeks, kicks and contractions will be removed from this phone.", style = TextStyles.body, color = Ink.secondary)
                PrimaryButton("Stop tracking", onClick = { store.clear(); confirmStop = false })
                TintedButton("Keep it", onClick = { confirmStop = false })
            }
        }
    }
}

/** Count kicks until ten, with the time it took. */
@Composable
fun KickCounterScreen() {
    val store = LocalGraph.current.pregnancy
    val haptics = rememberHaptics()
    var start by rememberSaveable { mutableLongStateOf(0L) }
    var kicks by rememberSaveable { mutableStateOf(0) }
    var now by remember { mutableLongStateOf(currentTimeMillis()) }
    LaunchedEffect(start) { while (start > 0) { now = currentTimeMillis(); delay(1000) } }

    AppScreen(title = "Kick counter") {
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Box(
                    Modifier
                        .size(220.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Rose.first, Rose.second)))
                        .pressable(scale = 0.95f) {
                            haptics.tick()
                            if (start == 0L) start = currentTimeMillis()
                            kicks += 1
                            now = currentTimeMillis()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$kicks", style = TextStyles.largeTitle.copy(fontFamily = AppFont.serif, fontSize = 64.sp), color = Arabesque.ivory)
                        Text(if (start == 0L) "Tap for each kick" else "kicks", style = TextStyles.subheadline, color = Arabesque.ivory.copy(alpha = 0.85f))
                    }
                }
                Text(if (start == 0L) "0:00" else duration(now - start), style = TextStyles.title2, color = Ink.text)
                if (kicks >= 10) Text("Ten kicks in ${duration(now - start)}", style = TextStyles.headline, color = Ink.accent)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                PrimaryButton("Done", onClick = {
                    if (kicks > 0) store.addKicks(KickSession(start, currentTimeMillis(), kicks))
                    start = 0L; kicks = 0
                })
                if (kicks > 0) TintedButton("Start again", onClick = { start = 0L; kicks = 0 })
            }
        }
        item {
            Text(
                "Get to know your baby's usual pattern. If your baby moves less than usual, or the pattern changes, call your midwife or hospital straight away.",
                style = TextStyles.footnote, color = Ink.secondary,
            )
        }
        val past = store.kicks.takeLast(10).reversed()
        if (past.isNotEmpty()) item {
            GroupedSection(title = "Before") {
                past.forEachIndexed { i, s ->
                    if (i > 0) RowDivider()
                    ListRow("${s.kicks} kicks in ${duration(s.end - s.start)}", value = "${s.start.toDate().format(shortDate)}, ${s.start.time()}", showsChevron = false)
                }
            }
        }
    }
}

/** Start and stop each contraction; see how long they last and how often they come. */
@Composable
fun ContractionsScreen() {
    val store = LocalGraph.current.pregnancy
    val haptics = rememberHaptics()
    var running by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = currentTimeMillis(); delay(1000) } }
    val summary = Pregnancy.summarize(store.contractions, now)

    AppScreen(title = "Contractions") {
        item {
            CardSurface {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Text(if (running > 0) duration(now - running) else "Ready", style = TextStyles.largeTitle.copy(fontFamily = AppFont.serif), color = Ink.text)
                    store.contractions.lastOrNull()?.let {
                        Text("Last one ${ago(it.start, now)}, lasted ${duration(it.end - it.start)}", style = TextStyles.footnote, color = Ink.secondary)
                    }
                }
            }
        }
        item {
            PrimaryButton(if (running > 0) "Contraction ended" else "Contraction started", onClick = {
                haptics.tick()
                if (running > 0) { store.addContraction(Contraction(running, currentTimeMillis())); running = 0L }
                else running = currentTimeMillis()
            })
        }
        item {
            GroupedSection(title = "In the last hour") {
                ListRow("Contractions", value = "${summary.countLastHour}", showsChevron = false)
                RowDivider()
                ListRow("How often", value = summary.averageGapMinutes?.let { "Every ${it.toDouble().fixed(0)} min" } ?: "Not yet", showsChevron = false)
                RowDivider()
                ListRow("How long", value = summary.averageLengthSeconds?.let { "$it seconds" } ?: "Not yet", showsChevron = false)
            }
        }
        item {
            Text("Follow what your midwife or hospital told you about when to call or come in. If you are unsure, call them.", style = TextStyles.footnote, color = Ink.secondary)
        }
        val list = store.contractions.takeLast(12).reversed()
        if (list.isNotEmpty()) {
            item {
                GroupedSection(title = "Recent") {
                    list.forEachIndexed { i, c ->
                        if (i > 0) RowDivider()
                        ListRow(c.start.time(), value = duration(c.end - c.start), showsChevron = false)
                    }
                }
            }
            item { TintedButton("Clear the list", onClick = { store.clearContractions() }) }
        }
    }
}

/** Her baby's first months: age, feeds and nappies, the Sunnah for a newborn. */
@Composable
fun BabyScreen() {
    val graph = LocalGraph.current
    val store = graph.pregnancy
    val router = LocalRouter.current
    val haptics = rememberHaptics()
    val today = LocalDate.now()
    val born = store.born ?: return
    var now by remember { mutableLongStateOf(currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = currentTimeMillis(); delay(30_000) } }
    var name by rememberSaveable { mutableStateOf(store.babyName) }
    var confirmStop by remember { mutableStateOf(false) }
    var lastAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    AppScreen(title = store.babyName.ifBlank { "My baby" }) {
        item {
            JewelCard(Amethyst) {
                Gold("Born ${born.format(longDate)}")
                Big(Pregnancy.age(born, today))
                val seventh = Pregnancy.seventhDay(born)
                if (!today.isAfter(seventh)) Soft("The seventh day, for the aqiqah and the name, is ${seventh.format(longDate)}.")
            }
        }
        item {
            val feeds = store.feeds.filter { it.time.toDate() == today }
            val nappies = store.nappies.filter { it.time.toDate() == today }
            GroupedSection(title = "Today") {
                ListRow("Feeds", value = "${feeds.size}", subtitle = store.feeds.lastOrNull()?.let { "Last: ${it.side}, ${ago(it.time, now)}" }, showsChevron = false)
                RowDivider()
                ListRow("Nappies", value = "${nappies.size}", subtitle = store.nappies.lastOrNull()?.let { "Last: ${it.kind}, ${ago(it.time, now)}" }, showsChevron = false)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Text("Add a feed", style = TextStyles.subheadline, color = Ink.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf("Left", "Right", "Bottle").forEach { side ->
                        TintedButton(side, onClick = {
                            haptics.tick()
                            val f = Feed(currentTimeMillis(), side); store.addFeed(f); now = f.time
                            lastAction = { store.removeFeed(f) }
                        }, modifier = Modifier.weight(1f))
                    }
                }
                Text("Add a nappy", style = TextStyles.subheadline, color = Ink.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf("Wet", "Dirty", "Both").forEach { kind ->
                        TintedButton(kind, onClick = {
                            haptics.tick()
                            val n = Nappy(currentTimeMillis(), kind); store.addNappy(n); now = n.time
                            lastAction = { store.removeNappy(n) }
                        }, modifier = Modifier.weight(1f))
                    }
                }
                lastAction?.let { undo ->
                    Text(
                        "Undo", style = TextStyles.subheadline.copy(fontWeight = FontWeight.SemiBold), color = Ink.accent,
                        modifier = Modifier.pressable { undo(); lastAction = null }.padding(vertical = Space.xs),
                    )
                }
            }
        }
        item {
            GroupedSection(title = "Guides") {
                ListRow("Sunnah for a newborn", icon = symbol("sparkles")) { router.push(Route.NewbornSunnah) }
                RowDivider()
                ListRow("Nursing for two years", icon = symbol("book"), subtitle = "Surah Al-Baqarah 2:233") { router.push(Route.Reader(2, 233)) }
                RowDivider()
                ListRow("Duas for your children", icon = symbol("hands.and.sparkles")) { router.push(Route.DuaCategory("motherhood")) }
                RowDivider()
                ListRow("Nifas and my cycle", icon = symbol("drop"), subtitle = if (graph.cycle.isSetUp && !graph.cycle.locked) graph.cycle.status().title else null) { router.push(Route.Cycle) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                AppTextField(name, { name = it.take(40); store.setBabyName(name) }, "Baby's name")
                TintedButton("Remove baby's records", onClick = { confirmStop = true })
            }
        }
    }
    if (confirmStop) {
        AppSheet(onDismiss = { confirmStop = false }) {
            Column(Modifier.padding(Space.page), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Text("Remove your baby's records?", style = TextStyles.headline, color = Ink.text)
                Text("Feeds, nappies and dates will be removed from this phone. Your cycle stays as it is.", style = TextStyles.body, color = Ink.secondary)
                PrimaryButton("Remove", onClick = { store.clear(); confirmStop = false })
                TintedButton("Keep them", onClick = { confirmStop = false })
            }
        }
    }
}

/** What the Sunnah teaches for a newborn, with the source of each. Listed in CONTENT_REVIEW.md. */
@Composable
fun NewbornSunnahScreen() {
    val born = LocalGraph.current.pregnancy.born
    val steps = listOf(
        Triple("Tahnik", "Soften a little date and rub it gently on the inside of your baby's mouth. The Prophet did this for the son of Abu Musa, made dua for him and named him Ibrahim.", "Sahih al-Bukhari 5467"),
        Triple("A good name", "Give your baby a good name. The names most beloved to Allah are Abdullah and Abdur-Rahman.", "Sahih Muslim 2132"),
        Triple("The seventh day", "On the seventh day the aqiqah is made, the baby's head is shaved, and the baby is named.", "Sunan Abi Dawud 2838"),
        Triple("Aqiqah", "Two sheep for a boy and one sheep for a girl.", "Sunan Abi Dawud 2834"),
        Triple("Silver for the hair", "Shave the baby's head and give the weight of the hair in silver as charity, as the Prophet told Fatimah for Hasan.", "Jami at-Tirmidhi 1519"),
        Triple("The adhan", "Many families say the adhan softly in the baby's right ear, from a hadith that scholars differ on.", "Sunan Abi Dawud 5105"),
    )
    AppScreen(title = "Sunnah for a newborn") {
        born?.let { b ->
            item {
                CardSurface {
                    Text("Your baby's seventh day", style = TextStyles.subheadline, color = Ink.secondary)
                    Text(Pregnancy.seventhDay(b).format(longDate), style = TextStyles.title2.copy(fontFamily = AppFont.serif), color = Ink.text)
                }
            }
        }
        steps.forEach { (title, body, source) ->
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Paragraph(title, body)
                    Text(source, style = TextStyles.footnote, color = Ink.secondary)
                }
            }
        }
        item { Text("Customs differ between families and schools. Ask your scholar about the details.", style = TextStyles.footnote, color = Ink.secondary) }
    }
}
