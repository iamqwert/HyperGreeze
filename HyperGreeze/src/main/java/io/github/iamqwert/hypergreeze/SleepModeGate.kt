package io.github.iamqwert.hypergreeze

import android.content.Context
import android.os.Bundle
import android.telephony.TelephonyManager
import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Executable
import java.lang.reflect.Field

/** Sleep-mode network subsystem: legacy per-uid chain sentinels and the keepalive hooks. */
internal object SleepModeGate {

    /**
     * True when GMS was added to the sleep-mode network whitelist this session.
     * Skips the sleep-exit P4 nudge, which would tear down a healthy MCS.
     */
    @Volatile
    private var sGmsKeptOnSleepWhitelist = false

    /**
     * One-shot sentinel: the ROM ran the legacy per-uid sleep whitelist path.
     * Never fires on OS4/V816; a FIRED line means the device reading changed.
     */
    @Volatile
    private var sSleepWhitelistPathFired = false

    /** One-shot sentinel for [armSleepModeChain]; same job as its sibling above. */
    @Volatile
    private var sSleepChainPathFired = false

    /**
     * 本次开机是否进入过睡眠（`enableSleepModeChain(true)`）。退出 nudge 需要它，
     * 否则白名单臂未装/uid 解析失败会被误当成“网络被切”。用完清零。
     */
    @Volatile
    private var sSleepEntrySeen = false

    /**
     * Legacy MIUI sleep-mode per-uid network chain. Only a sentinel now:
     * OS4/V816 cuts radios in PowerKeeper and never runs this path. Each arm
     * logs once if the ROM actually executes it.
     */
    internal fun hookSleepModeNetworkPolicy(
        env: HookEnv,
        recoverGmsConnection: (Context) -> Unit
    ) {
        val module = env.module
        val serviceClass = try {
            env.classLoader.loadClass("com.android.server.net.MiuiNetworkPolicyManagerService")
        } catch (e: ClassNotFoundException) {
            env.logSkip("MiuiNetworkPolicyManagerService class absent, skip")
            return
        }
        val whitelistField = try {
            serviceClass.getDeclaredField("mSleepModeWhitelistUids")
                .also { it.isAccessible = true }
        } catch (e: NoSuchFieldException) {
            env.logSkipOtherGeneration(
                "MiuiNetworkPolicyManagerService.mSleepModeWhitelistUids (sleep-whitelist arm)"
            )
            null
        }
        val whitelistArmed = armSleepModeWhitelist(env, serviceClass, whitelistField)
        val chainArmed = armSleepModeChain(env, serviceClass, whitelistField, recoverGmsConnection)
        // One install-time line for both arms, so "no sentinel fired" is never
        // the only evidence: the log states which arms exist on this ROM and
        // what a FIRED line would mean.
        module.logGated(
            Log.INFO, HookerSupport.TAG,
            "Sleep-mode legacy per-uid chain armed: whitelist=$whitelistArmed, " +
                "chain=$chainArmed (sentinel: V816 cuts the network in PowerKeeper, " +
                "not here; a later 'sleep-mode sentinel: legacy path FIRED' line " +
                "means this ROM does run it and the assumption needs re-checking)"
        )
    }

    /**
     * Arm 1: inject GMS into `mSleepModeWhitelistUids` before the rules are
     * pushed to ConnectivityManager.
     *
     * @return true when the injection hook is installed.
     */
    private fun armSleepModeWhitelist(
        env: HookEnv,
        serviceClass: Class<*>,
        whitelistField: Field?
    ): Boolean {
        if (whitelistField == null) return false
        val module = env.module
        val applyMethod = try {
            serviceClass.getDeclaredMethod("setSleepModeWhitelistUidRules")
        } catch (e: NoSuchMethodException) {
            env.logSkipOtherGeneration(
                "MiuiNetworkPolicyManagerService#setSleepModeWhitelistUidRules " +
                    "(sleep-whitelist arm)"
            )
            return false
        }
        applyMethod.isAccessible = true
        env.hookE(applyMethod).intercept { chain: XposedInterface.Chain ->
            try {
                if (!sSleepWhitelistPathFired) {
                    sSleepWhitelistPathFired = true
                    module.logGated(
                        Log.INFO, HookerSupport.TAG,
                        "sleep-mode sentinel: legacy path FIRED — " +
                            "#setSleepModeWhitelistUidRules ran on this ROM, so this " +
                            "device no longer matches the V816 'sleep cuts the network " +
                            "in PowerKeeper, not here' reading"
                    )
                }
                addGmsToSleepModeWhitelist(module, whitelistField, chain.thisObject, env::gmsUid)
            } catch (t: Throwable) {
                module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to extend sleep-mode network whitelist", t)
            }
            chain.proceed()
        }
        module.deoptimize(applyMethod)
        return true
    }

    /**
     * Arm 2: the chain toggle. Entering records the whitelist size; leaving
     * carries the P4 recovery nudge, whose gate is described at the call site.
     *
     * @return true when the chain hook is installed.
     */
    private fun armSleepModeChain(
        env: HookEnv,
        serviceClass: Class<*>,
        whitelistField: Field?,
        recoverGmsConnection: (Context) -> Unit
    ): Boolean {
        val module = env.module
        val chainMethod = try {
            serviceClass.getDeclaredMethod(
                "enableSleepModeChain", Boolean::class.javaPrimitiveType
            )
        } catch (e: NoSuchMethodException) {
            env.logSkipOtherGeneration(
                "MiuiNetworkPolicyManagerService#enableSleepModeChain"
            )
            return false
        }
        chainMethod.isAccessible = true
        env.hookE(chainMethod).intercept { chain: XposedInterface.Chain ->
            var enabling = false
            try {
                enabling = chain.getArg(0) == true
                if (enabling) {
                    // Entry flag for the exit nudge gate.
                    sSleepEntrySeen = true
                    // One-time sentinel with the whitelist size we are about to iterate.
                    if (!sSleepChainPathFired) {
                        sSleepChainPathFired = true
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "sleep-mode sentinel: legacy path FIRED — " +
                                "#enableSleepModeChain ran on this ROM; sleep enters " +
                                "and exits through the per-uid chain here, not through " +
                                "PowerKeeper's radio cutoff"
                        )
                    }
                    module.logGated(
                        Log.INFO, HookerSupport.TAG,
                        "Sleep mode entering: chain enabled, whitelist size " +
                            sleepModeWhitelistSize(whitelistField, chain.thisObject)
                    )
                }
            } catch (t: Throwable) {
                module.logGated(
                    Log.ERROR, HookerSupport.TAG,
                    "Failed to evaluate MiuiNetworkPolicyManagerService#enableSleepModeChain", t
                )
            }
            val result = chain.proceed()
            try {
                if (!enabling) {
                    val entered = sSleepEntrySeen
                    sSleepEntrySeen = false
                    if (sGmsKeptOnSleepWhitelist) {
                        // GMS stayed in the whitelist: skip the P4 nudge, which would
                        // tear down its healthy MCS. The flag proves the uid rule was
                        // applied, not that the link stayed up (generation assumption).
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "Sleep mode exited: GMS was kept on the whitelist, " +
                                "skipping recovery nudge (MCS untouched; assumes the " +
                                "whitelist path means no radio was cut — on a ROM that " +
                                "also cuts them in PowerKeeper this skip is wrong)"
                        )
                    } else if (entered) {
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "Sleep mode exited: GMS not whitelisted (network was cut), " +
                                "nudging GMS to reconnect"
                        )
                        val context = env.systemContext()
                        if (context != null) {
                            // Reachable once per sleep session, so no throttle needed.
                            Thread({ recoverGmsConnection(context) }, "fcmlive-sleep-recover").apply {
                                isDaemon = true
                                start()
                            }
                        }
                    } else {
                        // No entry seen this boot: the false flag says nothing about the
                        // network, so skip the nudge rather than tear down a healthy MCS.
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "Sleep mode exited without a matching entry this boot; " +
                                "no reconnect nudge (per-uid path not observed)"
                        )
                    }
                    // Next session starts from a clean slate: the flag must reflect
                    // what happens in *that* session, not a stale previous one.
                    sGmsKeptOnSleepWhitelist = false
                }
            } catch (t: Throwable) {
                module.logGated(
                    Log.ERROR, HookerSupport.TAG,
                    "Failed to run MiuiNetworkPolicyManagerService#enableSleepModeChain post-hook", t
                )
            }
            result
        }
        module.deoptimize(chainMethod)
        return true
    }

    /**
     * Adds GMS to the "keep network during sleep mode" set. Called on the
     * service's own handler thread, right before the rules are pushed to
     * ConnectivityManager, so no other thread observes a half-updated set.
     */
    private fun addGmsToSleepModeWhitelist(
        module: XposedInterface,
        whitelistField: Field,
        owner: Any,
        gmsUid: () -> Int?
    ) {
        val raw = whitelistField.get(owner)
        if (raw !is MutableCollection<*>) {
            sGmsKeptOnSleepWhitelist = false
            module.logGated(
                Log.WARN, HookerSupport.TAG,
                "Sleep mode entering: whitelist field is ${raw?.javaClass?.name ?: "null"}, " +
                    "not a mutable collection, GMS not added"
            )
            return
        }
        @Suppress("UNCHECKED_CAST")
        val whitelist = raw as MutableCollection<Any?>
        val uid = gmsUid()
        if (uid == null) {
            sGmsKeptOnSleepWhitelist = false
            module.logGated(
                Log.WARN, HookerSupport.TAG,
                "Sleep mode entering: GMS uid unresolved, GMS not added"
            )
            return
        }
        if (whitelist.add(uid)) {
            sGmsKeptOnSleepWhitelist = true
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "Sleep mode entering: kept GMS (uid $uid) on the network whitelist"
            )
        } else {
            // Already present: either the ROM populated the set itself (which the
            // static analysis says it never does) or a previous pass left it there.
            sGmsKeptOnSleepWhitelist = true
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "Sleep mode entering: GMS (uid $uid) already whitelisted, size ${whitelist.size}"
            )
        }
    }

    /**
     * Read-only size of the sleep-mode whitelist, for diagnostics only.
     * Never throws: this runs inside a hook callback in system_server.
     *
     * Takes a nullable field because the chain arm is armed even when the
     * whitelist field is missing (the two arms are independent), and the size
     * is worth reporting either way — "field absent" is a different finding
     * from "present but empty".
     */
    private fun sleepModeWhitelistSize(whitelistField: Field?, owner: Any?): String {
        if (whitelistField == null) return "<field absent>"
        return try {
            val raw = whitelistField.get(owner)
            if (raw is Collection<*>) raw.size.toString() else "<not a collection>"
        } catch (t: Throwable) {
            "<unreadable>"
        }
    }

    /**
     * Sleep-mode network keepalive, hooked in PowerKeeper: `applySleepConfig`
     * turns WiFi and mobile data off outright, so these two cutoff calls are
     * stopped only when the stack carries `PhoneSleepModeController#applySleepConfig`.
     * The ROM's full path still runs so `SleepState` records what to restore.
     * WiFi follows the master key; mobile data follows its sub-key gated by the
     * master. If either cutoff method is missing, nothing is armed and the ROM
     * keeps its own policy (no fallback — a half-hook is worse than none).
     */
    internal fun hookSleepModeNetworkKeepalive(env: HookEnv) {
        val module = env.module
        val classLoader = env.classLoader
        val wifiMethod = try {
            classLoader.loadClass("android.net.wifi.WifiManager")
                .getDeclaredMethod("setWifiEnabled", Boolean::class.javaPrimitiveType)
        } catch (t: Throwable) {
            env.logSkip("WifiManager#setWifiEnabled absent, sleep-keepalive WiFi skip")
            null
        }
        val dataMethod = try {
            classLoader.loadClass("com.miui.powerkeeper.utils.CommonAdapter")
                .getDeclaredMethod(
                    "setDataEnabled",
                    TelephonyManager::class.java,
                    Boolean::class.javaPrimitiveType
                )
        } catch (t: Throwable) {
            env.logSkip("CommonAdapter#setDataEnabled absent, sleep-keepalive data skip")
            null
        }

        if (wifiMethod == null || dataMethod == null) {
            // Nothing armed and nothing pretending to be.
            module.logGated(
                Log.WARN, HookerSupport.TAG,
                "Sleep-mode network keepalive NOT armed: a cutoff method is " +
                    "missing, and there is no fallback (sleep mode will cut both " +
                    "radios as the ROM intends)"
            )
            return
        }

        wifiMethod.isAccessible = true
        env.hookE(wifiMethod).intercept { chain: XposedInterface.Chain ->
            var handled = false
            var override: Any? = null
            try {
                val enabling = chain.getArg(0) == true
                if (!enabling && calledFromSleepApply()) {
                    // One line per sleep entry either way, so the night's log states
                    // which policy ran instead of leaving it to be inferred.
                    if (!isSleepKeepaliveEnabled(module)) {
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "sleep-mode: WiFi left to the ROM policy (keepalive master switch off)"
                        )
                    } else {
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "sleep-mode: kept WiFi on (sleep would have turned it off)"
                        )
                        // Report success so the caller does not retry or log a failure.
                        handled = true
                        override = true
                    }
                }
            } catch (t: Throwable) {
                module.logGated(
                    Log.ERROR, HookerSupport.TAG,
                    "Failed to evaluate WifiManager#setWifiEnabled keepalive hook", t
                )
            }
            if (handled) override else chain.proceed()
        }
        module.deoptimize(wifiMethod)

        dataMethod.isAccessible = true
        env.hookE(dataMethod).intercept { chain: XposedInterface.Chain ->
            var handled = false
            try {
                val enabling = chain.getArg(1) == true
                if (!enabling && calledFromSleepApply()) {
                    // One line per sleep entry either way, so the night's log states
                    // which policy ran instead of leaving it to be inferred. The reason
                    // is either switch off: the master (WiFi) off also turns the data
                    // sub-switch off.
                    if (!isSleepKeepaliveDataEnabled(module)) {
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "sleep-mode: mobile data left to the ROM policy " +
                                "(mobile-data switch off, or Wi-Fi master switch off)"
                        )
                    } else {
                        // The data switch is a sub-switch: it only counts while the WiFi
                        // master is on, which [isSleepKeepaliveDataEnabled] already checked.
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "sleep-mode: kept mobile data on (Wi-Fi master and data sub-switch on)"
                        )
                        handled = true
                    }
                }
            } catch (t: Throwable) {
                module.logGated(
                    Log.ERROR, HookerSupport.TAG,
                    "Failed to evaluate CommonAdapter#setDataEnabled keepalive hook", t
                )
            }
            if (handled) null else chain.proceed()
        }
        module.deoptimize(dataMethod)

        // Nothing happens until a switch is on; say so, since both are off by default.
        module.logGated(
            Log.INFO, HookerSupport.TAG,
            "Sleep-mode network keepalive hooked: idle until an experiment " +
                "switch is on, then WiFi stays up under its master switch and " +
                "mobile data follows its sub-switch; the ROM runs its full " +
                "cutoff path so SleepState still records what to restore."
        )
    }

    /** True when the current call stack is a phone or pad sleep-mode entry applying its config. */
    private fun calledFromSleepApply(): Boolean {
        for (frame in Thread.currentThread().stackTrace) {
            if (frame.className in HookerSupport.SLEEP_CONTROLLER_CLASSES &&
                HookerSupport.SLEEP_APPLY_METHOD == frame.methodName
            ) {
                return true
            }
        }
        return false
    }

    @Volatile
    private var sleepSwitchesLoaded = false

    @Volatile
    private var sleepKeepaliveEnabled = false

    @Volatile
    private var sleepKeepaliveDataEnabled = false

    internal fun refreshSwitches(prefs: android.content.SharedPreferences) {
        sleepKeepaliveEnabled = prefs.getBoolean(Prefs.KEY_SLEEP_KEEPALIVE, false)
        // The mobile-data row only exists under the Wi-Fi master switch, so its
        // key is honoured only while the master is on — a leftover
        // sleep_keepalive_data=true with the master off (older builds, an
        // imported backup) must not keep the cellular radio up by itself.
        sleepKeepaliveDataEnabled = sleepKeepaliveEnabled &&
            prefs.getBoolean(Prefs.KEY_SLEEP_KEEPALIVE_DATA, false)
        sleepSwitchesLoaded = true
    }

    /**
     * WiFi keepalive master switch, served from the in-memory snapshot
     * maintained by [RemotePrefsObserver] (fail-closed default off), with a
     * lazy fallback only if the observer has not attached yet.
     */
    private fun isSleepKeepaliveEnabled(module: XposedInterface): Boolean {
        if (sleepSwitchesLoaded) {
            return sleepKeepaliveEnabled
        }
        return try {
            val prefs = module.getRemotePreferences(Prefs.GROUP_CONFIG)
            HookLog.refresh(prefs)
            refreshSwitches(prefs)
            sleepKeepaliveEnabled
        } catch (ignored: Throwable) {
            false
        }
    }

    /**
     * Mobile-data sub-switch of [isSleepKeepaliveEnabled], served from the
     * same [RemotePrefsObserver]-maintained snapshot (fail-closed default off).
     * [refreshSwitches] already folds the WiFi master into the snapshot, so a
     * leftover data key cannot answer true while the master is off.
     */
    private fun isSleepKeepaliveDataEnabled(module: XposedInterface): Boolean {
        if (sleepSwitchesLoaded) {
            return sleepKeepaliveDataEnabled
        }
        return try {
            val prefs = module.getRemotePreferences(Prefs.GROUP_CONFIG)
            HookLog.refresh(prefs)
            refreshSwitches(prefs)
            sleepKeepaliveDataEnabled
        } catch (ignored: Throwable) {
            false
        }
    }

    // P13 (`GlobalFeatureConfigureHelper#getDozeWhiteListApps` → inject GMS) was
    // removed on 2026-10-30: on this device GMS is already in all three doze
    // whitelist sections (user / system / system-excidle), so the injection was
    // a permanent no-op kept alive by a cloud scenario nobody had observed.
}
