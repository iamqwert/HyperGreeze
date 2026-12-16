package io.github.iamqwert.hypergreeze

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import io.github.iamqwert.hypergreeze.theme.ThemePrefs
import io.github.iamqwert.hypergreeze.theme.ThemePrefs.START_TAB_MODULES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private class FakeSharedPreferences : SharedPreferences {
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

private class FakePrefsContext : ContextWrapper(null) {
    val stores = mutableMapOf<String, FakeSharedPreferences>()

    override fun getApplicationContext(): Context = this

    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        stores.getOrPut(name) { FakeSharedPreferences() }

    fun prefs(name: String = Prefs.LOCAL_PREFS): FakeSharedPreferences =
        stores.getOrPut(name) { FakeSharedPreferences() }
}

class PrefsTest {

    private fun awaitUntil(timeoutMs: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10)
        }
        assertTrue("condition not met within ${timeoutMs}ms", condition())
    }

    @Test
    fun failedRemoteCommitKeepsPendingFlagUntilNextSuccess() {
        val context = FakePrefsContext()
        val local = context.prefs(Prefs.LOCAL_PREFS)
        val remote = FakeSharedPreferences()
        remote.commitResult = false

        Prefs.writeSleepKeepalive(context, remote, true)
        awaitUntil { remote.commitCalls.get() >= 1 }
        assertTrue(local.getBoolean("sleep_keepalive", false))
        assertTrue(local.getBoolean("sleep_keepalive_pending_push", false))
        assertFalse(remote.contains("sleep_keepalive"))

        remote.commitResult = true
        Prefs.writeSleepKeepalive(context, remote, false)
        awaitUntil { !local.getBoolean("sleep_keepalive_pending_push", false) }
        assertFalse(remote.getBoolean("sleep_keepalive", true))
        assertFalse(local.getBoolean("sleep_keepalive", true))
    }

    @Test
    fun nullRemotePrefsStoresLocalValueAndLeavesPendingFlag() {
        val context = FakePrefsContext()
        Prefs.writeDebugLog(context, null, true)
        val local = context.prefs(Prefs.LOCAL_PREFS)
        assertTrue(local.getBoolean("debug_log", false))
        assertTrue(local.getBoolean("debug_log_pending_push", false))
    }

    @Test
    fun safeReadFallsBackWhenPrefTypeIsCorrupted() {
        val context = FakePrefsContext()
        val local = context.prefs(Prefs.LOCAL_PREFS)
        local.putRaw("sleep_keepalive", "corrupted")
        local.putRaw("record_rows_limit", "not-an-int")
        local.putRaw("wifi_weak_signal_floor", "wrong-type")

        assertFalse(Prefs.readLocalSleepKeepalive(context))
        assertEquals(Prefs.DEFAULT_RECORD_ROWS, Prefs.readRecordRows(context))
        assertEquals(Prefs.WIFI_WEAK_SIGNAL_FLOOR_DEFAULT, Prefs.readLocalWifiWeakSignalFloor(context))
    }

    @Test
    fun dropRetiredConfigKeysWaitsForSuccessfulRemoteCommit() {
        val context = FakePrefsContext()
        val local = context.prefs(Prefs.LOCAL_PREFS)
        val remote = FakeSharedPreferences()
        local.putRaw("strict_mode", true)
        remote.putRaw("strict_mode", true)
        remote.commitResult = false

        Prefs.dropRetiredConfigKeys(context, remote)
        awaitUntil { remote.commitCalls.get() >= 1 }
        assertTrue(local.contains("strict_mode"))
        assertTrue(remote.contains("strict_mode"))

        remote.commitResult = true
        Prefs.dropRetiredConfigKeys(context, remote)
        awaitUntil { !remote.contains("strict_mode") }
        awaitUntil { !local.contains("strict_mode") }
    }

    @Test
    fun themePrefsMigratesLegacyValuesAndRetiredKeys() {
        val context = FakePrefsContext()
        val prefs = context.prefs(ThemePrefs.PREFS)

        prefs.putRaw("theme_mode", 3) // retired AMOLED
        prefs.putRaw("ui_style", ThemePrefs.UI_STYLE_SOFT_GLASS_LEGACY)
        prefs.putRaw("miuix_flavor", 1)
        prefs.putRaw("pager_gesture_mode", 99)
        prefs.putRaw("start_tab", 99)
        prefs.putRaw("density_scale", 5f)

        assertEquals(ThemePrefs.MODE_DARK, ThemePrefs.themeMode(context))
        assertEquals(ThemePrefs.UI_STYLE_MIUIX, ThemePrefs.uiStyle(context))
        assertFalse(prefs.contains("miuix_flavor"))
        assertEquals(ThemePrefs.PAGER_GESTURE_CROSS_AXIS, ThemePrefs.pagerGestureMode(context))
        assertEquals(START_TAB_MODULES, ThemePrefs.startTab(context))
        assertEquals(ThemePrefs.MAX_DENSITY_SCALE, ThemePrefs.densityScale(context), 0.0001f)
    }

    @Test
    fun themePrefsFallsBackOnWrongPrefType() {
        val context = FakePrefsContext()
        val prefs = context.prefs(ThemePrefs.PREFS)
        prefs.putRaw("theme_mode", "dark")
        prefs.putRaw("enable_blur", "yes")

        assertEquals(ThemePrefs.MODE_SYSTEM, ThemePrefs.themeMode(context))
        assertTrue(ThemePrefs.enableBlur(context))
    }
}
