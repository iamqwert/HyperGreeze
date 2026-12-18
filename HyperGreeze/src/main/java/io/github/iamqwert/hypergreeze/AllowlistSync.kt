package io.github.iamqwert.hypergreeze

import android.content.Context
import android.content.SharedPreferences

/**
 * The allowlist's settings-side sync policy: pushing mirrored values back up on
 * bind, reconciling the remote list with the local mirror, and the auto-check
 * switch's baseline/materialisation decisions. Kept apart from [MainActivity]
 * so the rules can be exercised on the JVM with fake prefs.
 */
internal object AllowlistSync {

    /** What the caller should do with the allowlist after one reconciliation pass. */
    class AllowlistResolution(
        val allowlist: Set<String>,
        /** Non-null: push this set to the remote prefs. */
        val writeRemote: Set<String>?,
        /** Non-null: refresh the local mirror with this set. */
        val writeLocalMirror: Set<String>?
    )

    /** The auto-check pair as one value: the switch and the baseline always travel together. */
    class AutoCheckState(val enabled: Boolean, val baseline: Set<String>)

    /** What the caller should do with the auto-check pair after one reconciliation pass. */
    class AutoCheckResolution(
        /** What the UI should treat the switch/baseline as (mirrors what the hook sees). */
        val enabled: Boolean,
        val baseline: Set<String>?,
        /** Non-null: push this pair to the remote prefs (the hook's source). */
        val writeRemote: AutoCheckState?,
        /** Non-null: refresh the local mirror with the remote pair (the hook is authoritative). */
        val writeLocalMirror: AutoCheckState?
    )

    /**
     * Remote is authoritative, but an empty remote with a populated local mirror
     * means the allowlist was written before the service bound: push the mirror
     * up instead of wiping it. A pending push wins over both — the mirror is
     * newer than the remote copy.
     */
    fun resolveAllowlist(
        hasPendingPush: Boolean,
        current: Set<String>,
        remote: Set<String>,
        local: Set<String>
    ): AllowlistResolution {
        return when {
            hasPendingPush ->
                AllowlistResolution(current, writeRemote = current, writeLocalMirror = null)
            remote.isNotEmpty() ->
                AllowlistResolution(remote, writeRemote = null, writeLocalMirror = remote)
            local.isNotEmpty() ->
                AllowlistResolution(local, writeRemote = local, writeLocalMirror = null)
            else ->
                AllowlistResolution(emptySet(), writeRemote = null, writeLocalMirror = null)
        }
    }

    /**
     * Push every switch whose flip happened before the service bound, so a
     * local-only value is handed to the hooks instead of being reverted by the
     * stale remote copy. The auto-check pair travels together (see
     * [Prefs.writeAutoCheckEnable]): a repaired toggle without its baseline
     * would read to the hook as "widen for every FCM app on the device".
     */
    fun restorePendingWrites(context: Context, prefs: SharedPreferences) {
        if (Prefs.hasPendingWechatDozeKeepoutPush(context)) {
            Prefs.writeWechatDozeKeepout(
                context, prefs, Prefs.readLocalWechatDozeKeepout(context)
            )
        }
        if (Prefs.hasPendingWifiWeakSignalSwitchRelaxedPush(context)) {
            Prefs.writeWifiWeakSignalSwitchRelaxed(
                context, prefs, Prefs.readLocalWifiWeakSignalSwitchRelaxed(context)
            )
        }
        if (Prefs.hasPendingWifiWeakSignalFloorPush(context)) {
            Prefs.writeWifiWeakSignalFloor(
                context, prefs, Prefs.readLocalWifiWeakSignalFloor(context)
            )
        }
        if (Prefs.hasPendingSleepKeepalivePush(context)) {
            Prefs.writeSleepKeepalive(
                context, prefs, Prefs.readLocalSleepKeepalive(context)
            )
        }
        if (Prefs.hasPendingSleepKeepaliveDataPush(context)) {
            Prefs.writeSleepKeepaliveData(
                context, prefs, Prefs.readLocalSleepKeepaliveData(context)
            )
        }
        if (Prefs.hasPendingDebugLogPush(context)) {
            Prefs.writeDebugLog(
                context, prefs, Prefs.readLocalDebugLog(context)
            )
        }
        if (Prefs.hasPendingAutoCheckPush(context)) {
            val baseline = Prefs.readLocalAutoCheckBaseline(context)
            Prefs.writeAutoCheckEnable(
                context, prefs,
                Prefs.readLocalAutoCheckNew(context) && baseline != null,
                baseline ?: emptySet()
            )
        }
    }

    /**
     * Align the auto-check pair the UI reads (the local mirror) with the pair the
     * hook reads (the remote group), the same way [resolveAllowlist] does for the
     * allowlist. Without this a lost remote pair leaves the UI auto-checking rows
     * the hook never widens for, because the two processes read different copies.
     *
     * - pending push: local is newer; [restorePendingWrites] pushes it, no writes here.
     * - remote has a baseline: remote is authoritative; mirror it locally if the
     *   mirror differs (this also makes the UI stop drawing a stale widening).
     * - remote baseline missing: a half-landed pair. A populated local pair is
     *   pushed back up; an "enabled" flag with no baseline on either side is
     *   normalized to off (the hook fails closed on the missing baseline, so the
     *   UI must not widen either).
     */
    fun resolveAutoCheck(
        hasPendingPush: Boolean,
        localEnabled: Boolean,
        localBaseline: Set<String>?,
        remoteEnabled: Boolean,
        remoteBaseline: Set<String>?
    ): AutoCheckResolution {
        if (hasPendingPush) {
            return AutoCheckResolution(localEnabled, localBaseline, null, null)
        }
        if (remoteBaseline != null) {
            val remoteBaselineCopy = HashSet(remoteBaseline)
            val same = localEnabled == remoteEnabled && localBaseline == remoteBaseline
            val mirror = if (same) {
                null
            } else {
                AutoCheckState(remoteEnabled, remoteBaselineCopy)
            }
            return AutoCheckResolution(remoteEnabled, remoteBaselineCopy, null, mirror)
        }
        if (localBaseline != null) {
            val localBaselineCopy = HashSet(localBaseline)
            val state = AutoCheckState(localEnabled, localBaselineCopy)
            return AutoCheckResolution(localEnabled, localBaselineCopy, state, null)
        }
        if (localEnabled || remoteEnabled) {
            val off = AutoCheckState(false, emptySet())
            return AutoCheckResolution(false, emptySet(), off, off)
        }
        return AutoCheckResolution(false, null, null, null)
    }

    /** Enabling: keep an existing baseline, otherwise seed from the scan. */
    fun baselineOnEnable(
        current: Set<String>,
        existing: Set<String>?,
        scanned: Set<String>?
    ): Set<String> {
        return existing ?: scanned?.takeIf { it.isNotEmpty() } ?: current
    }

    /**
     * Disabling: the virtual members to materialize are the scan minus the
     * baseline. A failed scan has nothing to materialize rather than widening
     * everything.
     */
    fun materializeOnDisable(baseline: Set<String>, scanned: Set<String>?): Set<String> {
        return if (scanned == null) emptySet() else scanned - baseline
    }

    /**
     * The settings page's auto-check toggle.
     *
     * ON — first enable seeds the baseline with the FCM scan of the moment
     * (everything existing is thereby exempt from the widening, forever: apps
     * the user never checked stay unchecked across updates, which are not
     * installs). A later enable keeps the old baseline, so the history of manual
     * unchecks survives a toggle cycle. A failed scan falls back to seeding with
     * the current allowlist: less complete, but strictly on the safe side — a
     * package missed by the scan stays exempt rather than being auto-checked by
     * surprise.
     *
     * OFF — the widening's virtual members are materialized into the real
     * allowlist before the switch flips: they have been drawn and served as
     * checked, and turning the feature off must not silently uncheck them.
     * Baseline is written back unchanged so a later re-enable sees the same
     * history.
     *
     * The switch and its baseline are written by one transaction in every path —
     * a toggle that landed alone would either widen for everything (no baseline)
     * or strand a pending flag (see [Prefs.writeAutoCheckEnable]).
     */
    fun toggleAutoCheck(
        context: Context,
        remotePrefs: SharedPreferences?,
        checked: Boolean,
        scanFcm: () -> Set<String>,
        onScanError: (message: String, t: Throwable) -> Unit
    ) {
        val current = remotePrefs?.let { Prefs.readAllowlist(it) }
            ?.takeIf { it.isNotEmpty() }
            ?: Prefs.readLocalAllowlist(context)
        if (checked) {
            val existing = Prefs.readLocalAutoCheckBaseline(context)
            val scanned = if (existing == null) {
                try {
                    scanFcm()
                } catch (t: Throwable) {
                    onScanError("Auto-check baseline scan failed", t)
                    null
                }
            } else {
                null
            }
            Prefs.writeAutoCheckEnable(
                context, remotePrefs, true, baselineOnEnable(current, existing, scanned)
            )
        } else {
            val baseline = Prefs.readLocalAutoCheckBaseline(context) ?: emptySet()
            val scanned = try {
                scanFcm()
            } catch (t: Throwable) {
                // Without a scan there is nothing to materialize; the switch
                // still flips and the widening still stops — the virtual
                // members simply stay unchecked, which is the pre-feature
                // behaviour rather than a regression.
                onScanError("Auto-check materialize scan failed", t)
                null
            }
            val virtual = materializeOnDisable(baseline, scanned)
            // Order matters: materialize first, flip second. A crash in between
            // leaves the widening on with everything it served now also on the
            // real list — consistent, just redundant.
            if (virtual.isNotEmpty()) {
                Prefs.writeAllowlist(context, remotePrefs, current + virtual)
            }
            Prefs.writeAutoCheckEnable(context, remotePrefs, false, baseline)
        }
    }
}
