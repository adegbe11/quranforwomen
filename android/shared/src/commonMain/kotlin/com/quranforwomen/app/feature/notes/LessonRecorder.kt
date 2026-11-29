package com.quranforwomen.app.feature.notes

import com.quranforwomen.app.platform.*

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quranforwomen.app.data.QuranStore
import com.quranforwomen.app.data.VerseRef

// Verse detection

/**
 * Finds Quran references in free text: "2:255", "Surah Al-Baqarah verse 255",
 * "Baqarah ayah 255", "chapter 2 verse 255". Only returns verses that exist.
 */
internal object NotesVerseDetector {
    private val colon = Regex("""\b(\d{1,3})\s*:\s*(\d{1,3})\b(?!\s*(?:am|pm|a\.m|p\.m))""", RegexOption.IGNORE_CASE)
    private val chapter = Regex("""(?:chapter|surah|sura)\s+(\d{1,3}),?\s+(?:verse|ayah|ayat|aya)\s+(\d{1,3})""", RegexOption.IGNORE_CASE)
    private val named = Regex("""([a-z]+(?: [a-z]+)?) (?:verse|ayah|ayat|aya) (\d{1,3})""")

    @kotlin.concurrent.Volatile private var nameKeys: List<Pair<Int, String>>? = null

    fun find(text: String, quran: QuranStore, limit: Int = 12): List<VerseRef> {
        if (text.isBlank()) return emptyList()
        val found = mutableListOf<VerseRef>()
        fun add(ref: VerseRef) {
            if (quran.contains(ref) && ref !in found) found += ref
        }

        // 2:255
        for (m in colon.findAll(text)) {
            val s = m.groupValues[1].toIntOrNull()
            val a = m.groupValues[2].toIntOrNull()
            if (s != null && a != null) add(VerseRef(s, a))
        }

        // chapter 2 verse 255
        for (m in chapter.findAll(text)) {
            val s = m.groupValues[1].toIntOrNull()
            val a = m.groupValues[2].toIntOrNull()
            if (s != null && a != null) add(VerseRef(s, a))
        }

        // Surah Al-Baqarah verse 255, Baqarah ayah 255
        val folded = fold(text)
        val names = nameKeys ?: quran.surahs.map { s ->
            val key = fold(s.name).let { if (it.startsWith("al")) it.substring(2) else it }
            s.id to key
        }.also { nameKeys = it }
        for (m in named.findAll(folded)) {
            val words = m.groupValues[1].replace(" ", "")
            val a = m.groupValues[2].toIntOrNull() ?: continue
            val candidate = if (words.startsWith("al")) words.substring(2) else words
            val surah = names.firstOrNull { (_, key) -> key.isNotEmpty() && (candidate.endsWith(key) || key == candidate) }
            if (surah != null) add(VerseRef(surah.first, a))
        }
        return found.take(limit)
    }

    /** Lowercase letters, digits and single spaces only. */
    private fun fold(text: String): String {
        val lowered = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        val out = StringBuilder(lowered.length)
        var lastWasSpace = false
        for (ch in lowered) {
            if (ch.isLetterOrDigit()) {
                out.append(ch)
                lastWasSpace = false
            } else if (ch == '-' || ch == '\'' || ch == '’') {
                continue
            } else if (!lastWasSpace) {
                out.append(' ')
                lastWasSpace = true
            }
        }
        return out.toString()
    }
}

// Arranging a talk into notes

/** Picks the speaker's own sentences. It never rewrites or summarizes in new words. */
internal object NotesArranger {
    data class Result(val title: String, val points: List<String>, val quotes: List<String>, val takeaway: String)

    private val stopWords = setOf(
        "the", "and", "that", "this", "with", "for", "you", "your", "are", "was", "were", "have", "has", "had",
        "but", "not", "they", "them", "their", "what", "when", "will", "would", "there", "from", "about",
        "which", "who", "his", "her", "him", "she", "our", "out", "can", "all", "just", "like", "one", "because",
        "into", "then", "than", "also", "some", "very", "more", "know", "said", "says", "say", "going", "really",
        "people", "thing", "things", "even", "only", "want", "get", "how", "why", "any",
    )

    private val pointCues = listOf(
        "the first", "the second", "the third", "number one", "number two", "the point is", "the lesson",
        "remember", "never forget", "the key", "most important", "allah tells us", "allah says",
        "the prophet", "we learn", "this teaches",
    )

    private val quoteCues = listOf("allah says", "allah tells us", "the prophet said", "he said", "she said", "narrated")

    private val actionCues = listOf(
        "this week", "go home", "tonight", "tomorrow", "starting today", "try to", "make sure", "let us",
        "let's", "i want you to", "make dua", "ask yourselves", "ask yourself", "start",
    )

    fun arrange(transcript: String, verses: List<VerseRef>, surahName: (Int) -> String): Result {
        val sentences = split(transcript)
        if (sentences.isEmpty()) return Result("", emptyList(), emptyList(), "")

        // How often each meaningful word appears across the whole talk.
        val frequency = HashMap<String, Int>()
        for (word in sentences.flatMap(::words)) {
            if (word.length > 3 && word !in stopWords) frequency[word] = (frequency[word] ?: 0) + 1
        }

        fun score(sentence: String): Double {
            val lower = sentence.lowercase()
            val ws = words(sentence)
            val themeScore = ws.sumOf { (frequency[it] ?: 0).toDouble() } / maxOf(ws.size, 1)
            val cueScore = if (pointCues.any { lower.contains(it) }) 3.0 else 0.0
            return themeScore + cueScore
        }

        val usable = sentences.withIndex().filter { words(it.value).size in 8..45 }
        val ranked = usable.sortedByDescending { score(it.value) }

        val pointIndexes = ranked.take(4).map { it.index }.toSet()
        val points = sentences.withIndex().filter { it.index in pointIndexes }.map { it.value }

        var quotes = usable.filter { item -> quoteCues.any { item.value.lowercase().contains(it) } }
            .map { it.value }.filter { it !in points }
        if (quotes.size < 2) {
            val more = ranked.drop(4).map { it.value }.filter { it !in quotes && it !in points }
            quotes = quotes + more
        }
        quotes = quotes.take(2)

        val lastFifth = sentences.size * 4 / 5
        val takeaway = sentences.asReversed().firstOrNull { s ->
            actionCues.any { s.lowercase().contains(it) } && words(s).size >= 5
        } ?: sentences.drop(lastFifth).maxByOrNull { score(it) } ?: ""

        val themes = frequency.entries.sortedByDescending { it.value }.take(2).map { e -> e.key.replaceFirstChar { it.uppercase() } }
        val title = when {
            verses.isNotEmpty() -> "Reflections on ${surahName(verses.first().surah)}"
            themes.size == 2 -> "${themes[0]} and ${themes[1]}"
            else -> ""
        }
        return Result(title, points, quotes, takeaway)
    }

    private fun split(text: String): List<String> {
        val result = mutableListOf<String>()
        // A sentence ends at . ! or ? followed by a space, or at a new line.
        for (piece in text.split(Regex("""(?<=[.!?؟۔])\s+|\n+"""))) {
            val s = piece.trim()
            if (s.isNotEmpty()) result += s
        }
        return result
    }

    private fun words(sentence: String): List<String> =
        sentence.lowercase().split { !it.isLetter() && it != '\'' }.filter { it.isNotEmpty() }

    private fun String.split(isSeparator: (Char) -> Boolean): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (c in this) {
            if (isSeparator(c)) { out += sb.toString(); sb.clear() } else sb.append(c)
        }
        out += sb.toString()
        return out
    }
}

// Recorder

/**
 * Live transcription of a khutbah or class, on the phone where it can be.
 * The audio is never saved. Android: SpeechRecognizer, restarted at each pause.
 * iPhone: SFSpeechRecognizer.
 */
internal expect class NotesRecorder(context: PlatformContext) {
    enum class State { idle, denied, recording, unavailable }

    val state: State
    val transcript: String
    val startedAt: Long?
    val elapsedMinutes: Int

    fun markDenied()
    fun start()
    /** Stops and returns the full transcript. */
    fun stop(): String
}

/** Asks for the microphone (and speech recognition on iPhone), then calls back with the answer. */
@androidx.compose.runtime.Composable
internal expect fun rememberMicrophoneRequest(onResult: (Boolean) -> Unit): () -> Unit
