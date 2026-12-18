package io.github.iamqwert.hypergreeze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowlistSyncTest {

    private fun awaitUntil(timeoutMs: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10)
        }
        assertTrue("condition not met within ${timeoutMs}ms", condition())
    }

    @Test
    fun restorePendingWritesPushesOnlyFlaggedMirrorsAndKeepsAutoCheckPairTogether() {
        val context = FakePrefsContext()
        val remote = FakeSharedPreferences()
        val local = context.prefs()
        local.putRaw("sleep_keepalive", true)
        local.putRaw("sleep_keepalive_pending_push", true)
        local.putRaw("debug_log", true)
        local.putRaw("debug_log_pending_push", true)
        local.putRaw(Prefs.KEY_AUTO_CHECK_NEW, true)
        local.putRaw(Prefs.KEY_AUTO_CHECK_BASELINE, hashSetOf("x"))
        local.putRaw("auto_check_pending_push", true)
        local.putRaw("wifi_weak_signal_switch_relaxed", true)

        AllowlistSync.restorePendingWrites(context, remote)

        awaitUntil {
            remote.getBoolean("sleep_keepalive", false) &&
                remote.getBoolean("debug_log", false) &&
                remote.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, false)
        }
        assertEquals(
            setOf("x"),
            remote.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null)
        )
        assertFalse(remote.contains("wifi_weak_signal_switch_relaxed"))
    }

    @Test
    fun pendingPushWinsOverBothRemoteAndLocal() {
        val resolution = AllowlistSync.resolveAllowlist(
            hasPendingPush = true,
            current = setOf("current"),
            remote = setOf("remote"),
            local = setOf("local")
        )
        assertEquals(setOf("current"), resolution.allowlist)
        assertEquals(setOf("current"), resolution.writeRemote)
        assertEquals(null, resolution.writeLocalMirror)
    }

    @Test
    fun remoteAllowlistWinsAndRefreshesLocalMirror() {
        val resolution = AllowlistSync.resolveAllowlist(
            hasPendingPush = false,
            current = setOf("current"),
            remote = setOf("remote"),
            local = setOf("local")
        )
        assertEquals(setOf("remote"), resolution.allowlist)
        assertEquals(null, resolution.writeRemote)
        assertEquals(setOf("remote"), resolution.writeLocalMirror)
    }

    @Test
    fun emptyRemoteWithLocalMirrorPushesMirrorUp() {
        val resolution = AllowlistSync.resolveAllowlist(
            hasPendingPush = false,
            current = emptySet(),
            remote = emptySet(),
            local = setOf("local")
        )
        assertEquals(setOf("local"), resolution.allowlist)
        assertEquals(setOf("local"), resolution.writeRemote)
        assertEquals(null, resolution.writeLocalMirror)
    }

    @Test
    fun bothEmptyResolvesToEmptyWithoutWrites() {
        val resolution = AllowlistSync.resolveAllowlist(
            hasPendingPush = false,
            current = setOf("stale"),
            remote = emptySet(),
            local = emptySet()
        )
        assertEquals(emptySet<String>(), resolution.allowlist)
        assertEquals(null, resolution.writeRemote)
        assertEquals(null, resolution.writeLocalMirror)
    }

    @Test
    fun resolveAutoCheckMirrorsRemoteWhenRemoteHasBaseline() {
        val differs = AllowlistSync.resolveAutoCheck(
            hasPendingPush = false,
            localEnabled = true,
            localBaseline = setOf("stale"),
            remoteEnabled = false,
            remoteBaseline = setOf("remote")
        )
        assertEquals(false, differs.enabled)
        assertEquals(setOf("remote"), differs.baseline)
        assertEquals(null, differs.writeRemote)
        assertEquals(false, differs.writeLocalMirror?.enabled)
        assertEquals(setOf("remote"), differs.writeLocalMirror?.baseline)

        val equal = AllowlistSync.resolveAutoCheck(
            hasPendingPush = false,
            localEnabled = true,
            localBaseline = setOf("same"),
            remoteEnabled = true,
            remoteBaseline = setOf("same")
        )
        assertEquals(true, equal.enabled)
        assertEquals(setOf("same"), equal.baseline)
        assertEquals(null, equal.writeRemote)
        assertEquals(null, equal.writeLocalMirror)
    }

    @Test
    fun resolveAutoCheckPushesLocalPairUpWhenRemoteLostIt() {
        val resolution = AllowlistSync.resolveAutoCheck(
            hasPendingPush = false,
            localEnabled = true,
            localBaseline = setOf("known"),
            remoteEnabled = false,
            remoteBaseline = null
        )
        assertEquals(true, resolution.enabled)
        assertEquals(setOf("known"), resolution.baseline)
        assertEquals(true, resolution.writeRemote?.enabled)
        assertEquals(setOf("known"), resolution.writeRemote?.baseline)
        assertEquals(null, resolution.writeLocalMirror)
    }

    @Test
    fun resolveAutoCheckNormalizesHalfWrittenPairToOff() {
        val resolution = AllowlistSync.resolveAutoCheck(
            hasPendingPush = false,
            localEnabled = true,
            localBaseline = null,
            remoteEnabled = true,
            remoteBaseline = null
        )
        assertEquals(false, resolution.enabled)
        assertEquals(emptySet<String>(), resolution.baseline)
        assertEquals(false, resolution.writeRemote?.enabled)
        assertEquals(emptySet<String>(), resolution.writeRemote?.baseline)
        assertEquals(false, resolution.writeLocalMirror?.enabled)
        assertEquals(emptySet<String>(), resolution.writeLocalMirror?.baseline)
    }

    @Test
    fun resolveAutoCheckPendingLocalWinsWithoutWrites() {
        val resolution = AllowlistSync.resolveAutoCheck(
            hasPendingPush = true,
            localEnabled = true,
            localBaseline = setOf("local"),
            remoteEnabled = false,
            remoteBaseline = null
        )
        assertEquals(true, resolution.enabled)
        assertEquals(setOf("local"), resolution.baseline)
        assertEquals(null, resolution.writeRemote)
        assertEquals(null, resolution.writeLocalMirror)
    }

    @Test
    fun restorePendingAutoCheckFailsClosedWhenBaselineIsMissing() {
        val context = FakePrefsContext()
        val remote = FakeSharedPreferences()
        val local = context.prefs()
        local.putRaw(Prefs.KEY_AUTO_CHECK_NEW, true)
        local.putRaw("auto_check_pending_push", true)

        AllowlistSync.restorePendingWrites(context, remote)

        awaitUntil { remote.contains(Prefs.KEY_AUTO_CHECK_BASELINE) }
        assertEquals(false, remote.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, true))
        assertEquals(emptySet<String>(), remote.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null))
    }

    @Test
    fun baselineOnEnableKeepsExistingThenScanThenCurrent() {
        assertEquals(
            setOf("old"),
            AllowlistSync.baselineOnEnable(setOf("current"), setOf("old"), setOf("scanned"))
        )
        assertEquals(
            setOf("scanned"),
            AllowlistSync.baselineOnEnable(setOf("current"), null, setOf("scanned"))
        )
        assertEquals(
            setOf("current"),
            AllowlistSync.baselineOnEnable(setOf("current"), null, emptySet())
        )
        assertEquals(
            setOf("current"),
            AllowlistSync.baselineOnEnable(setOf("current"), null, null)
        )
    }

    @Test
    fun materializeOnDisableSubtractsBaselineAndFailedScanMaterializesNothing() {
        assertEquals(
            setOf("scanned"),
            AllowlistSync.materializeOnDisable(setOf("base"), setOf("base", "scanned"))
        )
        assertEquals(emptySet<String>(), AllowlistSync.materializeOnDisable(setOf("base"), null))
    }

    @Test
    fun toggleEnableSeedsBaselineFromScanWhenNoneExists() {
        val context = FakePrefsContext()
        val remote = FakeSharedPreferences()
        var scans = 0

        AllowlistSync.toggleAutoCheck(
            context = context,
            remotePrefs = remote,
            checked = true,
            scanFcm = { scans++; setOf("a", "b") },
            onScanError = { _, _ -> }
        )

        assertEquals(1, scans)
        val local = context.prefs()
        assertTrue(local.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, false))
        assertEquals(
            setOf("a", "b"),
            local.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null)
        )
        awaitUntil {
            remote.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, false) &&
                remote.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null) == setOf("a", "b")
        }
    }

    @Test
    fun toggleEnableKeepsExistingBaselineWithoutScanning() {
        val context = FakePrefsContext()
        val remote = FakeSharedPreferences()
        context.prefs().putRaw(Prefs.KEY_AUTO_CHECK_BASELINE, hashSetOf("old"))
        var scans = 0

        AllowlistSync.toggleAutoCheck(
            context = context,
            remotePrefs = remote,
            checked = true,
            scanFcm = { scans++; setOf("new") },
            onScanError = { _, _ -> }
        )

        assertEquals(0, scans)
        assertEquals(
            setOf("old"),
            context.prefs().getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null)
        )
        awaitUntil { remote.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null) == setOf("old") }
    }

    @Test
    fun toggleEnableFallsBackToCurrentAllowlistWhenScanFails() {
        val context = FakePrefsContext()
        val remote = FakeSharedPreferences()
        remote.putRaw(Prefs.KEY_ALLOWLIST, hashSetOf("r"))
        val errors = ArrayList<String>()

        AllowlistSync.toggleAutoCheck(
            context = context,
            remotePrefs = remote,
            checked = true,
            scanFcm = { throw IllegalStateException("scan failed") },
            onScanError = { message, _ -> errors.add(message) }
        )

        assertEquals(listOf("Auto-check baseline scan failed"), errors)
        assertEquals(
            setOf("r"),
            context.prefs().getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null)
        )
        assertTrue(context.prefs().getBoolean(Prefs.KEY_AUTO_CHECK_NEW, false))
    }

    @Test
    fun toggleDisableMaterializesVirtualMembersThenFlipsSwitch() {
        val context = FakePrefsContext()
        val remote = FakeSharedPreferences()
        remote.putRaw(Prefs.KEY_ALLOWLIST, hashSetOf("r"))
        context.prefs().putRaw(Prefs.KEY_AUTO_CHECK_BASELINE, hashSetOf("b"))

        AllowlistSync.toggleAutoCheck(
            context = context,
            remotePrefs = remote,
            checked = false,
            scanFcm = { setOf("r", "b", "v") },
            onScanError = { _, _ -> }
        )

        val local = context.prefs()
        assertFalse(local.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, true))
        assertEquals(setOf("b"), local.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null))
        assertEquals(setOf("r", "v"), local.getStringSet(Prefs.KEY_ALLOWLIST, null))
        awaitUntil {
            !remote.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, true) &&
                remote.getStringSet(Prefs.KEY_ALLOWLIST, null) == setOf("r", "v")
        }
        assertEquals(setOf("b"), remote.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null))
    }

    @Test
    fun toggleDisableScanFailureLeavesAllowlistAndTurnsSwitchOff() {
        val context = FakePrefsContext()
        val remote = FakeSharedPreferences()
        remote.putRaw(Prefs.KEY_ALLOWLIST, hashSetOf("r"))
        context.prefs().putRaw(Prefs.KEY_ALLOWLIST, hashSetOf("r"))
        context.prefs().putRaw(Prefs.KEY_AUTO_CHECK_BASELINE, hashSetOf("b"))
        val errors = ArrayList<String>()

        AllowlistSync.toggleAutoCheck(
            context = context,
            remotePrefs = remote,
            checked = false,
            scanFcm = { throw IllegalStateException("scan failed") },
            onScanError = { message, _ -> errors.add(message) }
        )

        assertEquals(listOf("Auto-check materialize scan failed"), errors)
        val local = context.prefs()
        assertFalse(local.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, true))
        assertEquals(setOf("b"), local.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null))
        assertEquals(setOf("r"), local.getStringSet(Prefs.KEY_ALLOWLIST, null))
        awaitUntil { !remote.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, true) }
        assertEquals(setOf("r"), remote.getStringSet(Prefs.KEY_ALLOWLIST, null))
        assertEquals(setOf("b"), remote.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null))
    }
}
