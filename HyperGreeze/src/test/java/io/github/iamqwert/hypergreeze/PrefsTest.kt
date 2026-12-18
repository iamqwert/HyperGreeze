package io.github.iamqwert.hypergreeze

import io.github.iamqwert.hypergreeze.theme.ThemePrefs
import io.github.iamqwert.hypergreeze.theme.ThemePrefs.START_TAB_MODULES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun writeLocalAutoCheckMirrorsWithoutMarkingPending() {
        val context = FakePrefsContext()
        val local = context.prefs(Prefs.LOCAL_PREFS)

        Prefs.writeLocalAutoCheck(context, enabled = true, baseline = setOf("a", "b"))

        assertTrue(local.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, false))
        assertEquals(setOf("a", "b"), local.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null))
        assertFalse(local.getBoolean("auto_check_pending_push", false))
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
