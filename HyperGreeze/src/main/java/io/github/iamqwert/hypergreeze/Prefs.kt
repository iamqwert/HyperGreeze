package io.github.iamqwert.hypergreeze

import android.content.Context
import android.content.SharedPreferences
import java.util.Collections
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * FCM wake allowlist, shared between the module's settings UI (app process) and
 * the Xposed hooks (system_server) via libxposed's cross-process remote
 * preferences (`XposedInterface.getRemotePreferences`).
 *
 * system_server cannot read the module's private files (SELinux MLS categories)
 * and querying an on-demand provider is unreliable, so we use the framework's
 * own cross-process prefs as the single source of truth. libxposed delivers
 * every commit to both `system_server` and `com.miui.powerkeeper` through
 * `RemotePrefsObserver`.
 *
 * A local private-prefs mirror is kept so the settings UI can sort allowlisted
 * apps to the top immediately on launch, before libxposed finishes binding.
 *
 * Master / sub switch rule: a sub switch hidden inside `AnimatedVisibility` is
 * still a stored pref, so a hook that read only the sub key would keep acting
 * after the master is turned off. New master/sub pairs must gate every hook
 * read on the master (`isSleepKeepaliveDataEnabled()`), keep the sub inside the
 * master's visibility, and add the key to `MainActivity.reloadAllowlist`'s
 * pending-repair set. Non-boolean sub-options (like
 * `wifi_weak_signal_floor`) follow the same rule; the gate is structural and
 * the value is sanitized.
 *
 * Rare paths need an explicit "applied / handed back to the ROM" log line:
 * **never infer that a hook worked from the absence of a log line.**
 */
object Prefs {
    const val MODULE_PKG = "io.github.iamqwert.hypergreeze"
    /** Remote prefs group shared by the app process and system_server. */
    const val GROUP_CONFIG = "config"
    const val KEY_ALLOWLIST = "allowlist"
    /** Local mirror group (UI-only; remote remains source of truth for hooks). */
    const val LOCAL_PREFS = "fcmlive_allowlist_cache"
    /** UI-only: set while the mirror holds edits the module service never saw. */
    private const val KEY_PENDING_PUSH = "allowlist_pending_push"
    /**
     * UI-only: "Exclude MiPush apps" filter — decides what the list offers,
     * not what the hooks do. Default on: a MiPush app is already reachable
     * through the vendor channel.
     */
    const val KEY_EXCLUDE_MIPUSH = "exclude_mipush_apps"
    /**
     * UI-only: "Show system apps". Persisted because a saveInstanceState bundle
     * does not survive a swipe-away from Recents. Default off.
     */
    const val KEY_SHOW_SYSTEM = "show_system_apps"
    /**
     * Remote + local: keep WiFi up during sleep — the master switch.
     *
     * OS4 sleep mode turns WiFi and mobile data off device-wide, so no
     * per-app whitelist can save the FCM channel. This switch stops the WiFi
     * cutoff; mobile data follows [KEY_SLEEP_KEEPALIVE_DATA]. Default off:
     * keeping a radio up all night defeats sleep mode's power saving.
     */
    const val KEY_SLEEP_KEEPALIVE = "sleep_keepalive"
    /** UI-only: set while the mirror holds a keepalive change the module never saw. */
    private const val KEY_SLEEP_KEEPALIVE_PENDING_PUSH = "sleep_keepalive_pending_push"

    /**
     * Remote + local: keep mobile data up during sleep — sub-switch of
     * [KEY_SLEEP_KEEPALIVE]. Honoured only while the master is on; turning
     * the master off writes this key off in the UI and hooks gate on the
     * master at read time. Default off.
     */
    const val KEY_SLEEP_KEEPALIVE_DATA = "sleep_keepalive_data"
    /** UI-only: set while the mirror holds a data-keepalive change the module never saw. */
    private const val KEY_SLEEP_KEEPALIVE_DATA_PENDING_PUSH = "sleep_keepalive_data_pending_push"

    /**
     * Remote + local: stop PowerKeeper from hardcoding WeChat onto the
     * doze-exempt list on every power-mode change. The intended end state is
     * 「优化」; the user still has to set WeChat to 「优化」 by hand once this
     * keeps it from being undone. Default off.
     */
    const val KEY_WECHAT_DOZE_KEEPOUT = "wechat_doze_keepout"
    /** UI-only: set while the mirror holds a keepout change the module never saw. */
    private const val KEY_WECHAT_DOZE_KEEPOUT_PENDING_PUSH = "wechat_doze_keepout_pending_push"

    /**
     * Remote + local: relax the WiFi weak-signal switch. The ROM's scorer
     * marks a network unusable below a hardcoded 50; this hook clamps the
     * score in one in-flight call so the verdict is never published, without
     * persisting anything. Default off: it keeps the device on WiFi the ROM
     * judged too weak.
     */
    const val KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED = "wifi_weak_signal_switch_relaxed"
    /** UI-only: set while the mirror holds a relaxed-switch change the module never saw. */
    private const val KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED_PENDING_PUSH =
        "wifi_weak_signal_switch_relaxed_pending_push"

    /**
     * Remote + local: lowest score still rescued by the weak-signal switch —
     * sub-option of [KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED]. Below this the ROM
     * handles the network switch as usual. Continuous 30..50 (50 equals the
     * ROM's own threshold, i.e. no intervention); default 45.
     */
    const val KEY_WIFI_WEAK_SIGNAL_FLOOR = "wifi_weak_signal_floor"
    /** UI-only: set while the mirror holds a floor change the module never saw. */
    private const val KEY_WIFI_WEAK_SIGNAL_FLOOR_PENDING_PUSH =
        "wifi_weak_signal_floor_pending_push"
    /** Lowest floor offered by the stepless slider: [KEY_WIFI_WEAK_SIGNAL_FLOOR]. */
    const val WIFI_WEAK_SIGNAL_FLOOR_MIN = 30
    /** Highest floor offered by the stepless slider; equal to the ROM's usable cutoff. */
    const val WIFI_WEAK_SIGNAL_FLOOR_MAX = 50
    /** Default floor: see [KEY_WIFI_WEAK_SIGNAL_FLOOR]. */
    const val WIFI_WEAK_SIGNAL_FLOOR_DEFAULT = 45

    /**
     * Remote + local: "show debug logs". Off keeps only warnings/errors/fatal
     * lines in the module log; on restores the full stream (install passes,
     * per-push verdicts, probes). Lines are still written either way. Default
     * off.
     */
    const val KEY_DEBUG_LOG = "debug_log"
    /** UI-only: set while the mirror holds a debug-log change the module never saw. */
    private const val KEY_DEBUG_LOG_PENDING_PUSH = "debug_log_pending_push"

    /** UI-only: how many events the records archive keeps. Never read by hooks. */
    const val KEY_RECORD_ROWS = "record_rows_limit"

    /** The menu's values, in the order of `R.array.record_rows_entries`. */
    val RECORD_ROWS_CHOICES = intArrayOf(200, 300, 500, 800, 1_200)

    /**
     * The out-of-the-box cap; always one of [RECORD_ROWS_CHOICES]. One capture
     * holds only the ring's last ~200 lines, so 500 covers a few captures
     * without turning the file into an audit log.
     */
    const val DEFAULT_RECORD_ROWS = 500

    /**
     * UI-only: 「预测性返回」 — whether the back gesture previews the return.
     * The library's preview has no off switch, so [MainActivity] stands a
     * plain back handler above it when this is false. Default on.
     */
    const val KEY_PREDICTIVE_BACK = "predictive_back"

    /**
     * Remote + local: auto-check newly installed FCM apps. The hook cannot
     * write the allowlist, so the effective list becomes
     * `allowlist ∪ (scan now − baseline)`. Written in one transaction with
     * [KEY_AUTO_CHECK_BASELINE]; default off.
     */
    const val KEY_AUTO_CHECK_NEW = "auto_check_new_apps"
    /**
     * Remote + local: packages [KEY_AUTO_CHECK_NEW] must never widen for —
     * the FCM set at the moment the switch was turned on, plus every package
     * the user later unchecks. Never cleared.
     */
    const val KEY_AUTO_CHECK_BASELINE = "auto_check_baseline"
    /** UI-only: set while the mirror holds an auto-check change the module never saw. */
    private const val KEY_AUTO_CHECK_PENDING_PUSH = "auto_check_pending_push"

    /**
     * Remote prefs handle published by the settings UI once libxposed binds, so
     * other screens (e.g. About) can read/write the allowlist without binding a
     * second service listener. Null when the module service is not bound.
     */
    @Volatile
    private var sRemotePrefs: SharedPreferences? = null

    @JvmStatic
    fun setRemote(remotePrefs: SharedPreferences?) {
        sRemotePrefs = remotePrefs
    }

    @JvmStatic
    fun remote(): SharedPreferences? = sRemotePrefs

    /** Package names the user allows FCM to wake / auto-launch. */
    @JvmStatic
    fun readAllowlist(remotePrefs: SharedPreferences?): MutableSet<String> {
        return readSet(remotePrefs)
    }

    @JvmStatic
    fun readLocalAllowlist(context: Context): MutableSet<String> {
        return readSet(localPrefs(context))
    }

    /** Copied defensively: callers mutate the result, and the stored set is shared. */
    private fun readSet(prefs: SharedPreferences?): MutableSet<String> {
        if (prefs == null) {
            return HashSet()
        }
        val set = prefs.getStringSet(KEY_ALLOWLIST, Collections.emptySet())
        return if (set != null) HashSet(set) else HashSet()
    }

    @JvmStatic
    fun writeLocalAllowlist(context: Context, allowlist: Set<String>) {
        localPrefs(context).edit().putStringSet(KEY_ALLOWLIST, HashSet(allowlist)).apply()
    }

    /**
     * True when the local mirror holds edits the module service never received
     * (it was unbound when the user made them); the next bind pushes them up
     * instead of adopting the older remote set.
     */
    @JvmStatic
    fun hasPendingPush(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_PENDING_PUSH, false)
    }

    private fun markPendingPush(context: Context) {
        localPrefs(context).edit().putBoolean(KEY_PENDING_PUSH, true).apply()
    }

    private fun clearPendingPush(context: Context) {
        localPrefs(context).edit().putBoolean(KEY_PENDING_PUSH, false).apply()
    }

    /**
     * Sleep-keepalive value as the UI last left it; the mirror is what the
     * settings page shows.
     */
    @JvmStatic
    fun readLocalSleepKeepalive(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_SLEEP_KEEPALIVE, false)
    }

    /** Sleep-keepalive counterpart of [hasPendingPush]. */
    @JvmStatic
    fun hasPendingSleepKeepalivePush(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_SLEEP_KEEPALIVE_PENDING_PUSH, false)
    }

    /** Writes the mirror and remote; the PowerKeeper hook reads lazily, so no reboot. */
    @JvmStatic
    fun writeSleepKeepalive(
        context: Context,
        remotePrefs: SharedPreferences?,
        enabled: Boolean
    ) {
        val app = appContext(context)
        localPrefs(app).edit().putBoolean(KEY_SLEEP_KEEPALIVE, enabled).apply()
        if (remotePrefs == null) {
            localPrefs(app).edit().putBoolean(KEY_SLEEP_KEEPALIVE_PENDING_PUSH, true).apply()
            return
        }
        localPrefs(app).edit().putBoolean(KEY_SLEEP_KEEPALIVE_PENDING_PUSH, false).apply()
        WRITER.execute {
            try {
                remotePrefs.edit().putBoolean(KEY_SLEEP_KEEPALIVE, enabled).commit()
            } catch (t: Throwable) {
                localPrefs(app).edit().putBoolean(KEY_SLEEP_KEEPALIVE_PENDING_PUSH, true).apply()
            }
        }
    }

    /** Sleep-keepalive data switch value as the UI last left it. */
    @JvmStatic
    fun readLocalSleepKeepaliveData(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_SLEEP_KEEPALIVE_DATA, false)
    }

    /** Sleep-keepalive data counterpart of [hasPendingPush]. */
    @JvmStatic
    fun hasPendingSleepKeepaliveDataPush(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_SLEEP_KEEPALIVE_DATA_PENDING_PUSH, false)
    }

    /** Same shape as [writeSleepKeepalive]. */
    @JvmStatic
    fun writeSleepKeepaliveData(
        context: Context,
        remotePrefs: SharedPreferences?,
        enabled: Boolean
    ) {
        val app = appContext(context)
        localPrefs(app).edit().putBoolean(KEY_SLEEP_KEEPALIVE_DATA, enabled).apply()
        if (remotePrefs == null) {
            localPrefs(app).edit().putBoolean(KEY_SLEEP_KEEPALIVE_DATA_PENDING_PUSH, true).apply()
            return
        }
        localPrefs(app).edit().putBoolean(KEY_SLEEP_KEEPALIVE_DATA_PENDING_PUSH, false).apply()
        WRITER.execute {
            try {
                remotePrefs.edit().putBoolean(KEY_SLEEP_KEEPALIVE_DATA, enabled).commit()
            } catch (t: Throwable) {
                localPrefs(app).edit()
                    .putBoolean(KEY_SLEEP_KEEPALIVE_DATA_PENDING_PUSH, true).apply()
            }
        }
    }

    /**
     * WeChat-doze-keepout value as the UI last left it; the mirror is what the
     * settings page shows.
     */
    @JvmStatic
    fun readLocalWechatDozeKeepout(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_WECHAT_DOZE_KEEPOUT, false)
    }

    /** WeChat-doze-keepout counterpart of [hasPendingPush]. */
    @JvmStatic
    fun hasPendingWechatDozeKeepoutPush(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_WECHAT_DOZE_KEEPOUT_PENDING_PUSH, false)
    }

    /** Same shape as [writeSleepKeepalive]. */
    @JvmStatic
    fun writeWechatDozeKeepout(
        context: Context,
        remotePrefs: SharedPreferences?,
        enabled: Boolean
    ) {
        val app = appContext(context)
        localPrefs(app).edit().putBoolean(KEY_WECHAT_DOZE_KEEPOUT, enabled).apply()
        if (remotePrefs == null) {
            localPrefs(app).edit().putBoolean(KEY_WECHAT_DOZE_KEEPOUT_PENDING_PUSH, true).apply()
            return
        }
        localPrefs(app).edit().putBoolean(KEY_WECHAT_DOZE_KEEPOUT_PENDING_PUSH, false).apply()
        WRITER.execute {
            try {
                remotePrefs.edit().putBoolean(KEY_WECHAT_DOZE_KEEPOUT, enabled).commit()
            } catch (t: Throwable) {
                localPrefs(app).edit().putBoolean(KEY_WECHAT_DOZE_KEEPOUT_PENDING_PUSH, true).apply()
            }
        }
    }

    /** Relaxed WiFi weak-signal switch value as the UI last left it. */
    @JvmStatic
    fun readLocalWifiWeakSignalSwitchRelaxed(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED, false)
    }

    /** Relaxed WiFi weak-signal switch counterpart of [hasPendingPush]. */
    @JvmStatic
    fun hasPendingWifiWeakSignalSwitchRelaxedPush(context: Context): Boolean {
        return localPrefs(context)
            .getBoolean(KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED_PENDING_PUSH, false)
    }

    /** Same shape as [writeSleepKeepalive]. */
    @JvmStatic
    fun writeWifiWeakSignalSwitchRelaxed(
        context: Context,
        remotePrefs: SharedPreferences?,
        enabled: Boolean
    ) {
        val app = appContext(context)
        localPrefs(app).edit().putBoolean(KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED, enabled).apply()
        if (remotePrefs == null) {
            localPrefs(app).edit()
                .putBoolean(KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED_PENDING_PUSH, true).apply()
            return
        }
        localPrefs(app).edit()
            .putBoolean(KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED_PENDING_PUSH, false).apply()
        WRITER.execute {
            try {
                remotePrefs.edit()
                    .putBoolean(KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED, enabled).commit()
            } catch (t: Throwable) {
                localPrefs(app).edit()
                    .putBoolean(KEY_WIFI_WEAK_SIGNAL_SWITCH_RELAXED_PENDING_PUSH, true).apply()
            }
        }
    }

    /** True when [value] is within the stepless slider's range. */
    @JvmStatic
    fun isValidWeakSignalFloor(value: Int): Boolean {
        return value in WIFI_WEAK_SIGNAL_FLOOR_MIN..WIFI_WEAK_SIGNAL_FLOOR_MAX
    }

    /** Out-of-range values fall back to the default rather than acting on an unknown depth. */
    @JvmStatic
    fun sanitizeWeakSignalFloor(value: Int): Int {
        return if (isValidWeakSignalFloor(value)) value else WIFI_WEAK_SIGNAL_FLOOR_DEFAULT
    }

    /** Weak-signal floor as the UI last left it, sanitized the same way the hook does. */
    @JvmStatic
    fun readLocalWifiWeakSignalFloor(context: Context): Int {
        return sanitizeWeakSignalFloor(
            localPrefs(context).getInt(KEY_WIFI_WEAK_SIGNAL_FLOOR, WIFI_WEAK_SIGNAL_FLOOR_DEFAULT)
        )
    }

    /** Weak-signal floor counterpart of [hasPendingPush]. */
    @JvmStatic
    fun hasPendingWifiWeakSignalFloorPush(context: Context): Boolean {
        return localPrefs(context)
            .getBoolean(KEY_WIFI_WEAK_SIGNAL_FLOOR_PENDING_PUSH, false)
    }

    /** Same shape as [writeSleepKeepalive], writing an Int. */
    @JvmStatic
    fun writeWifiWeakSignalFloor(
        context: Context,
        remotePrefs: SharedPreferences?,
        floor: Int
    ) {
        val value = sanitizeWeakSignalFloor(floor)
        val app = appContext(context)
        localPrefs(app).edit().putInt(KEY_WIFI_WEAK_SIGNAL_FLOOR, value).apply()
        if (remotePrefs == null) {
            localPrefs(app).edit()
                .putBoolean(KEY_WIFI_WEAK_SIGNAL_FLOOR_PENDING_PUSH, true).apply()
            return
        }
        localPrefs(app).edit()
            .putBoolean(KEY_WIFI_WEAK_SIGNAL_FLOOR_PENDING_PUSH, false).apply()
        WRITER.execute {
            try {
                remotePrefs.edit().putInt(KEY_WIFI_WEAK_SIGNAL_FLOOR, value).commit()
            } catch (t: Throwable) {
                localPrefs(app).edit()
                    .putBoolean(KEY_WIFI_WEAK_SIGNAL_FLOOR_PENDING_PUSH, true).apply()
            }
        }
    }

    /** Debug-log switch value as the UI last left it. */
    @JvmStatic
    fun readLocalDebugLog(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_DEBUG_LOG, false)
    }

    /** Debug-log counterpart of [hasPendingPush]. */
    @JvmStatic
    fun hasPendingDebugLogPush(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_DEBUG_LOG_PENDING_PUSH, false)
    }

    /** Same shape as [writeSleepKeepalive]. */
    @JvmStatic
    fun writeDebugLog(
        context: Context,
        remotePrefs: SharedPreferences?,
        enabled: Boolean
    ) {
        val app = appContext(context)
        localPrefs(app).edit().putBoolean(KEY_DEBUG_LOG, enabled).apply()
        if (remotePrefs == null) {
            localPrefs(app).edit()
                .putBoolean(KEY_DEBUG_LOG_PENDING_PUSH, true).apply()
            return
        }
        localPrefs(app).edit()
            .putBoolean(KEY_DEBUG_LOG_PENDING_PUSH, false).apply()
        WRITER.execute {
            try {
                remotePrefs.edit().putBoolean(KEY_DEBUG_LOG, enabled).commit()
            } catch (t: Throwable) {
                localPrefs(app).edit()
                    .putBoolean(KEY_DEBUG_LOG_PENDING_PUSH, true).apply()
            }
        }
    }

    /** 记录页归档的行数上限；不在档位上的值（手改 prefs、菜单将来再变）回默认。 */
    @JvmStatic
    fun readRecordRows(context: Context): Int {
        val stored = localPrefs(context).getInt(KEY_RECORD_ROWS, DEFAULT_RECORD_ROWS)
        return if (stored in RECORD_ROWS_CHOICES) stored else DEFAULT_RECORD_ROWS
    }

    /** Persist the chosen row cap; the next capture applies it. */
    @JvmStatic
    fun writeRecordRows(context: Context, rows: Int) {
        if (rows !in RECORD_ROWS_CHOICES) return
        localPrefs(appContext(context)).edit().putInt(KEY_RECORD_ROWS, rows).apply()
    }

    /** [KEY_PREDICTIVE_BACK] as the settings switch last left it. */
    @JvmStatic
    fun readPredictiveBack(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_PREDICTIVE_BACK, true)
    }

    /** Persist 预测性返回; [MainActivity]'s page stack updates its own state on toggle. */
    @JvmStatic
    fun writePredictiveBack(context: Context, enabled: Boolean) {
        localPrefs(appContext(context)).edit().putBoolean(KEY_PREDICTIVE_BACK, enabled).apply()
    }

    /** Auto-check switch value as the UI last left it. */
    @JvmStatic
    fun readLocalAutoCheckNew(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_AUTO_CHECK_NEW, false)
    }

    /** Auto-check counterpart of [hasPendingPush]. */
    @JvmStatic
    fun hasPendingAutoCheckPush(context: Context): Boolean {
        return localPrefs(context).getBoolean(KEY_AUTO_CHECK_PENDING_PUSH, false)
    }

    /** Null when never written; an empty written set is a real answer. */
    @JvmStatic
    fun readLocalAutoCheckBaseline(context: Context): Set<String>? {
        return localPrefs(context).getStringSet(KEY_AUTO_CHECK_BASELINE, null)
    }

    private fun markPendingAutoCheckPush(context: Context) {
        localPrefs(context).edit().putBoolean(KEY_AUTO_CHECK_PENDING_PUSH, true).apply()
    }

    private fun clearPendingAutoCheckPush(context: Context) {
        localPrefs(context).edit().putBoolean(KEY_AUTO_CHECK_PENDING_PUSH, false).apply()
    }

    /**
     * Write the auto-check switch and its baseline in one transaction: the hook
     * widens for any package in neither the allowlist nor the baseline, so a
     * toggle without a baseline would widen for every FCM app.
     */
    @JvmStatic
    fun writeAutoCheckEnable(
        context: Context,
        remotePrefs: SharedPreferences?,
        enabled: Boolean,
        baseline: Set<String>
    ) {
        val copy = HashSet(baseline)
        val app = appContext(context)
        localPrefs(app).edit()
            .putBoolean(KEY_AUTO_CHECK_NEW, enabled)
            .putStringSet(KEY_AUTO_CHECK_BASELINE, copy)
            .apply()
        if (remotePrefs == null) {
            markPendingAutoCheckPush(app)
            return
        }
        clearPendingAutoCheckPush(app)
        WRITER.execute {
            try {
                remotePrefs.edit()
                    .putBoolean(KEY_AUTO_CHECK_NEW, enabled)
                    .putStringSet(KEY_AUTO_CHECK_BASELINE, copy)
                    .commit()
            } catch (t: Throwable) {
                markPendingAutoCheckPush(app)
            }
        }
    }

    /**
     * Grow the baseline by packages the user just unchecked, so the dynamic
     * widen does not put them straight back. Baseline membership is permanent.
     */
    @JvmStatic
    fun writeAutoCheckBaseline(
        context: Context,
        remotePrefs: SharedPreferences?,
        baseline: Set<String>
    ) {
        val copy = HashSet(baseline)
        val app = appContext(context)
        localPrefs(app).edit().putStringSet(KEY_AUTO_CHECK_BASELINE, copy).apply()
        if (remotePrefs == null) {
            markPendingAutoCheckPush(app)
            return
        }
        clearPendingAutoCheckPush(app)
        WRITER.execute {
            try {
                remotePrefs.edit().putStringSet(KEY_AUTO_CHECK_BASELINE, copy).commit()
            } catch (t: Throwable) {
                markPendingAutoCheckPush(app)
            }
        }
    }

    /**
     * Keys of experiments this version no longer has. Dropped on bind so a
     * config dump stops listing retired switches and a reused key cannot
     * inherit an old value. There is no expiry: keep an entry while any
     * installable version could still read it. Reasons live in
     * FCM_HOOK_TECH_DOC.md §3.1 / §5.8 / §6.2.
     */
    private val RETIRED_CONFIG_KEYS = arrayOf(
        "wake_stopped_packages",
        "wake_stopped_packages_pending_push",
        "wake_autostart_relaxed",
        "wake_autostart_relaxed_pending_push",
        "strict_mode",
        "strict_mode_pending_push",
        "wake_write_autostart_switch",
        "wake_write_autostart_switch_pending_push",
        // GCM reconnect repair: the GMS-side hook family was retired in 4.1.1.
        "gcm_reconnect_fix",
        "gcm_reconnect_fix_pending_push",
        "wake_write_autostart",
        "wake_write_autostart_pending_push",
        "autostart_restart_release",
        "autostart_restart_release_pending_push",
        "autostart_root_release",
        "autostart_root_release_pending_push",
        "autostart_gate_release",
        "autostart_gate_release_pending_push",
        // Freeze-time network release: the preserved socket cannot wake the process.
        "greeze_net_release",
        "greeze_net_release_pending_push",
        // Process-restart rung, retired 2026-12-08.
        "autostart_process_release",
        "autostart_process_release_pending_push",
        // Service-bind rung, retired 2026-12-14: c2dm cold start takes the broadcast path.
        "autostart_service_release",
        "autostart_service_release_pending_push",
        // OS3 SmartPower release, retired 2026-12-14.
        "smartpower_release",
        "smartpower_release_pending_push"
    )

    /**
     * Remove [RETIRED_CONFIG_KEYS] from both the local mirror and the remote
     * copy. Runs on every bind instead of once: with a null [remotePrefs] it
     * can only clean the mirror, and a "done" marker would leave the remote
     * dirty forever. Once clean it costs only reads.
     */
    @JvmStatic
    fun dropRetiredConfigKeys(context: Context, remotePrefs: SharedPreferences?) {
        val app = appContext(context)
        if (remotePrefs == null) {
            // Only the mirror is reachable this time. Clean it, and let the next
            // bind take the copy that matters.
            val local = localPrefs(app).edit()
            for (key in RETIRED_CONFIG_KEYS) {
                local.remove(key)
            }
            local.apply()
            return
        }
        if (RETIRED_CONFIG_KEYS.none { localPrefs(app).contains(it) } &&
            RETIRED_CONFIG_KEYS.none { remotePrefs.contains(it) }
        ) {
            return
        }
        WRITER.execute {
            try {
                val remote = remotePrefs.edit()
                for (key in RETIRED_CONFIG_KEYS) {
                    remote.remove(key)
                }
                remote.commit()
            } catch (ignored: Throwable) {
                // Left as it was: the call runs again on the next bind, so a
                // failed removal costs one more attempt and nothing else.
            }
            val local = localPrefs(app).edit()
            for (key in RETIRED_CONFIG_KEYS) {
                local.remove(key)
            }
            local.apply()
        }
    }

    private fun localPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(LOCAL_PREFS, Context.MODE_PRIVATE)
    }

    /** Application context where available, so async writes do not hold an Activity. */
    private fun appContext(context: Context): Context {
        val app = context.applicationContext
        return app ?: context
    }

    /**
     * Serialises allowlist writes: one background thread, in order, so a burst of
     * taps cannot interleave and lose the last write.
     */
    private val WRITER: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        val thread = Thread(runnable, "fcmlive-allowlist-write")
        thread.isDaemon = true
        thread
    }

    /**
     * Write the allowlist. The remote commit is synchronous cross-process work,
     * so it runs on [WRITER]; with a null [remotePrefs] the mirror keeps the
     * change and flags it for the next bind.
     */
    @JvmStatic
    fun writeAllowlist(
        context: Context,
        remotePrefs: SharedPreferences?,
        allowlist: Set<String>
    ) {
        val copy = HashSet(allowlist)
        val app = appContext(context)
        writeLocalAllowlist(app, copy)
        if (remotePrefs == null) {
            markPendingPush(app)
            return
        }
        clearPendingPush(app)
        WRITER.execute {
            try {
                remotePrefs.edit().putStringSet(KEY_ALLOWLIST, copy).commit()
            } catch (t: Throwable) {
                // A failed write must not pass for a live change: keep the flag so
                // the next bind pushes the mirror up again.
                markPendingPush(app)
            }
        }
    }
}
