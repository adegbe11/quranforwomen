package com.quranforwomen.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import java.io.File
import java.time.LocalDate

@Serializable
data class Gift(val id: Long, val date: String, val amount: Double, val note: String = "")

@Serializable
private data class SadaqahData(val gifts: List<Gift> = emptyList())

/** Her charity, for her own eyes: what she gave and when. One private file on this phone. */
class SadaqahStore(private val context: Context) {
    private var data by mutableStateOf(read())

    val gifts: List<Gift> get() = data.gifts.sortedByDescending { it.date }

    fun add(amount: Double, note: String, date: LocalDate = LocalDate.now()) = update {
        it.copy(gifts = it.gifts + Gift(System.currentTimeMillis(), date.toString(), amount, note.take(80)))
    }

    fun remove(gift: Gift) = update { it.copy(gifts = it.gifts.filterNot { g -> g.id == gift.id }) }

    fun total(from: LocalDate, to: LocalDate = LocalDate.now()): Double =
        data.gifts.filter { g -> runCatching { LocalDate.parse(g.date) }.getOrNull()?.let { !it.isBefore(from) && !it.isAfter(to) } == true }
            .sumOf { it.amount }

    private fun update(change: (SadaqahData) -> SadaqahData) {
        data = change(data)
        val f = file()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(AppJson.encodeToString(SadaqahData.serializer(), data), Charsets.UTF_8)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    private fun read(): SadaqahData = runCatching {
        AppJson.decodeFromString(SadaqahData.serializer(), file().readText(Charsets.UTF_8))
    }.getOrDefault(SadaqahData())

    private fun file() = File(context.filesDir, "sadaqah.json")
}
