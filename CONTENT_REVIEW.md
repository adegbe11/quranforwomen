# Content Review Checklist

Religious content must be checked by a qualified person before release. This file lists exactly what needs review and why.

## Safe by construction (spot check only)

- **Quran text**: bundled unmodified from Tanzil Uthmani. `build_content.py` checks 114 surahs and 6236 verses.
- **Quranic duas** (23 entries): the Arabic is cut from the verified verse text, starting at a marked word. Check that each start point is correct. The script prints all of them.
  - 2:201, 2:250, 3:8, 3:35, 3:38, 3:173, 7:23, 14:40, 14:41, 17:24, 20:25 to 28, 20:114, 21:87, 23:118, 25:74, 27:19, 28:24, 46:15, 66:11, 2:255, 112, 113, 114

## Needs scholar review

Hadith duas. The Arabic was typed, not copied from a verified digital source. Check each against the cited collection: wording, diacritics, and reference number.

| ID | Title | Cited source |
|---|---|---|
| waking | On waking up | Sahih al-Bukhari 6324 |
| morning-bika | In the morning | Sunan Abi Dawud 5068 · Jami' at-Tirmidhi 3391 |
| no-harm | For protection, morning and evening | Sunan Abi Dawud 5088 · Jami' at-Tirmidhi 3388 |
| heart-firm | For a steady heart | Jami' at-Tirmidhi 2140 |
| huda | For guidance and contentment | Sahih Muslim 2721 |
| hamm-hazan | For worry and sadness | Sahih al-Bukhari 6369 |
| distress | In times of distress | Sahih al-Bukhari 6346 · Sahih Muslim 2730 |
| ya-hayyu | Asking for His mercy | Jami' at-Tirmidhi 3524 |
| musibah | After a loss | Sahih Muslim 918 |
| a-inni | Help me remember You | Sunan Abi Dawud 1522 |
| barakallah | For a newly married couple | Sunan Abi Dawud 2130 · Jami' at-Tirmidhi 1091 |
| sayyid-istighfar | The best way to ask forgiveness | Sahih al-Bukhari 6306 |
| afuw | In the last nights of Ramadan | Jami' at-Tirmidhi 3513 |
| kalimat | When you stop at a place | Sahih Muslim 2708 |
| sleep-bismika | Before sleeping | Sahih al-Bukhari 6324 |
| sleep-qini | Lying down to sleep | Sunan Abi Dawud 5045 · Jami' at-Tirmidhi 3398 |

Dhikr phrases and their cited sources (Sahih al-Bukhari 3705, 6384, 6405; Jami' at-Tirmidhi 3383; Sahih Muslim 408, 2702).

## Also review

- English meanings of every dua. They are plain-language renderings written for this app, not quotes from a published translation.
- Transliterations.
- The `note` lines on duas (for example who narrated a hadith or the context of a verse).
- Hadith grading. Some Tirmidhi and Abu Dawud narrations have differing gradings; decide which to keep.

## Verse selections and short texts

- **Feelings and topics** (`content.json`, `feelings` and `topics`): whole verses only, taken from the bundled text. Check that each verse fits its title, especially "Women in the Quran".
- **Verses that read differently out of context.** Each is widely quoted on its own, but confirm it suits where it appears:
  - 25:70 (Regretful) opens with "Except for those who repent", continuing 25:68 to 69.
  - 14:7 (daily verse, Grateful) ends with a warning after the promise of increase.
  - 7:156 (Allah's Mercy) mentions punishment before "My mercy encompasses all things".
- **Daily verse change.** 2:216 ("Fighting has been enjoined upon you...") was replaced by 20:25 ("My Lord, expand for me my breast") as a gentler daily verse. Confirm the full list of 24 in `tools/build_content.py`.
- **Rest days note** in Prayer Times now reads: "Prayer pauses during your period and is not made up." Confirm the wording.
- **Prayer times**: calculated on device. Spot check against local mosque timetables in several cities.

## Journal

- **Dua journey note**: "every sincere dua is answered: it is given, saved for the Hereafter, or a harm of the same size is turned away (Musnad Ahmad)". Confirm the hadith number (narrated by Abu Sa'id al-Khudri) and wording.
- **Templates and prompts** (`Data/JournalContent.swift`): 34 templates in 9 collections and 11 prompt packs, written for this app. Check terms such as muhasabah, tadabbur, istikhara and tawakkul are used correctly, and that the verses attached to templates fit.

## My cycle (Android 1.2, added 2026-11-28)

The cycle center makes rulings. Every number and sentence below must be confirmed by a scholar of each school before the app says "reviewed". The app tells her: "If you were taught differently, follow your scholar."

- **Numbers per school** (`android/.../data/CycleRules.kt`, enum `Madhhab`):

  | School | Least period | Most period | Least clean days between periods | Most nifas | Bleeding past the most, no habit |
  |---|---|---|---|---|---|
  | Hanafi | 3 days | 10 days | 15 | 40 | first 10 days are hayd |
  | Shafi'i | 1 day and night | 15 days | 15 | 60 | first 1 day is hayd (mubtada'a with no discernment) |
  | Maliki | any amount | 15 days | 15 | 60 | 15 days; with a habit, habit plus 3 days istizhar |
  | Hanbali | 1 day and night | 15 days | 13 | 40 | 6 days (the common habit of women, 6 or 7) |

- **Habit ('adah)**: when bleeding passes the most, the days of her last valid period count as hayd and the rest is istihada (Hanafi, Shafi'i, Hanbali). Maliki: habit plus up to 3 days, never past 15.
- **Short of the least, still going**: she is told to treat it as her period for now; if it stops sooner it was istihada and the prayers are made up.
- **Bleeding before enough clean days**: the whole stretch is istihada. Simplified: classical rules can count part of such a stretch as hayd once enough clean days have passed. Confirm whether this simplification is acceptable or needs the full rule.
- **Make up**: Ramadan days of hayd and nifas are made up; prayers are not. Prayers skipped for bleeding that turned out to be istihada are made up.
- **Ghusl reminder**: shown for 3 days after a period or nifas ends until she marks ghusl.
- **Ghusl guide** (`feature/cycle/CycleGuides.kt`): 8 steps from Sahih al-Bukhari 248, Sahih Muslim 316 and Sahih al-Bukhari 314 (scented cloth). Required parts per school: Hanafi mouth, nose and whole body; Hanbali intention, mouth, nose and whole body; Shafi'i intention and whole body; Maliki intention, whole body, rubbing (dalk) and continuity (muwalat). Braids note.
- **Worship during the period**: lists what stays open and what is lifted, citing Sahih al-Bukhari 304, Sahih Muslim 335, Sahih al-Bukhari 305. Quran recitation: Maliki allows from memory; the other three do not, except Quranic duas with the intention of dua. Note on reading from a phone says "ask your scholar".
- **Fidyah**: explains fidyah is for fasts that cannot be made up, that period days are made up not paid, and that the schools differ on pregnancy and nursing (Quran 2:184).
- **Madhhab regions** shown on first use: Hanafi South Asia and Turkey, Shafi'i Southeast Asia and East Africa, Maliki North and West Africa, Hanbali much of the Gulf. Confirm this is a fair general guide.

## Rules the app follows

- No AI-generated or invented scripture. Daily verses are whole verses from a fixed list.
- Recitation is only offered for duas made of whole verses, so audio never contains words that are not on screen.
- Personal prayers live in "Your Own Words" and are labeled as personal, never as Quran or Hadith.

## Affirmation cards (Android 1.2, added 2026-11-28)

365 short lines, one for each day of the year, in `android/app/src/main/assets/affirmations.json`.
Each line is an exact run of words from the Saheeh International translation of one verse,
checked word for word by `content/check_affirmations.py` against the full translation text.
The back of each card shows the whole verse in Arabic with its full translation, so no line is read out of its verse.
Please check: that each chosen phrase keeps its meaning when read alone (draft list: `content/affirmations_draft.txt`).

## 99 Names of Allah (Android 1.2, added 2026-11-28)

`android/app/src/main/java/com/quranforwomen/app/data/NamesOfAllah.kt`: the 99 Names in the order of the narration in Jami at-Tirmidhi 3507,
with Arabic, transliteration and a short English meaning for each. The back of every card shows Quran 7:180 from the app's Quran text.
Please check: the Arabic spelling and vowels of each Name, and each short meaning.

## Pregnancy and newborn (Android 1.2, added 2026-11-28)

`android/app/src/main/java/com/quranforwomen/app/feature/pregnancy/PregnancyScreens.kt`
- Bleeding while pregnant: Hanafi and Hanbali, not a period (pray, fast, wudu each prayer time). Shafi'i and Maliki, can count as a period when it comes as one would.
- Sunnah for a newborn: tahnik (Bukhari 5467), good names, Abdullah and Abdur-Rahman most beloved (Muslim 2132), seventh day aqiqah, shaving and naming (Abi Dawud 2838),
  two sheep for a boy and one for a girl (Abi Dawud 2834), silver for the weight of the hair (Tirmidhi 1519), adhan in the right ear with the note that scholars differ (Abi Dawud 5105).
- When the baby is born the app starts a nifas record in My cycle (she can remove it there).
- Health notes are general and always send her to her midwife or doctor.

## Prayer guides (Android 1.2, added 2026-11-28)

`android/app/src/main/java/com/quranforwomen/app/feature/prayer/PrayerGuides.kt`
- How to pray: covering (Abi Dawud 641), opening dua (Abi Dawud 775), ruku and sujud tasbih (Muslim 772), rising (Bukhari 795),
  between the prostrations (Abi Dawud 874), tashahhud of Ibn Mas'ud (Bukhari 831), salat Ibrahimiyyah (Bukhari 3370), taslim (Abi Dawud 996).
  Note that schools differ on a woman's posture. Al-Fatiha comes from the app's Quran text.
- After prayer: istighfar and Allahumma antas-salam (Muslim 591), 33/33/33 and the tahlil (Muslim 597), Ayat al-Kursi (Nasa'i, Kubra 9928),
  Allahumma a'inni (Abi Dawud 1522), the three Quls (Abi Dawud 1523).
- Duha time: 15 minutes after sunrise until 10 minutes before Dhuhr (Muslim 720). Night: middle and last third between Maghrib and the next Fajr (Bukhari 1145).
- Sunnah fasts: white days 13 to 15 of each Hijri month (Tirmidhi 761), Mondays and Thursdays (Tirmidhi 747).

## Umrah and Hajj (Android 1.2, added 2026-11-28)

`android/app/src/main/java/com/quranforwomen/app/feature/learn/Learn.kt`
- Ghusl for ihram even on her period or in nifas (Muslim 1209), no niqab or gloves in ihram (Bukhari 1838), talbiyah said quietly (Bukhari 1549),
  dua between the Yemeni corner and the Black Stone (Abi Dawud 1892), tawaf waits until she is pure (Bukhari 305), two rakahs (Quran 2:125),
  sa'i (Quran 2:158), women walk the whole sa'i, women shorten and do not shave (Abi Dawud 1985),
  the days of Hajj, farewell tawaf excused on her period (Bukhari 1755), Safiyyah's tawaf of Ifadah (Bukhari 1757).

## Wellbeing (Android 1.2)

Breathing screen shows SubhanAllah, Alhamdulillah, La ilaha illallah, Allahu Akbar and Quran 13:28 (Saheeh International wording).
