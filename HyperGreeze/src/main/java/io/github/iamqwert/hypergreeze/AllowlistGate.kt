package io.github.iamqwert.hypergreeze

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.util.concurrent.atomic.AtomicBoolean

/** FCM allowlist subsystem: remote reload, lazy freshness checks and the auto-check widening. */
internal object AllowlistGate {

    @Volatile
    private var sAllowlist: Set<String> = emptySet()

    // Auto-check widening: effective = sAllowlist ∪ (local FCM scan − baseline).

    /** The experiment switch as the last reload saw it. */
    @Volatile
    private var sAutoCheckEnabled = false

    /** Never widen for these packages; null (key absent) disables widening (fail closed). */
    @Volatile
    private var sAutoBaseline: Set<String>? = null

    /** Last scan's candidates; baseline is re-applied at every read. */
    @Volatile
    private var sAutoSet: Set<String> = emptySet()

    /** Last completed auto-check scan; drives the lazy stale check. */
    @Volatile
    private var sAutoScanMs = 0L

    /** Coalesces the scan bursts a stream of installs would otherwise cause. */
    private val sAutoScanQueued = AtomicBoolean(false)

    // Experiment switch snapshots refreshed on each remote allowlist reload; fail-closed defaults.

    @Volatile
    private var sWifiWeakSignalSwitchRelaxed = false

    @Volatile
    private var sWifiWeakSignalFloor = Prefs.WIFI_WEAK_SIGNAL_FLOOR_DEFAULT

    internal fun loadAllowlistFromRemotePrefs(module: XposedInterface) {
        try {
            val prefs = module.getRemotePreferences(Prefs.GROUP_CONFIG)
            // Every settings write reaches this reload, so it also refreshes the debug-log gate.
            HookLog.refresh(prefs)
            val set = prefs.getStringSet(Prefs.KEY_ALLOWLIST, emptySet())
            val loaded = if (set != null) HashSet(set) else HashSet()
            if (loaded != sAllowlist) {
                // Log on content change only.
                module.logGated(
                    Log.INFO, HookerSupport.TAG,
                    "allowlist loaded: selected=${loaded.isNotEmpty()}"
                )
            }
            sAllowlist = loaded
            loadAutoCheckConfig(module, prefs)
            loadExperimentSwitchSnapshots(prefs)
            sAllowlistFreshMs = SystemClock.uptimeMillis()
            sAllowlistFailureStreak = 0
        } catch (e: Exception) {
            module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to read remote allowlist", e)
            // Backdate freshness so a failed read retries with exponential backoff.
            val streak = ++sAllowlistFailureStreak
            val backoffMs = minOf(
                HookerSupport.ALLOWLIST_FAILURE_BACKOFF_BASE_MS shl (streak - 1).coerceAtMost(4),
                HookerSupport.ALLOWLIST_STALE_MS
            )
            sAllowlistFreshMs =
                SystemClock.uptimeMillis() - HookerSupport.ALLOWLIST_STALE_MS + backoffMs
        }
        sAllowlistReadMs = SystemClock.uptimeMillis()
    }

    /** Read the auto-check pair from the reload snapshot; a change invalidates the scan stamp. */
    private fun loadAutoCheckConfig(module: XposedInterface, prefs: SharedPreferences) {
        val enabled = prefs.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, false)
        val stored = prefs.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null)
        val baseline: Set<String>? = if (stored != null) HashSet(stored) else null
        if (enabled != sAutoCheckEnabled || baseline != sAutoBaseline) {
            // -1 marks "key absent" in the log, the one state that disables the
            // widening outright; 0 is a legitimately empty baseline (nothing
            // qualified when the switch turned on — everything after it is new).
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "auto-check loaded: enabled=$enabled baseline=${baseline?.size ?: -1}"
            )
            sAutoScanMs = 0
        }
        sAutoCheckEnabled = enabled
        sAutoBaseline = baseline
    }

    private fun loadExperimentSwitchSnapshots(prefs: SharedPreferences) {
        sWifiWeakSignalSwitchRelaxed =
            prefs.getBoolean(Prefs.KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED, false)
        sWifiWeakSignalFloor = Prefs.sanitizeWeakSignalFloor(
            prefs.getInt(Prefs.KEY_WIFI_WEAK_SIGNAL_FLOOR, Prefs.WIFI_WEAK_SIGNAL_FLOOR_DEFAULT)
        )
    }

    @Volatile
    private var remotePrefsObserverAttached = false

    internal fun setRemotePrefsObserverAttached(attached: Boolean) {
        remotePrefsObserverAttached = attached
    }

    private fun maybeScheduleStaleConfigReload(module: XposedInterface) {
        if (!remotePrefsObserverAttached &&
            SystemClock.uptimeMillis() - sAllowlistFreshMs >= HookerSupport.ALLOWLIST_STALE_MS
        ) {
            requestAllowlistReload(module)
        }
    }

    internal fun isWifiWeakSignalSwitchRelaxed(module: XposedInterface): Boolean {
        maybeScheduleStaleConfigReload(module)
        return sWifiWeakSignalSwitchRelaxed
    }

    internal fun wifiWeakSignalFloor(module: XposedInterface): Int {
        maybeScheduleStaleConfigReload(module)
        return sWifiWeakSignalFloor
    }

    /** Widening answer for one package (cached state, baseline re-checked). */
    private fun autoAllows(packageName: String?): Boolean {
        if (packageName == null || !sAutoCheckEnabled) {
            return false
        }
        val baseline = sAutoBaseline ?: return false
        if (baseline.contains(packageName)) {
            return false
        }
        return sAutoSet.contains(packageName)
    }

    /** Queue a re-scan if stale; work runs on the allowlist handler thread. */
    private fun touchAutoCheckFreshness(
        module: XposedInterface,
        systemContext: () -> Context?
    ) {
        if (!sAutoCheckEnabled || sAutoBaseline == null) {
            return
        }
        if (SystemClock.uptimeMillis() - sAutoScanMs < HookerSupport.ALLOWLIST_STALE_MS) {
            return
        }
        scheduleAutoScan(module, systemContext)
    }

    /**
     * Post one scan to the allowlist handler thread. Coalesced: a burst of
     * installs (or a decision stream during one) queues a single scan.
     */
    private fun scheduleAutoScan(
        module: XposedInterface,
        systemContext: () -> Context?
    ) {
        if (!sAutoCheckEnabled || sAutoBaseline == null) {
            return
        }
        if (!sAutoScanQueued.compareAndSet(false, true)) {
            return
        }
        try {
            allowlistBackgroundHandler().post {
                sAutoScanQueued.set(false)
                runAutoScan(module, systemContext)
            }
        } catch (t: Throwable) {
            sAutoScanQueued.set(false)
            module.logGated(Log.WARN, HookerSupport.TAG, "Failed to schedule the auto-check scan", t)
        }
    }

    /** Re-run the FCM scan and rebuild the widening set; failure keeps the previous set. */
    private fun runAutoScan(
        module: XposedInterface,
        systemContext: () -> Context?
    ) {
        val baseline = sAutoBaseline
        if (!sAutoCheckEnabled || baseline == null) {
            return
        }
        val sys = systemContext() ?: return
        val fcm = HashSet<String>()
        try {
            fcm.addAll(
                FcmAppScan.queryFcmPackages(sys.packageManager) { label, t ->
                    module.logGated(Log.WARN, HookerSupport.TAG, label, t)
                }
            )
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "auto-check scan failed", t)
            return
        }
        // Also scan secondary users (e.g. MIUI Dual Apps / XSpace userId=999,
        // work profiles) so FCM clients installed only outside user 0 are picked up.
        for (userHandle in HookerSupport.allUserHandles(sys)) {
            if (HookerSupport.userIdOf(userHandle) == 0) continue
            try {
                val userContext = HookerSupport.createContextForUser(sys, userHandle) ?: continue
                fcm.addAll(
                    FcmAppScan.queryFcmPackages(userContext.packageManager) { label, t ->
                        module.logGated(Log.WARN, HookerSupport.TAG, "$label ($userHandle)", t)
                    }
                )
            } catch (t: Throwable) {
                module.logGated(
                    Log.WARN, HookerSupport.TAG,
                    "auto-check scan failed for $userHandle (non-fatal)", t
                )
            }
        }
        val widened = HashSet(fcm)
        widened.removeAll(baseline)
        if (widened != sAutoSet) {
            // Content change only, mirroring the allowlist line: the counts are
            // the part a troubleshooting session can act on.
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "auto-check scan: fcm=${fcm.size} widened=${widened.size}"
            )
        }
        sAutoSet = widened
        sAutoScanMs = SystemClock.uptimeMillis()
    }

    internal fun hookAllowlist(
        module: XposedInterface,
        systemContext: () -> Context?
    ) {
        loadAllowlistFromRemotePrefs(module)
        installAllowlistReceiverAsync(module, systemContext)
    }

    @Volatile
    private var allowlistReceiverRegistered = false
    private val allowlistRegistering = AtomicBoolean(false)
    private val allowlistReloadQueued = AtomicBoolean(false)

    @Volatile
    private var sAllowlistReadMs = 0L

    /** Last SUCCESSFUL allowlist read; drives the lazy stale check in [getFcmAllowlist]. */
    @Volatile
    private var sAllowlistFreshMs = 0L

    /** Consecutive failed allowlist reads; grows the retry backoff, reset on success. */
    @Volatile
    private var sAllowlistFailureStreak = 0

    @Volatile
    private var allowlistHandler: Handler? = null

    private fun allowlistBackgroundHandler(): Handler {
        val handler = allowlistHandler
        if (handler != null) {
            return handler
        }
        synchronized(this) {
            if (allowlistHandler == null) {
                val thread = HandlerThread("fcmlive-allowlist")
                thread.start()
                allowlistHandler = Handler(thread.looper)
            }
            return allowlistHandler!!
        }
    }

    internal fun requestAllowlistReload(module: XposedInterface) {
        val sinceLastRead = SystemClock.uptimeMillis() - sAllowlistReadMs
        if (sinceLastRead >= HookerSupport.ALLOWLIST_RELOAD_MIN_MS) {
            allowlistBackgroundHandler().post { loadAllowlistFromRemotePrefs(module) }
            return
        }
        if (!allowlistReloadQueued.compareAndSet(false, true)) {
            return
        }
        allowlistBackgroundHandler().postDelayed({
            allowlistReloadQueued.set(false)
            loadAllowlistFromRemotePrefs(module)
        }, HookerSupport.ALLOWLIST_RELOAD_MIN_MS - sinceLastRead)
    }

    private fun installAllowlistReceiverAsync(
        module: XposedInterface,
        systemContext: () -> Context?
    ) {
        if (allowlistReceiverRegistered) {
            return
        }
        val t = Thread({
            // Early boot is why this loop exists, so an early failure is the
            // expected case, not the reportable one: at uptime ~13s
            // `ContextImpl.registerReceiverInternal` still holds a null
            // IActivityManager and throws NPE; the retry then succeeds a few
            // seconds later (observed on device 2026-10-05: attempt 0 at
            // 23:03:14.787 failed, an attempt 3s later logged "installed").
            // Only the final attempt reports the throwable — reporting attempt 0
            // would put a stack trace in every single boot log for something that
            // heals itself 3s later, and would then let the once-per-boot guard
            // swallow a genuine failure on the lazy path.
            for (attempt in 0 until HookerSupport.ALLOWLIST_REGISTER_MAX_ATTEMPTS) {
                val lastAttempt = attempt == HookerSupport.ALLOWLIST_REGISTER_MAX_ATTEMPTS - 1
                if (registerAllowlistReceiver(module, systemContext, reportFailure = lastAttempt)) {
                    return@Thread
                }
                if (lastAttempt) {
                    break
                }
                try {
                    Thread.sleep(HookerSupport.ALLOWLIST_REGISTER_RETRY_MS)
                } catch (e: InterruptedException) {
                    return@Thread
                }
            }
            module.logGated(
                Log.WARN, HookerSupport.TAG, "Allowlist receiver not installed during boot;" +
                    " falling back to lazy registration"
            )
        }, "fcmlive-allowlist-register")
        t.isDaemon = true
        t.start()
    }

    /**
     * Lazy-reload bookkeeping shared by every allowlist read: make sure the
     * receiver is registered, and nudge a reload if the in-memory copy has gone
     * stale without one. Split out so [allowlistContains] can do a membership test
     * without the defensive copy [getFcmAllowlist] makes for callers that walk the
     * set — the broadcast / autostart gates ask "is this package on the list"
     * thousands of times and never need the list itself.
     */
    private fun touchAllowlistFreshness(
        module: XposedInterface,
        systemContext: () -> Context?
    ) {
        registerAllowlistReceiver(module, systemContext)
        if (!remotePrefsObserverAttached &&
            SystemClock.uptimeMillis() - sAllowlistFreshMs >= HookerSupport.ALLOWLIST_STALE_MS
        ) {
            requestAllowlistReload(module)
        }
        // The auto-check scan rides the same freshness idea: answer from the
        // cached set, re-scan in the background when it has gone stale.
        touchAutoCheckFreshness(module, systemContext)
    }

    internal fun getFcmAllowlist(
        module: XposedInterface,
        systemContext: () -> Context?
    ): Set<String> {
        touchAllowlistFreshness(module, systemContext)
        // A copy: callers that walk this (the autostart migration, the apply pass) must
        // not see sAllowlist swapped out from under them mid-iteration by a reload.
        val merged = HashSet(sAllowlist)
        // Auto-check widening, with the baseline filter re-applied at read time:
        // sAutoSet excludes the baseline as of its own scan, and a baseline that
        // changed since must not leak a package back in through the cached set.
        val baseline = sAutoBaseline
        if (sAutoCheckEnabled && baseline != null) {
            for (pkg in sAutoSet) {
                if (!baseline.contains(pkg)) {
                    merged.add(pkg)
                }
            }
        }
        return merged
    }

    /** Membership without the copy — the hot path for the gates. */
    internal fun allowlistContains(
        module: XposedInterface,
        systemContext: () -> Context?,
        packageName: String?
    ): Boolean {
        touchAllowlistFreshness(module, systemContext)
        // sAllowlist is only ever replaced wholesale (never mutated in place), so a
        // volatile read is a stable snapshot; no copy needed for a single contains().
        if (sAllowlist.contains(packageName)) {
            return true
        }
        return autoAllows(packageName)
    }

    /**
     * The single decision point: may the module act for [packageName]?
     *
     * The allowlist is the only control, and it always narrows — there is no
     * global "release everything" switch any more:
     *
     * - an app on the list gets help;
     * - an app off the list gets none of it, so the ROM's own verdict stands;
     * - an **empty** list is "nothing is selected", so every app is off the list
     *   and every restriction stays in force. The user releases restrictions one
     *   app at a time by checking it.
     *
     * GMS is exempt unconditionally. That is the whole point of the module — the
     * GMS/FCM chain itself is never narrowed, whatever the list holds — and it
     * also keeps `isNeedCachedBroadcast` safe, the one call site that cannot
     * check the caller and whose callee is sometimes GMS itself.
     *
     * 2026-10-02: replaced the former `shouldApply` + `shouldWake` pair.
     * 2026-10-09: the `tier` argument and the old strict-mode escape are gone —
     * the allowlist now narrows every gate alike, empty list included.
     */
    internal fun moduleAppliesTo(
        module: XposedInterface,
        systemContext: () -> Context?,
        packageName: String?
    ): Boolean {
        if (HookerSupport.GMS_PACKAGE_NAME == packageName || HookerSupport.GMS_PERSISTENT_PROCESS_NAME == packageName) {
            return true
        }
        return allowlistContains(module, systemContext, packageName)
    }

    /**
     * @param reportFailure log the throwable when this attempt fails. The boot
     *   retry loop passes `false` for every attempt but the last, because an
     *   early-boot failure is expected and self-healing: reporting it would put a
     *   stack trace in every boot log and consume the once-per-boot guard before
     *   a genuine failure could use it.
     */
    private fun registerAllowlistReceiver(
        module: XposedInterface,
        systemContext: () -> Context?,
        reportFailure: Boolean = true
    ): Boolean {
        if (allowlistReceiverRegistered) {
            return true
        }
        if (!allowlistRegistering.compareAndSet(false, true)) {
            return allowlistReceiverRegistered
        }
        try {
            val sys = systemContext() ?: return false
            val handler = allowlistBackgroundHandler()
            // Config sync is driven directly by RemotePrefsObserver (libxposed
            // OnSharedPreferenceChangeListener); only system-protected package
            // broadcasts remain here to trigger the auto-check FCM scan on new
            // installs / updates.
            val packageReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        Intent.ACTION_PACKAGE_ADDED,
                        Intent.ACTION_PACKAGE_REPLACED -> scheduleAutoScan(module, systemContext)
                    }
                }
            }
            val packageFilter = IntentFilter(Intent.ACTION_PACKAGE_ADDED)
            packageFilter.addAction(Intent.ACTION_PACKAGE_REPLACED)
            packageFilter.addDataScheme("package")
            sys.registerReceiver(
                packageReceiver, packageFilter, null, handler, Context.RECEIVER_EXPORTED
            )
            allowlistReceiverRegistered = true
            module.logGated(Log.INFO, HookerSupport.TAG, "Package event receiver installed (auto-check scan)")
            return true
        } catch (e: Throwable) {
            // The boot retry loop reports only its final attempt, so it stays
            // silent here. The lazy path — this method called straight from
            // getFcmAllowlist — reports, because before there was any logging at
            // all a failure there left the allowlist quietly stale with nothing
            // in the log to say why.
            if (reportFailure) {
                logAllowlistRegisterFailureOnce(module, e)
            }
            return false
        } finally {
            allowlistRegistering.set(false)
        }
    }

    @Volatile
    private var allowlistRegisterFailureLogged = false

    /**
     * Once per boot. Callers are the lazy path and the boot loop's final attempt.
     * The guard matters because the lazy path runs inside a hook callback
     * (getFcmAllowlist is on the hot path), which would otherwise repeat the same
     * stack trace on every wake.
     */
    private fun logAllowlistRegisterFailureOnce(module: XposedInterface, t: Throwable) {
        if (allowlistRegisterFailureLogged) {
            return
        }
        allowlistRegisterFailureLogged = true
        module.logGated(Log.WARN, HookerSupport.TAG, "Allowlist receiver registration failed", t)
    }
}
