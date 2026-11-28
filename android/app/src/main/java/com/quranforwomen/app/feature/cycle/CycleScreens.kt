package com.quranforwomen.app.feature.cycle

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.DayKind
import com.quranforwomen.app.data.DayLog
import com.quranforwomen.app.data.DayStatus
import com.quranforwomen.app.data.Madhhab
import com.quranforwomen.app.nav.LocalRouter
import com.quranforwomen.app.nav.Route
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.AppSheet
import com.quranforwomen.app.ui.components.AppTextField
import com.quranforwomen.app.ui.components.Arabesque
import com.quranforwomen.app.ui.components.Chip
import com.quranforwomen.app.ui.components.ChoiceRow
import com.quranforwomen.app.ui.components.GroupedSection
import com.quranforwomen.app.ui.components.ListRow
import com.quranforwomen.app.ui.components.PrimaryButton
import com.quranforwomen.app.ui.components.RowDivider
import com.quranforwomen.app.ui.components.Stepper
import com.quranforwomen.app.ui.components.SwitchRow
import com.quranforwomen.app.ui.components.TintedButton
import com.quranforwomen.app.ui.components.arabesque
import com.quranforwomen.app.ui.components.pressable
import com.quranforwomen.app.ui.components.rememberHaptics
import com.quranforwomen.app.ui.components.symbol
import com.quranforwomen.app.ui.theme.AppFont
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale

// Colours of her cycle. Jewel tones, the same family as the rest of the app.
private val Ruby = Color(0xFF8E2D4C)
private val Amethyst = Color(0xFF563A7E)
private val Teal = Color(0xFF17656B)
private val Amber = Color(0xFF7A4E1D)
private val EmeraldDeep = Color(0xFF0F5B45)

private fun jewelFor(kind: DayKind): Pair<Color, Color> = when (kind) {
    DayKind.Hayd, DayKind.HaydPending -> Ruby to Color(0xFF55162D)
    DayKind.Nifas -> Amethyst to Color(0xFF2E1F4A)
    DayKind.Istihada -> Teal to Color(0xFF0D3B40)
    DayKind.NeedsGhusl -> Amber to Color(0xFF4A2E12)
    DayKind.Pure -> EmeraldDeep to Color(0xFF0A3A2C)
}

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val shortFormat = DateTimeFormatter.ofPattern("d MMM")

/** Her cycle at a glance: today's ruling, the month, today's notes, what she owes, and the guides. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CycleScreen() {
    val graph = LocalGraph.current
    val cycle = graph.cycle
    val router = LocalRouter.current
    val haptics = rememberHaptics()
    val today = LocalDate.now()
    var openDay by remember { mutableStateOf<LocalDate?>(null) }
    var askMadhhab by rememberSaveable { mutableStateOf(!cycle.isSetUp) }
    var unlocked by rememberSaveable { mutableStateOf(!cycle.locked) }
    val context = LocalContext.current

    LaunchedEffect(cycle.status()) { cycle.syncRest(graph.library) }

    if (!unlocked) {
        LaunchedEffect(Unit) {
            com.quranforwomen.app.feature.journal.journalAuthenticate(context, "Open your cycle") { ok -> if (ok) unlocked = true }
        }
        AppScreen(title = "My cycle") {
            item {
                Column(Modifier.fillMaxWidth().padding(top = Space.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(symbol("lock"), null, tint = Ink.accent, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.heightIn(min = Space.m))
                    TintedButton("Unlock", onClick = {
                        com.quranforwomen.app.feature.journal.journalAuthenticate(context, "Open your cycle") { ok -> if (ok) unlocked = true }
                    }, fullWidth = false)
                }
            }
        }
        return
    }

    val status = cycle.status(today)
    val forecast = cycle.forecast()
    AppScreen(
        title = "My cycle",
        actions = {
            com.quranforwomen.app.ui.components.BarIcon(symbol("gearshape"), "Cycle settings") { router.push(Route.CycleSettings) }
        },
    ) {
        item(key = "status") { StatusCard(status, cycle.madhhab) }
        item(key = "actions") {
            val ongoing = cycle.ongoing
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                val endedToday = cycle.bleeds.lastOrNull { it.end == today }
                when {
                    ongoing != null -> PrimaryButton("Bleeding stopped today", onClick = { haptics.success(); cycle.stopBleeding(today) })
                    endedToday != null -> PrimaryButton("I'm still bleeding", onClick = {
                        haptics.tick(); cycle.editBleed(endedToday.start, endedToday.start, null, endedToday.afterBirth)
                    })
                    status.kind == DayKind.NeedsGhusl -> PrimaryButton("I made ghusl", onClick = { haptics.success(); cycle.markGhusl(today) })
                    else -> PrimaryButton("My period started today", onClick = { haptics.tick(); cycle.startBleeding(today) })
                }
                if (ongoing == null && endedToday == null && status.kind != DayKind.NeedsGhusl) {
                    TintedButton("Bleeding after birth started", onClick = { cycle.startBleeding(today, afterBirth = true) })
                }
            }
        }
        item(key = "month") { MonthCard(onDay = { openDay = it }) }
        item(key = "insights") {
            GroupedSection(title = "Your cycle", footer = "Estimates from your own history. Not for birth control.") {
                ListRow("Usual cycle", value = "${forecast.averageCycle} days", showsChevron = false)
                RowDivider()
                ListRow("Usual period", value = "${forecast.averagePeriod} days", showsChevron = false)
                forecast.nextStart?.let {
                    RowDivider()
                    ListRow("Next period", value = "About ${it.format(shortFormat)}", showsChevron = false)
                }
                if (cycle.showFertile && forecast.fertileStart != null && forecast.fertileEnd != null) {
                    RowDivider()
                    ListRow("Fertile days", value = "${forecast.fertileStart.format(shortFormat)} to ${forecast.fertileEnd.format(shortFormat)}", showsChevron = false)
                }
            }
        }
        item(key = "owed") { OwedCard() }
        item(key = "today") {
            GroupedSection(title = "Today") {
                ListRow("How I feel today", icon = symbol("heart"), subtitle = summary(cycle.log(today))) { openDay = today }
            }
        }
        item(key = "guides") {
            GroupedSection(title = "Guides") {
                ListRow("How to make ghusl", icon = symbol("drop")) { router.push(Route.GhuslGuide) }
                RowDivider()
                ListRow("Worship during your period", icon = symbol("hands.and.sparkles")) { router.push(Route.PeriodWorship) }
                RowDivider()
                ListRow("Fidyah calculator", icon = symbol("target")) { router.push(Route.Fidyah) }
                RowDivider()
                val p = LocalGraph.current.pregnancy
                ListRow(
                    if (p.hasBaby) "My baby" else "Pregnancy", icon = symbol("figure.and.child.holdinghands"),
                    subtitle = if (p.isPregnant || p.hasBaby) null else "Weeks, kicks, contractions and your newborn",
                ) { router.push(Route.Pregnancy) }
            }
        }
        item(key = "note") {
            Text(
                "Rulings follow the ${cycle.madhhab.title} school as written in its standard books. If you were taught differently, follow your scholar.",
                style = TextStyles.footnote, color = Ink.secondary, modifier = Modifier.padding(horizontal = Space.xs),
            )
        }
    }

    openDay?.let { day -> DaySheet(day) { openDay = null } }
    if (askMadhhab) MadhhabSheet { askMadhhab = false }
}

private fun summary(log: DayLog): String = buildList {
    if (log.flow > 0) add(listOf("", "Spotting", "Light", "Medium", "Heavy")[log.flow])
    log.mood?.let { add(it) }
    if (log.symptoms.isNotEmpty()) add(log.symptoms.joinToString(", "))
    if (log.water > 0) add("${log.water} glasses of water")
}.joinToString(" · ").ifBlank { "Nothing noted yet" }

/** Today's ruling on a jewel card with the gold lattice, like the rest of the app. */
@Composable
internal fun StatusCard(status: DayStatus, madhhab: Madhhab, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val (top, bottom) = jewelFor(status.kind)
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .arabesque(Arabesque.gold, alpha = 0.12f, cell = 42.dp)
            .drawBehind {
                val inset = 6.dp.toPx()
                drawRoundRect(
                    Arabesque.goldBrush(size.width), topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()), style = Stroke(1.dp.toPx()), alpha = 0.6f,
                )
            }
            .then(if (onClick != null) Modifier.pressable(scale = 0.985f, onClick = onClick) else Modifier)
            .padding(horizontal = Space.l, vertical = 22.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(
            LocalDate.now().format(dayFormat),
            style = TextStyles.footnote.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
            color = Arabesque.gold,
        )
        Text(status.title, style = TextStyles.title2.copy(fontFamily = AppFont.serif), color = Arabesque.ivory)
        Text(status.detail, style = TextStyles.subheadline, color = Arabesque.ivory.copy(alpha = 0.88f))
        Text("${madhhab.title} school", style = TextStyles.caption, color = Arabesque.gold.copy(alpha = 0.85f))
    }
}

/** A month of her cycle. Period days in ruby, nifas in amethyst, istihada in teal, the estimate dashed. */
@Composable
private fun MonthCard(onDay: (LocalDate) -> Unit) {
    val cycle = LocalGraph.current.cycle
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val ym = YearMonth.parse(month)
    val today = LocalDate.now()
    val forecast = cycle.forecast()
    val predicted = forecast.nextStart?.let { s -> (0 until forecast.averagePeriod).map { s.plusDays(it.toLong()) }.toSet() } ?: emptySet()
    val fertile = if (cycle.showFertile && forecast.fertileStart != null && forecast.fertileEnd != null)
        generateSequence(forecast.fertileStart) { it.plusDays(1) }.takeWhile { !it.isAfter(forecast.fertileEnd) }.toSet() else emptySet()

    GroupedSection {
        Column(Modifier.padding(Space.m), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ym.month.getDisplayName(DateTextStyle.FULL, Locale.getDefault())} ${ym.year}",
                    style = TextStyles.headline, color = Ink.text, modifier = Modifier.weight(1f),
                )
                com.quranforwomen.app.ui.components.BarIcon(symbol("chevron.left"), "Previous month") { month = ym.minusMonths(1).toString() }
                com.quranforwomen.app.ui.components.BarIcon(symbol("chevron.right"), "Next month") { month = ym.plusMonths(1).toString() }
            }
            Row {
                listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY).forEach {
                    Text(
                        it.getDisplayName(DateTextStyle.NARROW, Locale.getDefault()), style = TextStyles.caption,
                        color = Ink.secondary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                }
            }
            val first = ym.atDay(1)
            val lead = first.dayOfWeek.value - 1
            val cells = lead + ym.lengthOfMonth()
            for (row in 0 until (cells + 6) / 7) {
                Row {
                    for (col in 0 until 7) {
                        val index = row * 7 + col - lead
                        Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                            if (index in 0 until ym.lengthOfMonth()) {
                                val date = ym.atDay(index + 1)
                                val kind = if (date.isAfter(today)) null else cycle.status(date).kind
                                DayDot(date, kind, isToday = date == today, predicted = date in predicted && date.isAfter(today), fertile = date in fertile) { onDay(date) }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Legend(Ruby, "Period"); Legend(Amethyst, "Nifas"); Legend(Teal, "Istihada")
                if (cycle.showFertile) Legend(Teal.copy(alpha = 0.25f), "Fertile")
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = TextStyles.caption, color = Ink.secondary)
    }
}

@Composable
private fun DayDot(date: LocalDate, kind: DayKind?, isToday: Boolean, predicted: Boolean, fertile: Boolean, onClick: () -> Unit) {
    val fill = when (kind) {
        DayKind.Hayd, DayKind.HaydPending -> Ruby
        DayKind.Nifas -> Amethyst
        DayKind.Istihada -> Teal
        else -> if (fertile) Teal.copy(alpha = 0.18f) else Color.Transparent
    }
    val onFill = kind == DayKind.Hayd || kind == DayKind.HaydPending || kind == DayKind.Nifas || kind == DayKind.Istihada
    val gold = Arabesque.gold
    Box(
        Modifier
            .padding(3.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(fill)
            .drawBehind {
                if (predicted) drawCircle(Ruby, radius = size.minDimension / 2 - 2.dp.toPx(), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
                if (isToday) drawCircle(gold, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
            .clickable(onClickLabel = "Open this day", onClick = onClick)
            .semantics { contentDescription = "${date.format(dayFormat)}${kind?.let { ", " + it.name } ?: ""}" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = TextStyles.subheadline.copy(fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal),
            color = if (onFill) Arabesque.ivory else Ink.text,
        )
    }
}

/** What she still owes from her cycles: Ramadan fasts, and prayers from bleeding that turned out to be istihada. */
@Composable
private fun OwedCard() {
    val graph = LocalGraph.current
    val cycle = graph.cycle
    val fasts = cycle.ramadanFastsToAdd()
    val prayerDays = cycle.prayerDaysToAdd()
    if (fasts.isEmpty() && prayerDays.isEmpty()) return
    GroupedSection(title = "To make up") {
        if (fasts.isNotEmpty()) {
            ListRow(
                "${fasts.size} Ramadan ${if (fasts.size == 1) "fast" else "fasts"} from your period",
                subtitle = "Add them to your make-up fasts",
                icon = symbol("moon"),
            ) { cycle.addFastsToMakeUp(graph.fasting) }
        }
        if (fasts.isNotEmpty() && prayerDays.isNotEmpty()) RowDivider()
        if (prayerDays.isNotEmpty()) {
            ListRow(
                "${prayerDays.size} ${if (prayerDays.size == 1) "day" else "days"} of prayers to make up",
                subtitle = "This bleeding was istihada, so these prayers are owed. Add them",
                icon = symbol("clock.arrow.circlepath"),
            ) { cycle.addPrayersToMakeUp(graph.missedPrayers) }
        }
    }
}

/** One day: its ruling, bleeding, and her notes. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DaySheet(day: LocalDate, onDismiss: () -> Unit) {
    val cycle = LocalGraph.current.cycle
    val today = LocalDate.now()
    var log by remember(day) { mutableStateOf(cycle.log(day)) }
    var weight by remember(day) { mutableStateOf(log.weight?.toString() ?: "") }
    var temperature by remember(day) { mutableStateOf(log.temperature?.toString() ?: "") }
    fun save(new: DayLog) { log = new; cycle.setLog(day, new) }
    val covering = cycle.bleeds.lastOrNull { !day.isBefore(it.start) && !day.isAfter(it.lastDay(today)) }

    AppSheet(onDismiss = onDismiss, skipPartiallyExpanded = false) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.page).padding(bottom = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.l),
        ) {
            Text(day.format(dayFormat), style = TextStyles.title3, color = Ink.text, modifier = Modifier.semantics { heading() })
            if (!day.isAfter(today)) {
                val st = cycle.status(day)
                Text("${st.title}. ${st.detail}", style = TextStyles.subheadline, color = Ink.secondary)
                when {
                    covering == null -> FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        Chip("Period started this day", false, { cycle.startBleeding(day) })
                        Chip("Bleeding after birth started", false, { cycle.startBleeding(day, afterBirth = true) })
                    }
                    covering.ongoing -> Chip("Bleeding stopped this day", false, { cycle.stopBleeding(day) })
                    else -> Chip("Remove this stretch of bleeding", false, { cycle.deleteBleed(covering.start) })
                }
                if (st.kind == DayKind.NeedsGhusl) Chip("I made ghusl", false, { cycle.markGhusl(day) })
            }

            Section("Flow") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf("None", "Spotting", "Light", "Medium", "Heavy").forEachIndexed { i, t ->
                        Chip(t, log.flow == i, { save(log.copy(flow = i)) })
                    }
                }
            }
            Section("Mood") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    cycle.moods.forEach { m -> Chip(m, log.mood == m, { save(log.copy(mood = if (log.mood == m) null else m)) }) }
                }
            }
            Section("Body") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    cycle.symptomsList.forEach { s ->
                        val on = s in log.symptoms
                        Chip(s, on, { save(log.copy(symptoms = if (on) log.symptoms - s else log.symptoms + s)) })
                    }
                }
            }
            Section("Water") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Glasses", style = TextStyles.body, color = Ink.text, modifier = Modifier.weight(1f))
                    Stepper(log.water, { save(log.copy(water = it)) }, 0..20)
                }
            }
            Section("Weight and temperature") {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    AppTextField(weight, {
                        weight = it.filter { c -> c.isDigit() || c == '.' }
                        save(log.copy(weight = weight.toFloatOrNull()))
                    }, "Weight (kg)", modifier = Modifier.weight(1f))
                    AppTextField(temperature, {
                        temperature = it.filter { c -> c.isDigit() || c == '.' }
                        save(log.copy(temperature = temperature.toFloatOrNull()))
                    }, "Temperature (°C)", modifier = Modifier.weight(1f))
                }
            }
            Section("Note") {
                AppTextField(log.note, { save(log.copy(note = it)) }, "Anything else about today", minLines = 2)
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(title, style = TextStyles.footnote.copy(fontWeight = FontWeight.SemiBold), color = Ink.secondary)
        content()
    }
}

/** First visit: which school she follows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MadhhabSheet(onDone: () -> Unit) {
    val cycle = LocalGraph.current.cycle
    AppSheet(onDismiss = { cycle.madhhab = cycle.madhhab; onDone() }) {
        Column(Modifier.padding(horizontal = Space.page), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Text("Which school do you follow?", style = TextStyles.title3, color = Ink.text, modifier = Modifier.semantics { heading() })
            Text("The days of a period, of nifas and the clean days between them differ between the four schools.", style = TextStyles.subheadline, color = Ink.secondary)
            GroupedSection {
                Madhhab.entries.forEachIndexed { i, m ->
                    if (i > 0) RowDivider(Space.m)
                    ChoiceRow(m.title, cycle.madhhab == m && cycle.isSetUp, { cycle.madhhab = m; onDone() }, subtitle = "Period ${maxOf(m.minHaydDays, 0)} to ${m.maxHaydDays} days · nifas up to ${m.maxNifasDays}")
                }
            }
            Text("Not sure? Hanafi is followed in South Asia and Turkey, Shafi'i in Southeast Asia and East Africa, Maliki in North and West Africa, Hanbali in much of the Gulf.", style = TextStyles.footnote, color = Ink.secondary)
        }
    }
}

/** School, fertile days, lock and her own backup file. */
@Composable
fun CycleSettingsScreen() {
    val cycle = LocalGraph.current.cycle
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) message = if (cycle.export(uri)) "Saved your cycle file" else "Could not save the file"
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) message = if (cycle.import(uri)) "Your cycle is back" else "That file could not be read"
    }
    AppScreen(title = "Cycle settings") {
        item {
            GroupedSection(title = "School") {
                Madhhab.entries.forEachIndexed { i, m ->
                    if (i > 0) RowDivider(Space.m)
                    ChoiceRow(m.title, cycle.madhhab == m, { cycle.madhhab = m })
                }
            }
        }
        item {
            GroupedSection(footer = "Locks this section with your fingerprint, face or screen lock.") {
                SwitchRow("Show fertile days", cycle.showFertile, { cycle.showFertile = it })
                RowDivider(Space.m)
                SwitchRow("Lock my cycle", cycle.locked, { on ->
                    com.quranforwomen.app.feature.journal.journalAuthenticate(context, "Confirm it is you") { ok -> if (ok) cycle.locked = on }
                })
            }
        }
        item {
            GroupedSection(title = "Your data", footer = message ?: "Your cycle stays on this phone and is not in cloud backup. Save a file to keep your own copy.") {
                ListRow("Save a backup file", icon = symbol("square.and.arrow.up")) { exporter.launch("my-cycle.json") }
                RowDivider()
                ListRow("Restore from a file", icon = symbol("arrow.down.circle")) { importer.launch(arrayOf("application/json", "*/*")) }
            }
        }
    }
}
