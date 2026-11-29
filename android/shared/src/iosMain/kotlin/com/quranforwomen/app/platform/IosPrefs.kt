package com.quranforwomen.app.platform

import platform.Foundation.NSNumber
import platform.Foundation.NSUserDefaults

/**
 * Settings in UserDefaults, one suite per Android preferences file, so keys never collide.
 * Writes are applied at once; UserDefaults saves them to disk by itself.
 */
internal class IosPrefs(private val name: String) : SharedPreferences {
    private val defaults: NSUserDefaults = NSUserDefaults(suiteName = "qfw.$name")
    @kotlin.concurrent.Volatile private var listeners = listOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    override fun getBoolean(key: String, default: Boolean): Boolean =
        if (defaults.objectForKey(key) == null) default else defaults.boolForKey(key)

    override fun getInt(key: String, default: Int): Int =
        (defaults.objectForKey(key) as? NSNumber)?.intValue ?: default

    override fun getLong(key: String, default: Long): Long =
        (defaults.objectForKey(key) as? NSNumber)?.longLongValue ?: default

    override fun getFloat(key: String, default: Float): Float =
        (defaults.objectForKey(key) as? NSNumber)?.floatValue ?: default

    override fun getString(key: String, default: String?): String? = defaults.stringForKey(key) ?: default

    override fun getStringSet(key: String, default: Set<String>?): Set<String>? =
        defaults.arrayForKey(key)?.mapNotNull { it as? String }?.toSet() ?: default

    override fun contains(key: String): Boolean = defaults.objectForKey(key) != null

    override val all: Map<String, *>
        get() = defaults.dictionaryRepresentation().mapKeys { it.key as String }

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners = listeners + listener
    }

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners = listeners - listener
    }

    private inner class Editor : SharedPreferences.Editor {
        private val changes = mutableListOf<Pair<String, Any?>>()
        private var clearFirst = false
        private val removed = Any()

        override fun putBoolean(key: String, value: Boolean) = apply { changes += key to value }
        override fun putInt(key: String, value: Int) = apply { changes += key to value }
        override fun putLong(key: String, value: Long) = apply { changes += key to value }
        override fun putFloat(key: String, value: Float) = apply { changes += key to value }
        override fun putString(key: String, value: String?) = apply { changes += key to (value ?: removed) }
        override fun putStringSet(key: String, value: Set<String>?) = apply { changes += key to (value ?: removed) }
        override fun remove(key: String) = apply { changes += key to removed }
        override fun clear() = apply { clearFirst = true }

        override fun apply() {
            commit()
        }

        override fun commit(): Boolean {
            if (clearFirst) {
                defaults.dictionaryRepresentation().keys.forEach { defaults.removeObjectForKey(it as String) }
            }
            for ((key, value) in changes) {
                when (value) {
                    removed -> defaults.removeObjectForKey(key)
                    is Boolean -> defaults.setBool(value, key)
                    is Int -> defaults.setInteger(value.toLong(), key)
                    is Long -> defaults.setObject(NSNumber(longLong = value), key)
                    is Float -> defaults.setFloat(value, key)
                    is String -> defaults.setObject(value, key)
                    is Set<*> -> defaults.setObject(value.toList(), key)
                }
            }
            val keys = changes.map { it.first }
            changes.clear()
            clearFirst = false
            val snapshot = listeners
            keys.forEach { key -> snapshot.forEach { it.onSharedPreferenceChanged(this@IosPrefs, key) } }
            return true
        }
    }
}
