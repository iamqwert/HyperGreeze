package io.github.iamqwert.hypergreeze

import android.content.Context
import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Executable
import java.util.concurrent.atomic.AtomicInteger

/**
 * The PowerKeeper process hooks: [hookGmsObserver] + [hookScenarioCompiler]
 * (OS3/OS4 GMS limit controls and scenario compiler), [hookAppStandbyUidState]
 * (GMS allow re-assert), [hookNoRestrictList] (P1: keep GMS in
 * `MILLET_NO_RESTRICT_APP`) and [hookWechatDozeKeepout] (the default-off WeChat
 * doze experiment).
 *
 * `Hooker`'s instance capabilities are injected at the call sites, the same
 * way [GreezeHooks] and [AlarmGate] receive theirs: `module` is the
 * [XposedInterface] the module entry object is (`log` / `deoptimize` /
 * `getRemotePreferences`), `hookE` is `Hooker#hookE` (the counted,
 * `setId`-deduplicated hook builder — its `hooksInstalled` counter feeds the
 * end-of-install summary that stays with `Hooker`), `logSkip` is the
 * absent-target report (the counter stays with `Hooker`), `isGmsUid` is
 * `Hooker`'s shared GMS uid gate (cachedGmsAppId stays with `Hooker`), and
 * `systemContext` is `Hooker#getSystemContext` (the
 * [GmsSupport] userTable writers consult it).
 */
internal object PowerKeeperHooks {

    /** Whitelist writes this process has seen WeChat dropped from (doze-keepout). */
    @Volatile
    private var wechatDozeKeepoutCount = 0L

    /**
     * Keep GMS out of PowerKeeper's per-uid network restriction set.
     *
     * AppStandbyController.setUidState(int uid, boolean allow) is where the
     * per-uid decision is made. The second parameter really is named "allow"
     * — the method prints "setUidState, uid = %d allow = %b" itself. Its body
     * stores the value into mUidState and then drives DeviceIdlePolicyHelper,
     * so this single call is the convergence point for standby restriction.
     * The downstream helper method is obfuscated and its name differs per
     * ROM generation — OS3 calls s:(IZ)V, OS4 calls r:(IZ)V (both classes also
     * carry the other letter with a different signature). It has exactly one
     * call site in either generation, so no second in-process path can
     * restrict GMS behind setUidState's back. Do not hard-code the letter:
     * only setUidState itself is hooked, and its (IZ)V signature is stable.
     *
     * Do not locate it by name: PowerKeeper declares six methods called
     * setUidState, and the (IZ)V signature alone exists in four classes —
     * AppStandbyController, DeviceIdleController, KillProcessController and
     * SensorController. Only AppStandbyController's feeds the standby network
     * state; the other three drive the doze temporary allowlist, process
     * killing and sensor policy, and a fifth same-named method on
     * AppClusterController moves cluster membership. Match on class plus
     * signature, never on the bare name. The standby chain was walked through
     * the whole dex (OS4, miui-services) and is single-call-site at every
     * level: AppStandbyController#setUidState → DeviceIdlePolicyHelper.r →
     * q → IUsageStatsManager.setAppInactive(pkg, !allow, userId).
     *
     * Only the argument is rewritten. Do not pre-seed mUidState to true: when
     * the incoming value equals the cached one the method returns early, so a
     * true cache would suppress the recovery path instead of triggering it.
     * Forcing allow=true lets the method converge: a restriction attempt sees
     * allow(true) differ from the cached false, then writes true and lifts the
     * restriction. If the divergence ever needs fixing, the safe direction is
     * to force the cache to false, never true — false guarantees the branch
     * actually executes.
     *
     * Not a fix by itself: calling setUidState(gmsUid, true) from outside does
     * not bypass the early return — the early return lives inside that same
     * method, and a cache of true makes the call a no-op, which is exactly the
     * divergent case it would be meant to repair. It also cannot converge the
     * cache with reality: mUidState only consults external state on the first
     * seeding (getUidState), afterwards it is write-only. The only working
     * form is the pair — force the cache to false, then invoke setUidState
     * (uid, true) so the body runs end to end. Because that body also fires
     * sendConnectivityActionToApp(uid), doing it on a timer means waking GMS
     * repeatedly; if it is ever added, drive it from events (module load,
     * screen-on, the pre-flight we already run before delivering a broadcast)
     * with a long minimum interval, never from a periodic tick.
     *
     * That divergence stays unimplemented on purpose: every observable signal
     * on the test device says it is not happening (dumpsys netpolicy shows
     * UID 10133 as policy=4 ALLOW_METERED_BACKGROUND with background
     * restriction off, and GMS is present in all three DeviceIdle whitelist
     * sections), so adding reflexive cache writes would be speculative risk.
     * Four root-free checks decide it, and they are the whole evidence base —
     * re-run them before claiming the gap has closed or opened:
     * am get-standby-bucket com.google.android.gms (5 = ACTIVE),
     * dumpsys netpolicy (policy=4 for UID 10133),
     * dumpsys greezer (frozen=0s for uid 10133),
     * dumpsys deviceidle whitelist (GMS in user, system and system-excidle).
     *
     * Known residual gap: if GMS gets restricted out-of-band (never through
     * setUidState) while mUidState still reads true, even an allow=true call
     * short-circuits and nothing lifts the block. P4 recovery does not cover
     * it — it is an outbound "please reconnect" nudge to GMS/GSF, not a lift of
     * a uid restriction, and it only fires on sleep-mode exit or a
     * MILLET_NO_RESTRICT_APP repair, neither of which recurs on its own.
     */
    internal fun hookAppStandbyUidState(env: HookEnv, packageName: String) {
        val module = env.module
        try {
            val appStandbyControllerClass =
                env.classLoader.loadClass("com.miui.powerkeeper.controller.AppStandbyController")
            try {
                val setUidStateMethod = appStandbyControllerClass.getDeclaredMethod(
                    "setUidState",
                    Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType
                )
                env.hookE(setUidStateMethod).intercept { chain: XposedInterface.Chain ->
                    var args: Array<Any?>? = null
                    try {
                        val copy = chain.args.toTypedArray()
                        if (copy.size > 1 && copy[0] is Int) {
                            val uid = copy[0] as Int
                            if (env.isGmsUid(uid) && java.lang.Boolean.TRUE != copy[1]) {
                                copy[1] = true
                                module.logGated(
                                    Log.INFO, HookerSupport.TAG,
                                    "AppStandbyController#setUidState: kept GMS (uid $uid) allowed"
                                )
                            }
                        }
                        args = copy
                    } catch (t: Throwable) {
                        module.logGated(
                            Log.ERROR, HookerSupport.TAG,
                            "Failed to evaluate AppStandbyController#setUidState", t
                        )
                    }
                    if (args != null) chain.proceed(args) else chain.proceed()
                }
                module.deoptimize(setUidStateMethod)
                // Tag the log with pkg/userId: this line repeats once per
                // package-ready pass (every hot reload re-runs it), so a raw
                // count reads like several hooks when setId() has in fact
                // collapsed them into a single live one.
                module.logGated(
                    Log.INFO, HookerSupport.TAG,
                    "AppStandbyController#setUidState hooked for GMS allow re-assert" +
                        " (pkg=$packageName, userId=${android.os.Process.myUid() / 100000})"
                )
            } catch (e: NoSuchMethodException) {
                env.logSkip("AppStandbyController#setUidState absent, skip")
            }
        } catch (e: ClassNotFoundException) {
            env.logSkip("AppStandbyController class absent, skip")
        }
    }

    /**
     * P1: keep GMS in Settings.System.MILLET_NO_RESTRICT_APP.
     *
     * PowerKeeper generates that setting from userTable rows whose literal
     * bgControl equals "noRestrict". GMS is stuck at "miuiAuto" (scenario 0)
     * because the policy UI hides the selector for packages without a launcher
     * icon, so dealNoRestrictApp() never includes it. Greezer's
     * mNoRestrictAppSet is the shared filter for both the Aurogon quick-freeze
     * path and PowerStrategyMode (tobg / from system); without GMS in the set
     * the UID gets frozen even when mGmsLimitEnabled is false.
     *
     * Hooking inside PowerKeeper removes the race that Shizuku watchdogs have:
     * every regeneration of the projection includes GMS at the source.
     */
    // ponytail: GMS is added to the *query result*, never written back to
    //   Settings or to PowerKeeper's own table. The three non-injecting external
    //   projects all write `MILLET_NO_RESTRICT_APP` / `aurogon_enable` instead,
    //   and therefore have to poll forever against PowerKeeper regenerating the
    //   setting; rebuilding the answer at query time is immune to that race by
    //   construction. Cost: no effect outside the code path that asks this
    //   helper. Condition to change: a generation that reads the list without
    //   going through UserConfigureHelper — and even then, another query-time
    //   hook beats a persisted write, which would outlive the module.
    internal fun hookNoRestrictList(env: HookEnv) {
        val module = env.module
        val classLoader = env.classLoader
        // Source-level: ensure getNoRestrictApps() always returns GMS.
        try {
            val userConfigureHelperClass =
                classLoader.loadClass("com.miui.powerkeeper.provider.UserConfigureHelper")
            val getNoRestrictAppsMethod = userConfigureHelperClass.getDeclaredMethod(
                "getNoRestrictApps", Context::class.java
            )
            env.hookE(getNoRestrictAppsMethod).intercept { chain: XposedInterface.Chain ->
                val result = chain.proceed()
                try {
                    if (result is MutableList<*>) {
                        @Suppress("UNCHECKED_CAST")
                        val list = result as MutableList<Any?>
                        val had = list.contains(HookerSupport.GMS_PACKAGE_NAME)
                        HookerSupport.addIfAbsent(list, HookerSupport.GMS_PACKAGE_NAME)
                        noRestrictQueryVerdict(module, had, list.size)
                    } else if (result is List<*>) {
                        val had = result.contains(HookerSupport.GMS_PACKAGE_NAME)
                        val copy = ArrayList<Any?>(result)
                        HookerSupport.addIfAbsent(copy, HookerSupport.GMS_PACKAGE_NAME)
                        noRestrictQueryVerdict(module, had, copy.size)
                        return@intercept copy
                    }
                } catch (t: Throwable) {
                    module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to extend getNoRestrictApps", t)
                }
                // No userTable write from here any more (2026-10-30): this is the
                // query path, and a provider round-trip per call bought nothing
                // once the returned answer is already extended above. The source
                // rows stay aligned through the dealNoRestrictApp repair below
                // (P16), which fires only when the projection is rebuilt.
                result
            }
            module.deoptimize(getNoRestrictAppsMethod)
        } catch (e: NoSuchMethodException) {
            env.logSkip("UserConfigureHelper#getNoRestrictApps absent, skip")
        } catch (e: ClassNotFoundException) {
            env.logSkip("UserConfigureHelper class absent, skip")
        }

        // P15 (the UserConfigureHelper writer heuristic: force setBgControl args
        // and re-assert userTable after every writer call) was removed on
        // 2026-10-30 (second pass). OS4 PowerKeeper 4.2.00: the heuristic matched
        // exactly two methods — setBgControl(String) is an instance setter whose
        // argument is the control value, never the package name, so the arg force
        // could never fire; and updateToTable(Context, ContentValues), whose only
        // caller is PowerSaveConfigureManager.setPowerSaveAppConfigure, so the
        // re-assert paid a provider query on every config write. Both faces are
        // covered by the two hooks that remain: the query-time injection above
        // (P14) and the dealNoRestrictApp repair below (P16), whose
        // ensureGmsInMilletSetting already writes the source row back. On a
        // generation whose UserConfigureHelper exposes a static (pkg, control)
        // setter shape, re-verify before assuming the same conclusion.

        // Belt-and-suspenders: after dealNoRestrictApp() writes the projection,
        // verify GMS is present and repair if a path bypassed getNoRestrictApps.
        try {
            val activeStateControllerClass =
                classLoader.loadClass("com.miui.powerkeeper.controller.ActiveStateController")
            val dealNoRestrictAppMethod = activeStateControllerClass.getDeclaredMethod(
                "dealNoRestrictApp"
            )
            env.hookE(dealNoRestrictAppMethod).intercept { chain: XposedInterface.Chain ->
                chain.proceed()
                GmsSupport.postEnsureGmsInMilletSetting(module, env::systemContext)
            }
            module.deoptimize(dealNoRestrictAppMethod)
        } catch (e: NoSuchMethodException) {
            env.logSkip("ActiveStateController#dealNoRestrictApp absent, skip")
        } catch (e: ClassNotFoundException) {
            env.logSkip("ActiveStateController class absent, skip")
        }
    }

    /**
     * One-shot verdict for the query half of the no-restrict chain: either the
     * ROM's own answer already contains GMS (so the query hook is a spectator)
     * or the module had to add it (so this hook is load-bearing). One line per
     * process, either way — silence is not an option on a chain whose layers
     * all look identical from the outside.
     */
    @Volatile
    private var noRestrictQueryVerdictLogged = false

    private fun noRestrictQueryVerdict(module: XposedInterface, hadGms: Boolean, size: Int) {
        if (noRestrictQueryVerdictLogged) return
        noRestrictQueryVerdictLogged = true
        module.logGated(
            Log.INFO, HookerSupport.TAG,
            if (hadGms) {
                "no-restrict chain: getNoRestrictApps already contains GMS (size $size) — " +
                    "the query hook is a spectator on this build"
            } else {
                "no-restrict chain: getNoRestrictApps lacked GMS and the module injected it " +
                    "(size $size) — the query hook is load-bearing"
            }
        )
    }

    internal fun hookWechatDozeKeepout(env: HookEnv) {
        val module = env.module
        val adapterClass = try {
            env.classLoader.loadClass("com.miui.powerkeeper.utils.CommonAdapter")
        } catch (t: Throwable) {
            env.logSkip("CommonAdapter absent, doze-keepout skip")
            return
        }
        // Found by name and arity rather than by parameter types: the first
        // parameter is the hidden IDeviceIdleController interface, and loading
        // it just to describe the method is an avoidable failure mode.
        val addMethod = adapterClass.declaredMethods.firstOrNull {
            it.name == "addPowerSaveWhitelistApps" && it.parameterTypes.size == 2
        }
        if (addMethod == null) {
            env.logSkip("CommonAdapter#addPowerSaveWhitelistApps absent, doze-keepout skip")
            return
        }
        addMethod.isAccessible = true
        env.hookE(addMethod).intercept { chain: XposedInterface.Chain ->
            var replacement: Array<Any?>? = null
            try {
                @Suppress("UNCHECKED_CAST")
                val pkgs = chain.getArg(1) as? Array<String>
                if (pkgs != null && isWechatDozeKeepoutEnabled(module) &&
                    pkgs.contains(HookerSupport.WECHAT_PACKAGE_NAME)
                ) {
                    val kept = pkgs.filter { it != HookerSupport.WECHAT_PACKAGE_NAME }.toTypedArray()
                    val dropped = ++wechatDozeKeepoutCount
                    if (dropped == 1L || dropped % 10L == 0L) {
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "doze-keepout: dropped WeChat from a battery-optimization " +
                                "whitelist write #$dropped"
                        )
                    }
                    val args = chain.args.toTypedArray()
                    args[1] = kept
                    replacement = args
                }
            } catch (t: Throwable) {
                module.logGated(
                    Log.ERROR, HookerSupport.TAG,
                    "Failed to evaluate CommonAdapter#addPowerSaveWhitelistApps", t
                )
            }
            if (replacement != null) chain.proceed(replacement) else chain.proceed()
        }
        module.deoptimize(addMethod)
        // Sentinel wording, per the misread that cost a night: hooked does not
        // mean active, and active does not mean the stored entry was cleared.
        module.logGated(
            Log.INFO, HookerSupport.TAG,
            "CommonAdapter#addPowerSaveWhitelistApps hooked (doze-keepout, default " +
                "off): idle until the experiment switch is on, then WeChat is left " +
                "out of whitelist writes; entries already on the list are not removed"
        )
    }

    /** Count of suppressed `enablemiuistandby enable` commands (standby firewall chain). */
    private val standbyFirewallSkipCount = AtomicInteger(0)

    /**
     * PowerKeeper's GMS network-control surface, which differs wholesale
     * between ROM generations *under the same version number* (both OS3 and
     * OS4 ship PowerKeeper 4.2.00 here). Filename, versionName and class names
     * are therefore not evidence of which generation is loaded: when in doubt,
     * pull the running APK (`pm path` → `adb pull` → unzip) and md5 its dex
     * against the local samples first.
     *
     * OS3 carries a local state machine plus an iptables chain:
     * `NetdExecutor.initGmsChain` builds `gms_wall` with a REJECT action,
     * `setGmsChainState` toggles it, and `GmsObserver` drives
     * `updateGmsNetWork` / `updateGmsState` / `updateGmsAlarm` / `disableGms*`
     * off a `mGmsControlEnabled` flag derived from Play's bgControl. OS4
     * removed all of that. Its only GMS limit exit is a reflection hop into
     * greeze — `updateFrameworkGmsNetStatus` → `IGreezeManager
     * .updateGmsNetStatus` — gated by `GreezeManagerService.mGmsLimitEnabled`.
     *
     * Every `// OS3-only` target below is kept as defence in depth for OS3. On
     * OS4 those resolutions throw NoSuchMethodException and are reported
     * through [HookEnv.logSkipOtherGeneration] (DEBUG). Ten such lines are the
     * expected, correct output on OS4 — they are not a coverage gap, and must
     * not be "fixed" by deleting the hooks or by inventing OS4 replacements
     * for methods OS4 never had. Conversely, an INFO-level [HookEnv.logSkip]
     * from this file means a target the *current* generation should carry is
     * missing.
     */
    internal fun hookGmsObserver(env: HookEnv) {
        val module = env.module
        val classLoader = env.classLoader
        try {
            val netdExecutorClass = classLoader.loadClass("com.miui.powerkeeper.utils.NetdExecutor")
            // OS3-only (cross-generation): the "gms_wall" REJECT chain this
            // hook neutralises by passing "ACCEPT" does not exist on OS4. The
            // method is absent there, so this reports through
            // logSkipOtherGeneration (DEBUG) and installs nothing — expected,
            // not a gap. See hookGmsObserver's header.
            try {
                val initGmsChainMethod = netdExecutorClass.getDeclaredMethod(
                    "initGmsChain",
                    String::class.java, Int::class.javaPrimitiveType, String::class.java
                )
                env.hookE(initGmsChainMethod).intercept { chain: XposedInterface.Chain ->
                    var args: Array<Any?>? = null
                    try {
                        val copy = chain.args.toTypedArray()
                        copy[2] = "ACCEPT"
                        args = copy
                    } catch (t: Throwable) {
                        module.logGated(
                            Log.ERROR, HookerSupport.TAG,
                            "Failed to evaluate NetdExecutor#initGmsChain", t
                        )
                    }
                    if (args != null) chain.proceed(args) else chain.proceed()
                }
                module.deoptimize(initGmsChainMethod)
            } catch (e: NoSuchMethodException) {
                env.logSkipOtherGeneration("NetdExecutor#initGmsChain")
            }
            // P2 (`NetdExecutor#setGmsDnsBlockerState` → false) is not hooked:
            // a full-dex scan of PowerKeeper finds no caller and no reflective
            // lookup, so it could never execute on OS4. `NetdExecutor#execute`
            // below still covers the DNS half by rewriting `setuiddnsrule` for
            // the GMS uid.
            // OS3-only (cross-generation): the gms_wall chain toggle has no
            // OS4 counterpart, so this reports absent there via
            // logSkipOtherGeneration (DEBUG). See hookGmsObserver's header.
            try {
                val setGmsChainStateMethod = netdExecutorClass.getDeclaredMethod(
                    "setGmsChainState",
                    String::class.java, Boolean::class.javaPrimitiveType
                )
                env.hookE(setGmsChainStateMethod).intercept { chain: XposedInterface.Chain ->
                    var args: Array<Any?>? = null
                    try {
                        val copy = chain.args.toTypedArray()
                        // NetdExecutor.setGmsChainState(chain, enable): enable==true 下发
                        // "set_chain_state <chain> enable"，配合 initGmsChain(gms_wall, uid, "REJECT")
                        // 即 true=开墙阻断 GMS（与 P2 `setGmsDnsBlockerState` 同极性）。
                        if (copy.size > 1) {
                            copy[1] = false
                        }
                        args = copy
                    } catch (t: Throwable) {
                        module.logGated(
                            Log.ERROR, HookerSupport.TAG,
                            "Failed to evaluate NetdExecutor#setGmsChainState", t
                        )
                    }
                    if (args != null) chain.proceed(args) else chain.proceed()
                }
                module.deoptimize(setGmsChainStateMethod)
            } catch (e: NoSuchMethodException) {
                env.logSkipOtherGeneration("NetdExecutor#setGmsChainState")
            }
            try {
                val executeMethod = netdExecutorClass.getDeclaredMethod(
                    "execute",
                    Int::class.javaPrimitiveType, String::class.java, String::class.java,
                    Array<Any>::class.java
                )
                val executeReturn = executeMethod.returnType
                val skipValue = GmsSupport.skipValueFor(executeReturn)
                env.hookE(executeMethod).intercept { chain: XposedInterface.Chain ->
                    var skip = false
                    var result: Any? = null
                    var proceedArgs: Array<Any?>? = null
                    try {
                        val args = chain.args.toTypedArray()
                        if (args.size >= 4 && args[2] is String && args[3] is Array<*>) {
                            val cmd = args[2] as String
                            @Suppress("UNCHECKED_CAST")
                            val cmdArgs = args[3] as Array<Any?>
                            if ("setuiddnsrule" == cmd && cmdArgs.size >= 2) {
                                // Gate by uid, never rewrite blind. On OS4 no
                                // PowerKeeper code sends `setuiddnsrule` at all (the
                                // old GMS-only wrapper `setGmsDnsBlockerState(IZ)`
                                // had no caller and its hook was removed); this
                                // branch is the generation-proof fallback for a ROM
                                // that does send it. Gating keeps a future caller
                                // for other uids passing through untouched instead
                                // of having its rule silently flipped to "allow".
                                // Unparseable uid also passes through — never
                                // rewrite what cannot be proven to be GMS.
                                val uid = cmdArgs[0]?.toString()?.toIntOrNull() ?: -1
                                if (env.isGmsUid(uid)) {
                                    val rewritten = cmdArgs.copyOf()
                                    rewritten[1] = "allow"
                                    args[3] = rewritten
                                    proceedArgs = args
                                }
                            } else if ("enablemiuistandby" == cmd && cmdArgs.isNotEmpty() &&
                                "enable" == cmdArgs[0].toString()
                            ) {
                                val skipped = standbyFirewallSkipCount.incrementAndGet()
                                if (skipped == 1 || skipped % 10 == 0) {
                                    module.logGated(
                                        Log.INFO, HookerSupport.TAG,
                                        "standby-firewall: suppressed 'enablemiuistandby enable' #$skipped"
                                    )
                                }
                                skip = true
                                result = skipValue
                            }
                        }
                    } catch (t: Throwable) {
                        module.logGated(
                            Log.ERROR, HookerSupport.TAG,
                            "Failed to evaluate NetdExecutor#execute", t
                        )
                    }
                    when {
                        skip -> result
                        proceedArgs != null -> chain.proceed(proceedArgs)
                        else -> chain.proceed()
                    }
                }
                module.deoptimize(executeMethod)
                // Folded into the merged `probe:` line. This is the same kind of
                // static signature fact as the other probe findings, and it was
                // the only probe in this process printing on a line of its own.
                val skipText = skipValue?.toString() ?: "null"
                env.recordProbe("NetdExecutor#execute->${executeReturn.name},skip=$skipText")
            } catch (e: NoSuchMethodException) {
                env.logSkip("NetdExecutor#execute not found, skip command-level GMS net hooks")
            }
        } catch (e: ClassNotFoundException) {
            module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to hook NetdExecutor", e)
        }
        try {
            val gmsObserverClass = classLoader.loadClass("com.miui.powerkeeper.utils.GmsObserver")
            // OS3-only (cross-generation): the local state machine
            // (mGmsBlocked / mGmsControlEnabled) that drove these three was
            // removed on OS4, so on the test device all three report absent at
            // DEBUG — the default level of [HookEnv.forceBooleanArg]. See
            // hookGmsObserver's header. Do not delete them on the strength of
            // that DEBUG line.
            for (legacyName in arrayOf(
                "updateGmsAlarm", "updateGmsNetWork", "updateGoogleReletivesWakelock"
            )) {
                env.forceBooleanArg(gmsObserverClass, legacyName, false, "GmsObserver", Log.DEBUG)
            }
            // OS3-only (cross-generation): the hard "disable GMS" entry.
            // Absent on OS4, which has no local state machine to gate it.
            // `disableGmsApps` was dropped on 2026-10-30 after the OS3 dump:
            // the method exists on neither supported generation (the OS3 dex
            // and the OS4 dex both lack it), so its hook could never have
            // installed anywhere.
            for (alwaysSkip in arrayOf("disableGms")) {
                try {
                    val disableMethod = gmsObserverClass.getDeclaredMethod(alwaysSkip)
                    env.hookE(disableMethod).intercept { _: XposedInterface.Chain -> null }
                    module.deoptimize(disableMethod)
                } catch (e: NoSuchMethodException) {
                    env.logSkipOtherGeneration("GmsObserver#$alwaysSkip")
                }
            }
            // OS3-only (cross-generation): the three flag setters of the local
            // state machine. Absent on OS4 for the same reason as above.
            for (limitFlag in arrayOf("updateGmsEnabled", "updateGmsState", "updateGmsInstalled")) {
                env.forceBooleanArg(gmsObserverClass, limitFlag, false, "GmsObserver", Log.DEBUG)
            }
            // OS4's limit path (`updateFrameworkGmsNetStatus` → greeze
            // `updateGmsNetStatus`) is deliberately NOT hooked here any more
            // (2026-10-30). The same call is pinned to false on the system_server
            // side by S5 (`GreezeManagerService#updateGmsNetStatus`), which is the
            // end every caller funnels through — PowerKeeper's reflection hop, the
            // handler route, all of them. Hooking both ends bought nothing but a
            // second layer for one effect. If S5 ever reports absent on a
            // generation that still limits GMS, the install summary says so
            // (INFO) — that is the signal to bring this hook back.
            //
            // P9 stays on both generations: the reachability callback is pinned to
            // "reachable". On OS4 that is idempotent with S5 (its only outward
            // effect is the updateGmsNetStatus argument S5 pins), but on OS3 the
            // limit path is the local state machine (P5/P6/P7) and this callback is
            // the only thing keeping GMS's reachability true. Deleting it on
            // OS4-only evidence would be wrong: OS3 shares this exact target.
            //
            // P10/P11 remain removed: `c`'s only call edge is this callback, and
            // googleNetworkDisconnect's callback ends in the same place, so P9
            // covers both.
            env.forceBooleanArg(
                gmsObserverClass, "onGoogleReachabilityChanged", true, "GmsObserver", Log.INFO
            )
        } catch (e: ClassNotFoundException) {
            module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to hook GmsObserver", e)
        }
    }

    /**
     * P3: force GMS's compiled scenario to 8 (noRestrict) instead of 0.
     *
     * fillScenarioContent() special-cases GmsCoreUtils.isGmsCoreApp: a
     * miuiAuto row becomes scenario 0 for GMS but scenario 2 for normal apps.
     * Scenario 0 makes isNoRestrict() return true (so older code thinks GMS is
     * unrestricted) yet dealNoRestrictApp() only queries the literal
     * bgControl="noRestrict" rows — so GMS never enters MILLET_NO_RESTRICT_APP.
     *
     * Rewriting scenario 0 → 8 for GMS makes the compiled profile match the
     * "noRestrict" scenario that a normal app gets when the user selects
     * "Unrestricted", aligning UI / AOSP DeviceIdle / private policy state.
     *
     * **This one is a consistency fix, nothing more, and that is settled.**
     * There is no user-visible symptom it repairs and no measurable gain to
     * report, so it must not be counted as a deliverable improvement, offered as
     * evidence that GMS is unrestricted, or re-opened for "does it actually do
     * anything" — the answer is "it makes three states agree", and that is the
     * whole scope.
     *
     * Field layout (verified from OS3/OS4 PowerKeeper DEX):
     *   PowerKeeperAppConfigure.pkg : String
     *   PowerKeeperAppConfigure.scenario : int
     *
     * OS3 fillScenarioContent(Context,int,PowerKeeperAppConfigure,
     *   UserConfigureHelper,String,List,List)V
     * OS4 adds a trailing Map parameter.
     */
    @Volatile
    private var sScenarioAlignedLogged = false

    internal fun hookScenarioCompiler(env: HookEnv) {
        val module = env.module
        val configureClass = try {
            env.classLoader.loadClass("com.miui.powerkeeper.provider.PowerKeeperAppConfigure")
        } catch (e: ClassNotFoundException) {
            env.logSkip("PowerKeeperAppConfigure absent, skip scenario compiler hook")
            return
        }
        val pkgField = try {
            configureClass.getDeclaredField("pkg").also { it.isAccessible = true }
        } catch (e: NoSuchFieldException) {
            env.logSkip("PowerKeeperAppConfigure#pkg absent, skip scenario compiler hook")
            return
        }
        val scenarioField = try {
            configureClass.getDeclaredField("scenario").also { it.isAccessible = true }
        } catch (e: NoSuchFieldException) {
            env.logSkip("PowerKeeperAppConfigure#scenario absent, skip scenario compiler hook")
            return
        }

        // OS3: 7 params; OS4: 8 params (extra Map). PowerKeeperAppConfigure is arg 2.
        // A missing form is the other generation's shape, so it reports through
        // logSkipOtherGeneration (DEBUG) instead of passing silently — same
        // two-level absence contract as every other hook in this module.
        for (paramCount in intArrayOf(7, 8)) {
            val method = configureClass.declaredMethods.firstOrNull { m ->
                m.name == "fillScenarioContent" && m.parameterCount == paramCount
            }
            if (method == null) {
                env.logSkipOtherGeneration("PowerKeeperAppConfigure#fillScenarioContent($paramCount args)")
                continue
            }

            env.hookE(method).intercept { chain: XposedInterface.Chain ->
                chain.proceed()
                try {
                    val cfg = chain.getArg(2) ?: return@intercept null
                    val pkg = pkgField.get(cfg) as? String ?: return@intercept null
                    if (HookerSupport.GMS_PACKAGE_NAME != pkg) return@intercept null
                    val scenario = scenarioField.getInt(cfg)
                    if (scenario == HookerSupport.SCENARIO_MUI_AUTO_GMS) {
                        scenarioField.setInt(cfg, HookerSupport.SCENARIO_NO_RESTRICT)
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "P3: rewrote GMS scenario ${HookerSupport.SCENARIO_MUI_AUTO_GMS} → ${HookerSupport.SCENARIO_NO_RESTRICT}"
                        )
                    } else if (scenario == HookerSupport.SCENARIO_NO_RESTRICT && !sScenarioAlignedLogged) {
                        sScenarioAlignedLogged = true
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "P3: GMS scenario already ${HookerSupport.SCENARIO_NO_RESTRICT} " +
                                "(the compiler reaches this hook; no rewrite needed)"
                        )
                    }
                    GmsSupport.postEnsureGmsUserTableBgControl(module, env::systemContext)
                } catch (t: Throwable) {
                    module.logGated(Log.ERROR, HookerSupport.TAG, "P3: failed to rewrite GMS scenario", t)
                }
                null
            }
            module.deoptimize(method)
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "PowerKeeperAppConfigure#fillScenarioContent($paramCount args) hooked for P3"
            )
        }
    }

    @Volatile
    private var wechatDozeKeepoutLoaded = false

    @Volatile
    private var wechatDozeKeepoutEnabled = false

    internal fun refreshSwitches(prefs: android.content.SharedPreferences) {
        wechatDozeKeepoutEnabled = prefs.getBoolean(Prefs.KEY_WECHAT_DOZE_KEEPOUT, false)
        wechatDozeKeepoutLoaded = true
    }

    /**
     * Served from the in-memory snapshot maintained by [RemotePrefsObserver]
     * (fail-closed default off). Falls back to a one-shot lazy read only if
     * the observer has not attached yet.
     */
    private fun isWechatDozeKeepoutEnabled(module: XposedInterface): Boolean {
        if (wechatDozeKeepoutLoaded) {
            return wechatDozeKeepoutEnabled
        }
        return try {
            val prefs = module.getRemotePreferences(Prefs.GROUP_CONFIG)
            HookLog.refresh(prefs)
            refreshSwitches(prefs)
            wechatDozeKeepoutEnabled
        } catch (ignored: Throwable) {
            // Fail closed: an unreadable switch must not start deciding
            // where the system puts an app.
            false
        }
    }
}
