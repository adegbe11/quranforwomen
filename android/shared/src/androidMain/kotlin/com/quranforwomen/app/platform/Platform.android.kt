package com.quranforwomen.app.platform

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.net.HttpURLConnection
import java.net.URL

actual typealias PlatformContext = Context

actual val PlatformContext.appContext: PlatformContext get() = applicationContext

actual val isIos: Boolean = false

actual val PlatformContext.appFilesDir: File get() = File(filesDir.path)
actual val PlatformContext.appNoBackupDir: File get() = File(noBackupFilesDir.path)
actual val PlatformContext.appCacheDir: File get() = File(cacheDir.path)

actual fun PlatformContext.readAssetText(name: String): String =
    assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readText() }

actual fun PlatformContext.prefsFile(name: String): SharedPreferences =
    AndroidPrefs(getSharedPreferences(name, Context.MODE_PRIVATE))

actual val ioDispatcher: CoroutineDispatcher get() = Dispatchers.IO

actual val cardDispatcher: CoroutineDispatcher get() = Dispatchers.Default

actual fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()

actual fun httpGetText(url: String, timeoutMs: Int): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = timeoutMs
        readTimeout = timeoutMs
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) error("HTTP $code")
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

actual fun httpDownload(url: String, target: File, timeoutMs: Int) {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = timeoutMs
        readTimeout = timeoutMs
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) error("HTTP $code")
        val dest = java.io.File(target.path)
        dest.parentFile?.mkdirs()
        val tmp = java.io.File(dest.parentFile, dest.name + ".tmp")
        connection.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
        if (tmp.length() == 0L) { tmp.delete(); error("Empty file") }
        if (!tmp.renameTo(dest)) { dest.delete(); tmp.renameTo(dest) }
    } finally {
        connection.disconnect()
    }
}

actual fun nfd(text: String): String = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)

actual fun systemLocaleTag(): String = java.util.Locale.getDefault().toLanguageTag()

actual object Fs {
    actual fun exists(path: String) = java.io.File(path).exists()
    actual fun isDirectory(path: String) = java.io.File(path).isDirectory
    actual fun length(path: String) = java.io.File(path).length()
    actual fun readBytes(path: String) = java.io.File(path).readBytes()
    actual fun writeBytes(path: String, bytes: ByteArray) = java.io.File(path).writeBytes(bytes)
    actual fun delete(path: String) = java.io.File(path).delete()
    actual fun rename(from: String, to: String) = java.io.File(from).renameTo(java.io.File(to))
    actual fun mkdirs(path: String) = java.io.File(path).mkdirs()
    actual fun list(path: String): List<String>? = java.io.File(path).list()?.toList()
}

/** The common settings interface over Android's own, so existing data is read as it is. */
class AndroidPrefs(val sp: android.content.SharedPreferences) : SharedPreferences {
    override fun getBoolean(key: String, default: Boolean) = sp.getBoolean(key, default)
    override fun getInt(key: String, default: Int) = sp.getInt(key, default)
    override fun getLong(key: String, default: Long) = sp.getLong(key, default)
    override fun getFloat(key: String, default: Float) = sp.getFloat(key, default)
    override fun getString(key: String, default: String?) = sp.getString(key, default)
    override fun getStringSet(key: String, default: Set<String>?): Set<String>? = sp.getStringSet(key, default)
    override fun contains(key: String) = sp.contains(key)
    override val all: Map<String, *> get() = sp.all
    override fun edit(): SharedPreferences.Editor = Editor(sp.edit())

    private val wrapped = HashMap<SharedPreferences.OnSharedPreferenceChangeListener, android.content.SharedPreferences.OnSharedPreferenceChangeListener>()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        val l = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key -> listener.onSharedPreferenceChanged(this, key) }
        wrapped[listener] = l
        sp.registerOnSharedPreferenceChangeListener(l)
    }
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        wrapped.remove(listener)?.let { sp.unregisterOnSharedPreferenceChangeListener(it) }
    }

    private class Editor(val e: android.content.SharedPreferences.Editor) : SharedPreferences.Editor {
        override fun putBoolean(key: String, value: Boolean) = apply { e.putBoolean(key, value) }
        override fun putInt(key: String, value: Int) = apply { e.putInt(key, value) }
        override fun putLong(key: String, value: Long) = apply { e.putLong(key, value) }
        override fun putFloat(key: String, value: Float) = apply { e.putFloat(key, value) }
        override fun putString(key: String, value: String?) = apply { e.putString(key, value) }
        override fun putStringSet(key: String, value: Set<String>?) = apply { e.putStringSet(key, value) }
        override fun remove(key: String) = apply { e.remove(key) }
        override fun clear() = apply { e.clear() }
        override fun apply() = e.apply()
        override fun commit() = e.commit()
    }
}
