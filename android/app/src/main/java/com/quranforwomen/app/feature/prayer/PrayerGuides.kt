package com.quranforwomen.app.feature.prayer

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.data.Hijri
import com.quranforwomen.app.data.Prayer
import com.quranforwomen.app.data.VerseRef
import com.quranforwomen.app.data.arabicIndic
import com.quranforwomen.app.nav.LocalRouter
import com.quranforwomen.app.nav.Route
import com.quranforwomen.app.ui.components.AppScreen
import com.quranforwomen.app.ui.components.ArabicText
import com.quranforwomen.app.ui.components.CardSurface
import com.quranforwomen.app.ui.components.GroupedSection
import com.quranforwomen.app.ui.components.ListRow
import com.quranforwomen.app.ui.components.PrimaryButton
import com.quranforwomen.app.ui.components.RowDivider
import com.quranforwomen.app.ui.components.TintedButton
import com.quranforwomen.app.ui.components.shareFile
import com.quranforwomen.app.ui.components.sharedCacheFile
import com.quranforwomen.app.ui.theme.AppFont
import com.quranforwomen.app.ui.theme.Ink
import com.quranforwomen.app.ui.theme.Space
import com.quranforwomen.app.ui.theme.TextStyles
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

// The words of these guides are listed in CONTENT_REVIEW.md for a scholar to check.

private val dayFormat = DateTimeFormatter.ofPattern("EEEE d MMMM")

/** One step or one dhikr: what to do, the Arabic, how it sounds, what it means, and where it comes from. */
private data class Words(
    val title: String,
    val how: String? = null,
    val arabic: String? = null,
    val sound: String? = null,
    val meaning: String? = null,
    val source: String? = null,
)

@Composable
private fun WordsCard(w: Words, number: Int? = null) {
    CardSurface {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Text((number?.let { "$it. " } ?: "") + w.title, style = TextStyles.headline, color = Ink.text)
            w.how?.let { Text(it, style = TextStyles.body.copy(fontFamily = AppFont.serif), color = Ink.text) }
            w.arabic?.let { ArabicText(it, size = 24f) }
            w.sound?.let { Text(it, style = TextStyles.subheadline, color = Ink.secondary) }
            w.meaning?.let { Text(it, style = TextStyles.body.copy(fontFamily = AppFont.serif), color = Ink.text) }
            w.source?.let { Text(it, style = TextStyles.footnote, color = Ink.secondary) }
        }
    }
}

/** How to pray, step by step, for a woman learning or relearning. */
@Composable
fun HowToPrayScreen() {
    val quran = LocalGraph.current.quran
    val fatiha = (1..7).joinToString(" ") { "${quran.text(VerseRef(1, it))} ﴿${it.arabicIndic}﴾" }
    val steps = listOf(
        Words("Be pure and covered", "Make wudu. Cover your whole body except your face and hands, with clothes that are loose and not see through.", source = "Sunan Abi Dawud 641"),
        Words("Face the qibla and intend", "Stand facing the qibla. Intend in your heart which prayer you are about to pray. The intention is not said aloud."),
        Words("Begin with Allahu Akbar", "Raise your hands and say:", "ٱللَّهُ أَكْبَرُ", "Allahu Akbar", "Allah is the Greatest."),
        Words("The opening dua", "Place your right hand over your left on your chest and say quietly:",
            "سُبْحَانَكَ ٱللَّهُمَّ وَبِحَمْدِكَ، وَتَبَارَكَ ٱسْمُكَ، وَتَعَالَىٰ جَدُّكَ، وَلَا إِلَٰهَ غَيْرُكَ",
            "Subhanaka Allahumma wa bihamdika, wa tabarakas-muka, wa ta'ala jadduka, wa la ilaha ghayruk",
            "Glory be to You, O Allah, and praise. Blessed is Your name, exalted is Your majesty, and there is no god but You.", "Sunan Abi Dawud 775"),
        Words("Recite Al-Fatiha", "Recite Al-Fatiha, then a short surah or a few verses in the first two rakahs.", fatiha, source = "Quran 1:1 to 7"),
        Words("Bow (ruku)", "Say Allahu Akbar and bow, hands on your knees, back straight. Say three times:", "سُبْحَانَ رَبِّيَ ٱلْعَظِيمِ", "Subhana Rabbiyal Azeem", "Glory be to my Lord, the Magnificent.", "Sahih Muslim 772"),
        Words("Rise", "Stand up straight and say:", "سَمِعَ ٱللَّهُ لِمَنْ حَمِدَهُ، رَبَّنَا وَلَكَ ٱلْحَمْدُ", "Sami' Allahu liman hamidah, Rabbana wa lakal hamd", "Allah hears the one who praises Him. Our Lord, to You is all praise.", "Sahih al-Bukhari 795"),
        Words("Prostrate (sujud)", "Say Allahu Akbar and go down: forehead and nose, both palms, both knees and the toes of both feet on the ground. Say three times:", "سُبْحَانَ رَبِّيَ ٱلْأَعْلَىٰ", "Subhana Rabbiyal A'la", "Glory be to my Lord, the Most High.", "Sahih Muslim 772"),
        Words("Sit between the two prostrations", "Say Allahu Akbar, sit up and say:", "رَبِّ ٱغْفِرْ لِي", "Rabbighfir li", "My Lord, forgive me.", "Sunan Abi Dawud 874"),
        Words("Prostrate again", "Say Allahu Akbar and make a second sujud as before. That completes one rakah. Stand for the next rakah and repeat."),
        Words("Sit for the tashahhud", "After every two rakahs, and at the end, sit and say:",
            "ٱلتَّحِيَّاتُ لِلَّهِ وَٱلصَّلَوَاتُ وَٱلطَّيِّبَاتُ، ٱلسَّلَامُ عَلَيْكَ أَيُّهَا ٱلنَّبِيُّ وَرَحْمَةُ ٱللَّهِ وَبَرَكَاتُهُ، ٱلسَّلَامُ عَلَيْنَا وَعَلَىٰ عِبَادِ ٱللَّهِ ٱلصَّالِحِينَ، أَشْهَدُ أَنْ لَا إِلَٰهَ إِلَّا ٱللَّهُ، وَأَشْهَدُ أَنَّ مُحَمَّدًا عَبْدُهُ وَرَسُولُهُ",
            "At-tahiyyatu lillahi was-salawatu wat-tayyibat. As-salamu alayka ayyuhan-Nabiyyu wa rahmatullahi wa barakatuh. As-salamu alayna wa ala ibadillahis-salihin. Ash-hadu an la ilaha illallah, wa ash-hadu anna Muhammadan abduhu wa rasuluh",
            "All greetings, prayers and good things are for Allah. Peace be upon you, O Prophet, and the mercy of Allah and His blessings. Peace be upon us and upon the righteous servants of Allah. I bear witness that there is no god but Allah, and that Muhammad is His servant and Messenger.",
            "Sahih al-Bukhari 831"),
        Words("Send blessings on the Prophet", "In the last sitting, after the tashahhud, say:",
            "ٱللَّهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ وَعَلَىٰ آلِ مُحَمَّدٍ، كَمَا صَلَّيْتَ عَلَىٰ إِبْرَاهِيمَ وَعَلَىٰ آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ، ٱللَّهُمَّ بَارِكْ عَلَىٰ مُحَمَّدٍ وَعَلَىٰ آلِ مُحَمَّدٍ، كَمَا بَارَكْتَ عَلَىٰ إِبْرَاهِيمَ وَعَلَىٰ آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ",
            null,
            "O Allah, send prayers on Muhammad and the family of Muhammad, as You sent prayers on Ibrahim and the family of Ibrahim; You are Praiseworthy, Glorious. O Allah, bless Muhammad and the family of Muhammad, as You blessed Ibrahim and the family of Ibrahim; You are Praiseworthy, Glorious.",
            "Sahih al-Bukhari 3370"),
        Words("End with salam", "Turn your face to the right and then to the left, saying each time:", "ٱلسَّلَامُ عَلَيْكُمْ وَرَحْمَةُ ٱللَّهِ", "As-salamu alaykum wa rahmatullah", "Peace be upon you and the mercy of Allah.", "Sunan Abi Dawud 996"),
    )
    AppScreen(title = "How to pray") {
        item {
            GroupedSection(title = "Rakahs in each prayer") {
                listOf("Fajr" to "2", "Dhuhr" to "4", "Asr" to "4", "Maghrib" to "3", "Isha" to "4").forEachIndexed { i, (p, n) ->
                    if (i > 0) RowDivider()
                    ListRow(p, value = "$n rakahs", showsChevron = false)
                }
            }
        }
        steps.forEachIndexed { i, w -> item { WordsCard(w, i + 1) } }
        item {
            Text(
                "Some schools teach women to keep the arms close to the body in ruku and sujud, and to sit differently. Follow what you were taught.",
                style = TextStyles.footnote, color = Ink.secondary,
            )
        }
    }
}

/** What to say after each prayer. */
@Composable
fun AfterPrayerScreen() {
    val quran = LocalGraph.current.quran
    val router = LocalRouter.current
    fun surah(id: Int) = (1..quran.surah(id).verseCount).joinToString(" ") { "${quran.text(VerseRef(id, it))} ﴿${it.arabicIndic}﴾" }
    val words = listOf(
        Words("Ask forgiveness", "Say three times, then once the words after it:", "أَسْتَغْفِرُ ٱللَّهَ", "Astaghfirullah", "I ask Allah for forgiveness.", null),
        Words("Allahumma antas-salam", null,
            "ٱللَّهُمَّ أَنْتَ ٱلسَّلَامُ، وَمِنْكَ ٱلسَّلَامُ، تَبَارَكْتَ يَا ذَا ٱلْجَلَالِ وَٱلْإِكْرَامِ",
            "Allahumma antas-salam, wa minkas-salam, tabarakta ya dhal-jalali wal-ikram",
            "O Allah, You are Peace and from You comes peace. Blessed are You, Owner of Majesty and Honour.", "Sahih Muslim 591"),
        Words("SubhanAllah, Alhamdulillah, Allahu Akbar", "Say each 33 times, then complete the hundred with:",
            "لَا إِلَٰهَ إِلَّا ٱللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ ٱلْمُلْكُ وَلَهُ ٱلْحَمْدُ، وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
            "La ilaha illallahu wahdahu la sharika lah, lahul-mulku wa lahul-hamd, wa huwa ala kulli shay'in qadir",
            "There is no god but Allah alone, with no partner. His is the dominion and His is the praise, and He has power over all things.", "Sahih Muslim 597"),
        Words("Ayat al-Kursi", "Recite after each prayer.", "${quran.text(VerseRef(2, 255))} ﴿${255.arabicIndic}﴾", source = "an-Nasa'i, as-Sunan al-Kubra 9928"),
        Words("Help me remember You", null,
            "ٱللَّهُمَّ أَعِنِّي عَلَىٰ ذِكْرِكَ، وَشُكْرِكَ، وَحُسْنِ عِبَادَتِكَ",
            "Allahumma a'inni ala dhikrika, wa shukrika, wa husni ibadatik",
            "O Allah, help me to remember You, to thank You, and to worship You well.", "Sunan Abi Dawud 1522"),
        Words("The last three surahs", "Recite Al-Ikhlas, Al-Falaq and An-Nas.", surah(112) + " " + surah(113) + " " + surah(114), source = "Sunan Abi Dawud 1523"),
    )
    AppScreen(title = "After prayer") {
        words.forEach { w -> item { WordsCard(w) } }
        item { TintedButton("Count with the tasbih", onClick = { router.push(Route.Dhikr) }) }
    }
}

/** The night prayer, Duha, and the Sunnah fasts, worked out from her prayer times and the Hijri calendar. */
@Composable
fun ExtraPrayersScreen() {
    val graph = LocalGraph.current
    val prayer = graph.prayer
    val context = LocalContext.current
    val today = LocalDate.now()
    val clock = rememberPrayerClock()
    val s = prayer.schedule(today)
    val tomorrow = prayer.schedule(today.plusDays(1))
    val whiteDays = (0..45L).map { today.plusDays(it) }.filter { Hijri.of(it).day in 13..15 }.take(3)
    val nextMonThu = (0..7L).map { today.plusDays(it) }.firstOrNull { it.dayOfWeek == DayOfWeek.MONDAY || it.dayOfWeek == DayOfWeek.THURSDAY }

    AppScreen(title = "Night, Duha and Sunnah fasts") {
        if (s != null) {
            val sunrise = s.time(Prayer.sunrise)
            val dhuhr = s.time(Prayer.dhuhr)
            val maghrib = s.time(Prayer.maghrib)
            val fajr = tomorrow?.time(Prayer.fajr)
            item {
                GroupedSection(title = "Duha", footer = "Two rakahs of Duha are charity for every joint of the body. Sahih Muslim 720.") {
                    if (sunrise != null && dhuhr != null) {
                        ListRow("Duha", value = "${sunrise.plusMinutes(15).format(clock)} to ${dhuhr.minusMinutes(10).format(clock)}", showsChevron = false)
                    }
                }
            }
            if (maghrib != null && fajr != null) {
                val night = java.time.Duration.between(maghrib, fajr)
                item {
                    GroupedSection(title = "The night prayer", footer = "Allah descends to the lowest heaven in the last third of every night, and asks who is calling on Him. Sahih al-Bukhari 1145.") {
                        ListRow("Middle of the night", value = maghrib.plus(night.dividedBy(2)).format(clock), showsChevron = false)
                        RowDivider()
                        ListRow("Last third begins", value = maghrib.plus(night.multipliedBy(2).dividedBy(3)).format(clock), showsChevron = false)
                        RowDivider()
                        ListRow("Fajr", value = fajr.format(clock), showsChevron = false)
                    }
                }
            }
        } else {
            item { Text("Set up prayer times to see the times for Duha and the night prayer.", style = TextStyles.body, color = Ink.secondary) }
        }
        item {
            GroupedSection(title = "Sunnah fasts", footer = "The white days are the 13th, 14th and 15th of each Hijri month (Jami at-Tirmidhi 761). The Prophet fasted Mondays and Thursdays (Jami at-Tirmidhi 747).") {
                whiteDays.forEachIndexed { i, d ->
                    if (i > 0) RowDivider()
                    ListRow("White day", value = d.format(dayFormat), showsChevron = false)
                }
                nextMonThu?.let {
                    RowDivider()
                    ListRow("Next Monday or Thursday", value = it.format(dayFormat), showsChevron = false)
                }
            }
        }
        if (s != null) item {
            PrimaryButton("Add prayer times to my calendar", onClick = { exportCalendar(context, graph.prayer, 30) })
        }
    }
}

/** Writes the next [days] of prayer times as a calendar file and opens the share sheet to add it. */
fun exportCalendar(context: Context, prayer: com.quranforwomen.app.data.PrayerStore, days: Int) {
    val stamp = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    fun utc(t: ZonedDateTime) = t.withZoneSameInstant(ZoneOffset.UTC).format(stamp)
    val now = utc(ZonedDateTime.now())
    val sb = StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Quran for Women//Prayer times//EN\r\nCALSCALE:GREGORIAN\r\n")
    for (i in 0 until days) {
        val day = LocalDate.now().plusDays(i.toLong())
        val schedule = prayer.schedule(day) ?: continue
        for (p in Prayer.prayers) {
            val t = schedule.time(p) ?: continue
            sb.append("BEGIN:VEVENT\r\nUID:${day}-${p.name}@quranforwomen\r\nDTSTAMP:$now\r\n")
            sb.append("DTSTART:${utc(t)}\r\nDTEND:${utc(t.plusMinutes(15))}\r\nSUMMARY:${p.title}\r\nEND:VEVENT\r\n")
        }
    }
    sb.append("END:VCALENDAR\r\n")
    val file = context.sharedCacheFile("prayer-times.ics")
    file.writeText(sb.toString())
    // A calendar app opens the file directly; if none does, the share sheet offers other ways.
    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val view = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "text/calendar")
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(view) }.isFailure) context.shareFile(file, "text/calendar", "Add prayer times")
}
