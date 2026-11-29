package com.quranforwomen.app.data

import com.quranforwomen.app.platform.*

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Keeps a surah's recitation on the phone for offline listening, one reciter at a time.
 * Files come from the same audio CDN the player streams from and live in no-backup storage.
 */
class RecitationDownloads(
    private val context: PlatformContext,
    private val quran: QuranStore,
    private val scope: CoroutineScope,
) {
    enum class State { NotDownloaded, Downloading, Ready, Failed }

    data class Item(val reciterID: String, val surah: Int)

    private val states = mutableStateMapOf<String, State>()
    private val progresses = mutableStateMapOf<String, Float>()
    private val sizes = mutableStateMapOf<String, Long>()
    private val jobs = HashMap<String, Job>()

    init {
        // A surah counts as downloaded once every verse arrived and the marker was written.
        root(context).listFiles()?.forEach { reciterDir ->
            reciterDir.listFiles()?.forEach { surahDir ->
                val surah = surahDir.name.toIntOrNull()
                if (surah != null && File(surahDir, MARKER).exists()) {
                    states[key(reciterDir.name, surah)] = State.Ready
                }
            }
        }
    }

    fun state(reciterID: String, surah: Int): State = states[key(reciterID, surah)] ?: State.NotDownloaded

    /** How much of a download in progress has arrived, 0 to 1. */
    fun progress(reciterID: String, surah: Int): Float = progresses[key(reciterID, surah)] ?: 0f

    /** Every downloaded surah, grouped by reciter in the app's reciter order. */
    val downloaded: List<Item>
        get() = states.filterValues { it == State.Ready }.keys
            .mapNotNull { k ->
                val parts = k.split("/")
                parts.getOrNull(1)?.toIntOrNull()?.let { Item(parts[0], it) }
            }
            .sortedWith(compareBy({ item -> Reciter.all.indexOfFirst { it.id == item.reciterID } }, { it.surah }))

    fun download(reciterID: String, surah: Int) {
        val k = key(reciterID, surah)
        if (state(reciterID, surah) == State.Downloading || state(reciterID, surah) == State.Ready) return
        states[k] = State.Downloading
        progresses[k] = 0f
        jobs[k] = scope.launch {
            try {
                val total = quran.surah(surah).verseCount
                val first = quran.globalNumber(VerseRef(surah, 1))
                val dir = surahDir(context, reciterID, surah)
                withContext(ioDispatcher) {
                    dir.mkdirs()
                    var done = 0
                    val count = kotlinx.coroutines.sync.Mutex()
                    val gate = Semaphore(4)
                    coroutineScope {
                        (1..total).map { ayah ->
                            async {
                                gate.withPermit {
                                    val target = File(dir, "$ayah.mp3")
                                    if (!target.exists() || target.length() == 0L) {
                                        fetch(
                                            Reciter.url(reciterID, first + ayah - 1),
                                            target,
                                        )
                                    }
                                    val n = count.withLock { ++done }
                                    withContext(Dispatchers.Main) { progresses[k] = n.toFloat() / total }
                                }
                            }
                        }.awaitAll()
                    }
                    File(dir, MARKER).writeText("ok")
                }
                sizes[k] = withContext(ioDispatcher) { folderSize(dir) }
                states[k] = State.Ready
            } catch (e: CancellationException) {
                withContext(kotlinx.coroutines.NonCancellable + ioDispatcher) {
                    surahDir(context, reciterID, surah).deleteRecursively()
                }
                states[k] = State.NotDownloaded
                throw e
            } catch (e: Exception) {
                states[k] = State.Failed
            } finally {
                progresses.remove(k)
                jobs.remove(k)
            }
        }
    }

    fun cancel(reciterID: String, surah: Int) {
        jobs[key(reciterID, surah)]?.cancel()
    }

    fun delete(reciterID: String, surah: Int) {
        val k = key(reciterID, surah)
        jobs[k]?.cancel()
        surahDir(context, reciterID, surah).deleteRecursively()
        states[k] = State.NotDownloaded
        sizes.remove(k)
    }

    fun sizeOnDisk(reciterID: String, surah: Int): Long? {
        val k = key(reciterID, surah)
        if (state(reciterID, surah) != State.Ready) return null
        sizes[k]?.let { return it }
        val size = folderSize(surahDir(context, reciterID, surah))
        sizes[k] = size
        return size
    }

    private fun fetch(url: String, target: File) = httpDownload(url, target, 60_000)

    private fun folderSize(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    private fun key(reciterID: String, surah: Int) = "$reciterID/$surah"

    companion object {
        private const val MARKER = ".complete"

        /** Recitations re-download, so they live in no-backup storage. */
        private fun root(context: PlatformContext) = File(context.appNoBackupDir, "recitations")

        private fun surahDir(context: PlatformContext, reciterID: String, surah: Int) = File(File(root(context), reciterID), "$surah")

        /** The saved recitation of one verse. It may not exist. */
        fun localFile(context: PlatformContext, reciterID: String, surah: Int, ayah: Int): File =
            File(surahDir(context, reciterID, surah), "$ayah.mp3")
    }
}
