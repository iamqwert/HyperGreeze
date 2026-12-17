package io.github.iamqwert.hypergreeze

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** In-memory SharedPreferences with configurable commit outcome and call counters. */
internal class FakeSharedPreferences : SharedPreferences {
    val values = ConcurrentHashMap<String, Any?>()
    @Volatile var commitResult: Boolean = true
    val commitCalls = AtomicInteger(0)
    val applyCalls = AtomicInteger(0)

    fun putRaw(key: String, value: Any?) {
        if (value == null) values.remove(key) else values[key] = value
    }

    override fun getAll(): MutableMap<String, *> = HashMap(values)

    override fun getString(key: String, defValue: String?): String? = when (val v = values[key]) {
        null -> defValue
        is String -> v
        else -> throw ClassCastException("$key is not String")
    }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        when (val v = values[key]) {
            null -> defValues
            is Set<*> -> HashSet(v as Set<String>)
            else -> throw ClassCastException("$key is not StringSet")
        }

    override fun getInt(key: String, defValue: Int): Int = when (val v = values[key]) {
        null -> defValue
        is Int -> v
        else -> throw ClassCastException("$key is not Int")
    }

    override fun getLong(key: String, defValue: Long): Long = when (val v = values[key]) {
        null -> defValue
        is Long -> v
        else -> throw ClassCastException("$key is not Long")
    }

    override fun getFloat(key: String, defValue: Float): Float = when (val v = values[key]) {
        null -> defValue
        is Float -> v
        else -> throw ClassCastException("$key is not Float")
    }

    override fun getBoolean(key: String, defValue: Boolean): Boolean = when (val v = values[key]) {
        null -> defValue
        is Boolean -> v
        else -> throw ClassCastException("$key is not Boolean")
    }

    override fun contains(key: String): Boolean = values.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val updates = LinkedHashMap<String, Any?>()
        private val removals = HashSet<String>()
        private var clear = false

        override fun putString(key: String, value: String?): SharedPreferences.Editor {
            updates[key] = value
            return this
        }

        override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor {
            updates[key] = values?.let { HashSet(it) }
            return this
        }

        override fun putInt(key: String, value: Int): SharedPreferences.Editor {
            updates[key] = value
            return this
        }

        override fun putLong(key: String, value: Long): SharedPreferences.Editor {
            updates[key] = value
            return this
        }

        override fun putFloat(key: String, value: Float): SharedPreferences.Editor {
            updates[key] = value
            return this
        }

        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor {
            updates[key] = value
            return this
        }

        override fun remove(key: String): SharedPreferences.Editor {
            removals.add(key)
            return this
        }

        override fun clear(): SharedPreferences.Editor {
            clear = true
            return this
        }

        override fun commit(): Boolean {
            commitCalls.incrementAndGet()
            if (!commitResult) return false
            applyChanges()
            return true
        }

        override fun apply() {
            applyCalls.incrementAndGet()
            applyChanges()
        }

        private fun applyChanges() {
            if (clear) values.clear()
            removals.forEach { values.remove(it) }
            updates.forEach { (k, v) -> if (v == null) values.remove(k) else values[k] = v }
        }
    }
}

/** Minimal Context exposing named in-memory preference stores. */
internal class FakePrefsContext : ContextWrapper(null) {
    val stores = mutableMapOf<String, FakeSharedPreferences>()

    override fun getApplicationContext(): Context = this

    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        stores.getOrPut(name) { FakeSharedPreferences() }

    fun prefs(name: String = Prefs.LOCAL_PREFS): FakeSharedPreferences =
        stores.getOrPut(name) { FakeSharedPreferences() }
}
