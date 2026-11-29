package com.quranforwomen.app.platform

import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSLocale
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSNumber
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.currentLocale
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataWithBytes
import platform.Foundation.decomposedStringWithCanonicalMapping
import platform.Foundation.localeIdentifier
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait

/** On iPhone there is one context for the whole app. */
actual abstract class PlatformContext

object IosContext : PlatformContext()

actual val PlatformContext.appContext: PlatformContext get() = IosContext

actual val isIos: Boolean = true

private fun searchDir(kind: ULong): String =
    (NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).firstOrNull() as? String) ?: NSTemporaryDirectoryPath()

private fun NSTemporaryDirectoryPath(): String = platform.Foundation.NSTemporaryDirectory()

/** Documents: backed up to iCloud with the phone. */
actual val PlatformContext.appFilesDir: File get() = File(searchDir(NSDocumentDirectory)).also { it.mkdirs() }

/** Application Support, marked so it is never backed up (recitations and translations download again). */
actual val PlatformContext.appNoBackupDir: File
    get() {
        val dir = File(searchDir(NSApplicationSupportDirectory), "downloads")
        if (!dir.exists()) {
            dir.mkdirs()
            NSURL.fileURLWithPath(dir.path).setResourceValue(NSNumber(bool = true), NSURLIsExcludedFromBackupKey, null)
        }
        return dir
    }

actual val PlatformContext.appCacheDir: File get() = File(searchDir(NSCachesDirectory)).also { it.mkdirs() }

actual fun PlatformContext.readAssetText(name: String): String {
    val path = NSBundle.mainBundle.pathForResource(name.substringBeforeLast('.'), name.substringAfterLast('.'))
        ?: error("Missing bundled file $name")
    return NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null) ?: error("Could not read $name")
}

private val prefsFiles = HashMap<String, SharedPreferences>()
private val prefsLock = platform.Foundation.NSLock()

/** Stores open settings files from any thread, so the map is guarded. */
actual fun PlatformContext.prefsFile(name: String): SharedPreferences {
    prefsLock.lock()
    try {
        return prefsFiles.getOrPut(name) { IosPrefs(name) }
    } finally {
        prefsLock.unlock()
    }
}

actual val ioDispatcher: CoroutineDispatcher get() = Dispatchers.IO

actual val cardDispatcher: CoroutineDispatcher get() = Dispatchers.Main

actual fun elapsedRealtime(): Long = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()

/** Waits for a URL session task. Called only off the main thread. */
private fun fetch(url: String, timeoutMs: Int): NSData {
    val request = NSMutableURLRequest(uRL = NSURL.URLWithString(url) ?: error("Bad URL"))
    request.setTimeoutInterval(timeoutMs / 1000.0)
    val done = dispatch_semaphore_create(0)
    var body: NSData? = null
    var status = 0L
    var failed: String? = null
    NSURLSession.sharedSession.dataTaskWithRequest(request) { data, response, error ->
        body = data
        status = (response as? NSHTTPURLResponse)?.statusCode ?: 0
        failed = error?.localizedDescription
        dispatch_semaphore_signal(done)
    }.resume()
    dispatch_semaphore_wait(done, DISPATCH_TIME_FOREVER)
    failed?.let { error(it) }
    if (status !in 200L..299L) error("HTTP $status")
    return body ?: error("Empty response")
}

actual fun httpGetText(url: String, timeoutMs: Int): String = fetch(url, timeoutMs).toByteArray().decodeToString()

actual fun httpDownload(url: String, target: File, timeoutMs: Int) {
    val data = fetch(url, timeoutMs)
    if (data.length.toInt() == 0) error("Empty file")
    target.parentFile?.mkdirs()
    val tmp = File(target.parentFile, target.name + ".tmp")
    if (!data.writeToFile(tmp.path, atomically = true)) error("Could not write")
    if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
}

actual fun nfd(text: String): String = (text as NSString).decomposedStringWithCanonicalMapping

actual fun systemLocaleTag(): String = NSLocale.currentLocale.localeIdentifier.replace('_', '-')

internal fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.dataWithBytes(it.addressOf(0), size.toULong()) }

internal fun NSData.toByteArray(): ByteArray {
    val out = ByteArray(length.toInt())
    if (out.isNotEmpty()) out.usePinned { platform.posix.memcpy(it.addressOf(0), bytes, length) }
    return out
}

actual object Fs {
    private val fm get() = NSFileManager.defaultManager

    actual fun exists(path: String): Boolean = fm.fileExistsAtPath(path)

    actual fun isDirectory(path: String): Boolean = memScoped {
        val flag = alloc<BooleanVar>()
        fm.fileExistsAtPath(path, isDirectory = flag.ptr) && flag.value
    }

    actual fun length(path: String): Long =
        (fm.attributesOfItemAtPath(path, null)?.get(platform.Foundation.NSFileSize) as? NSNumber)?.longLongValue ?: 0L

    actual fun readBytes(path: String): ByteArray =
        NSData.create(contentsOfFile = path)?.toByteArray() ?: error("Could not read $path")

    actual fun writeBytes(path: String, bytes: ByteArray) {
        if (!bytes.toNSData().writeToFile(path, atomically = false)) error("Could not write $path")
    }

    actual fun delete(path: String): Boolean = fm.removeItemAtPath(path, null)

    actual fun rename(from: String, to: String): Boolean {
        if (fm.fileExistsAtPath(to)) fm.removeItemAtPath(to, null)
        return fm.moveItemAtPath(from, to, null)
    }

    actual fun mkdirs(path: String): Boolean =
        fm.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)

    actual fun list(path: String): List<String>? =
        if (!isDirectory(path)) null else fm.contentsOfDirectoryAtPath(path, null)?.map { it as String }
}
