package io.github.iamqwert.hypergreeze

import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.SystemClock
import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Executable
import java.lang.reflect.Field
import java.lang.reflect.Method

/** Freeze / broadcast-policy subsystem (greeze, DomesticPolicy, UDP restrict, ListApps, broadcast queue). */
internal object GreezeHooks {

    /** One-shot: first c2dm allow decided by the isRestrictReceiver gate. */
    @Volatile
    private var broadcastGateAllowedLogged = false

    /** One-shot: first allow answered by the checkApplicationAutoStart hook itself. */
    @Volatile
    private var broadcastGateAutostartAllowedLogged = false

    /** One-shot: first c2dm deliberately left to the ROM policy (P0 behaviour). */
    @Volatile
    private var broadcastGateSkippedLogged = false

    /** One-shot: confirms P0 #1 actually suppressed a network restriction for GMS. */
    @Volatile
    private var gmsRestrictNetLogged = false

    /** One-shot: confirms 3.6 actually kept the UDP packet filter off GMS. */
    @Volatile
    private var gmsUdpFilterLogged = false

    /** One-shot: confirms the ListAppsManager use-data whitelist add actually ran. */
    @Volatile
    private var listAppsUseDataAddLogged = false

    @Volatile
    private var noNetworkBlacklistMismatchLogged = false

    /** One-shot: the frozen-process wake-lock gate answered "allowed" for GMS. */
    @Volatile
    private var gmsWakeUpListAllowedLogged = false

    /** One-shot: confirms triggerGMSLimitAction was suppressed before pruning GMS allowlist. */
    @Volatile
    private var gmsLimitActionSuppressedLogged = false

    /** One-shot: confirms post-c2dm tryDelayFreeze extended the anti-refreeze grace window. */
    @Volatile
    private var c2dmFreezeDelayLogged = false

    /** One-shot: confirms isJobRestrict allowed a post-c2dm job within the 10s wake window. */
    @Volatile
    private var c2dmJobAllowedLogged = false

    /**
     * Per-uid deadline (`SystemClock.uptimeMillis()`) for the short post-c2dm
     * wake window during which `GreezeManagerService#isJobRestrict(uid)` is
     * relaxed for allowlisted FCM apps (aligned with [HookerSupport.C2DM_FREEZE_DELAY_MS]).
     */
    private val c2dmWakeDeadlines = HashMap<Int, Long>()

    private fun recordC2dmWakeWindow(uid: Int) {
        val now = SystemClock.uptimeMillis()
        val deadline = now + HookerSupport.C2DM_FREEZE_DELAY_MS
        synchronized(c2dmWakeDeadlines) {
            if (c2dmWakeDeadlines.size >= 64) {
                val it = c2dmWakeDeadlines.entries.iterator()
                while (it.hasNext()) {
                    if (it.next().value <= now) {
                        it.remove()
                    }
                }
                if (c2dmWakeDeadlines.size >= 64) {
                    c2dmWakeDeadlines.clear()
                }
            }
            val existing = c2dmWakeDeadlines[uid]
            if (existing == null || deadline > existing) {
                c2dmWakeDeadlines[uid] = deadline
            }
        }
    }

    private fun isInC2dmWakeWindow(uid: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        synchronized(c2dmWakeDeadlines) {
            val deadline = c2dmWakeDeadlines[uid] ?: return false
            if (now < deadline) {
                return true
            }
            c2dmWakeDeadlines.remove(uid)
            return false
        }
    }

    /**
     * greeze engine (`GreezeManagerService`). On OS4/V816 GMS never enters the
     * freeze path (`dumpsys greezer`: GMS absent from `mBroadcastTargetWhiteList`),
     * so the gates below are dormant peers of the chain; the real restrict-net
     * answer is the first gate in [hookDomesticRestrictNet].
     */
    internal fun hookGreezeManagerService(env: HookEnv) {
        val module = env.module
        val GreezeManagerServiceClass =
            env.classLoader.loadClass("com.miui.server.greeze.GreezeManagerService")
        try {
            val isAllowBroadcastMethod = env.findMethod(
                GreezeManagerServiceClass,
                "isAllowBroadcast",
                Int::class.javaPrimitiveType, String::class.java,
                Int::class.javaPrimitiveType, String::class.java, String::class.java
            )
            val getPackageNameFromUidMethod = env.findMethod(
                GreezeManagerServiceClass,
                "getPackageNameFromUid",
                Int::class.javaPrimitiveType
            )
            getPackageNameFromUidMethod?.isAccessible = true
            if (getPackageNameFromUidMethod == null) {
                module.logGated(
                    Log.INFO, HookerSupport.TAG,
                    "GreezeManagerService#getPackageNameFromUid absent;" +
                        " isAllowBroadcast falls back to the raw callee argument"
                )
            }
            if (isAllowBroadcastMethod == null) {
                module.logGated(Log.ERROR, HookerSupport.TAG, "GreezeManagerService#isAllowBroadcast absent, skip")
            } else {
                val uidLookupInvoker =
                    getPackageNameFromUidMethod?.let { module.getInvoker(it) }
                env.hookE(isAllowBroadcastMethod).intercept { chain: XposedInterface.Chain ->
                    try {
                        // Arg order from the caller's disassembly: callerUid, callerPkg,
                        // calleeUid, calleePkg, action. true ⇒ thaw and deliver, false ⇒ defer.
                        var calleePkgName: String? = chain.getArg(3) as? String
                        if (uidLookupInvoker != null) {
                            try {
                                val calleeUid = chain.getArg(2)
                                if (calleeUid is Int) {
                                    val calleePackageName =
                                        uidLookupInvoker.invoke(chain.thisObject, calleeUid)
                                    if (calleePackageName is String) {
                                        calleePkgName = calleePackageName
                                    }
                                }
                            } catch (t: Throwable) {
                                module.logErrorThrottled("Failed to get callee package name", t)
                            }
                        }
                        val action = chain.getArg(4)
                        if (action is String) {
                            val callerUid = chain.getArg(0)
                            val callerPkg = chain.getArg(1) as? String
                            val callerPkgIsGms = HookerSupport.GMS_PACKAGE_NAME == callerPkg
                            // callerPkgName can be empty; callerUid is the sturdier key.
                            val callerUidIsGms = callerUid is Int && env.isGmsUid(callerUid)
                            val calleeIsGms = HookerSupport.GMS_PACKAGE_NAME == calleePkgName ||
                                HookerSupport.GMS_PERSISTENT_PROCESS_NAME == calleePkgName
                            // The c2dm allow lives in isRestrictReceiver, which installs on
                            // both supported dexes; if it ever fails the ROM policy takes over.
                            if (calleeIsGms && HookerSupport.CN_DEFER_BROADCAST.contains(action)) {
                                io.github.iamqwert.hypergreeze.records.GuardStats.recordBroadcastGuard()
                                return@intercept true
                            }
                            if (HookerSupport.ACTION_REMOTE_INTENT == action &&
                                (callerPkgIsGms || callerUidIsGms)
                            ) {
                                // Unselected callee: treated as if the module were absent.
                                if (!broadcastGateSkippedLogged) {
                                    broadcastGateSkippedLogged = true
                                    module.logGated(
                                        Log.INFO, HookerSupport.TAG,
                                        "isAllowBroadcast: c2dm not intercepted for " +
                                            "callee=$calleePkgName (not on the allowlist); " +
                                            "left to the ROM policy"
                                    )
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        module.logErrorThrottled(
                            "Failed to evaluate GreezeManagerService#isAllowBroadcast", t
                        )
                    }
                    chain.proceed()
                }
                module.deoptimize(isAllowBroadcastMethod)
                module.logGated(
                    Log.INFO, HookerSupport.TAG,
                    "P1: isAllowBroadcast hooked for GMS-internal reconnect actions only; " +
                        "the c2dm allow lives in isRestrictReceiver (S10)"
                )
            }
        } catch (e: Exception) {
            module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to hook GreezeManagerService#isAllowBroadcast", e)
        }
        // S4 (triggerGMSLimitAction): without suppressing it, GMS gets removed from the
        // Aurogon allowlist and quick-frozen when mGmsLimitEnabled and the screen is off.
        try {
            val triggerGmsLimitMethod =
                GreezeManagerServiceClass.getDeclaredMethod("triggerGMSLimitAction")
            triggerGmsLimitMethod.isAccessible = true
            env.hookE(triggerGmsLimitMethod).intercept { _: XposedInterface.Chain ->
                if (!gmsLimitActionSuppressedLogged) {
                    gmsLimitActionSuppressedLogged = true
                    module.logGated(
                        Log.INFO, HookerSupport.TAG,
                        "GreezeManagerService#triggerGMSLimitAction: suppressed GMS limit action"
                    )
                }
                null
            }
            module.deoptimize(triggerGmsLimitMethod)
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "GreezeManagerService#triggerGMSLimitAction hooked"
            )
        } catch (e: NoSuchMethodException) {
            env.logSkip("GreezeManagerService#triggerGMSLimitAction absent, skip")
        }

        // S5 target is OS4-only; a miss on OS3 is a cross-generation fact (DEBUG).
        env.forceBooleanArg(
            GreezeManagerServiceClass,
            "updateGmsNetStatus",
            false,
            "GreezeManagerService",
            Log.DEBUG
        )

        // Post-c2dm job window: relax isJobRestrict only for allowlisted uids within 10s.
        try {
            val isJobRestrictMethod = GreezeManagerServiceClass.getDeclaredMethod(
                "isJobRestrict",
                Int::class.javaPrimitiveType
            )
            isJobRestrictMethod.isAccessible = true
            env.hookE(isJobRestrictMethod).intercept { chain: XposedInterface.Chain ->
                val result = chain.proceed()
                try {
                    if (java.lang.Boolean.TRUE == result) {
                        val uid = chain.getArg(0)
                        if (uid is Int && isInC2dmWakeWindow(uid)) {
                            if (!c2dmJobAllowedLogged) {
                                c2dmJobAllowedLogged = true
                                module.logGated(
                                    Log.INFO, HookerSupport.TAG,
                                    "GreezeManagerService#isJobRestrict: allowed post-c2dm job " +
                                        "for uid=$uid (within ${HookerSupport.C2DM_FREEZE_DELAY_MS}ms window)"
                                )
                            }
                            io.github.iamqwert.hypergreeze.records.GuardStats.recordBroadcastGuard()
                            return@intercept false
                        }
                    }
                } catch (t: Throwable) {
                    module.logGated(
                        Log.ERROR, HookerSupport.TAG,
                        "GreezeManagerService#isJobRestrict hook failed", t
                    )
                }
                result
            }
            module.deoptimize(isJobRestrictMethod)
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "GreezeManagerService#isJobRestrict hooked (post-c2dm 10s window only)"
            )
        } catch (e: NoSuchMethodException) {
            env.logSkip("GreezeManagerService#isJobRestrict absent, skip")
        }
    }

    internal fun hookDomesticPolicyManager(env: HookEnv) {
        val DomesticPolicyManagerClass =
            env.classLoader.loadClass("com.miui.server.greeze.DomesticPolicyManager")
        // S6 (deferBroadcast counter) removed: already visible as "not allowed upstream".

        hookDomesticRestrictNet(env, DomesticPolicyManagerClass)
    }

    /**
     * `DomesticPolicyManager#isRestrictNet(uid)` → false for GMS. `mMessageApp`
     * is the exempt list (GMS absent), and `isRestrictNet == !isNeedRestrictNetworkPolicy`,
     * so true means "restrict this uid's network" (sockets torn on freeze).
     */
    private fun hookDomesticRestrictNet(
        env: HookEnv,
        domesticPolicyManagerClass: Class<*>
    ) {
        val module = env.module
        try {
            val isRestrictNetMethod = domesticPolicyManagerClass.getDeclaredMethod(
                "isRestrictNet", Int::class.javaPrimitiveType
            )
            env.hookE(isRestrictNetMethod).intercept { chain: XposedInterface.Chain ->
                try {
                    val uid = chain.getArg(0)
                    if (uid is Int && env.isGmsUid(uid)) {
                        // Dedicated one-shot: this fires once per boot, and it is the
                        // only evidence that the Domestic restrict-net branch is real.
                        if (!gmsRestrictNetLogged) {
                            gmsRestrictNetLogged = true
                            module.logGated(
                                Log.INFO, HookerSupport.TAG,
                                "DomesticPolicyManager#isRestrictNet: kept GMS (uid $uid) unrestricted"
                            )
                        }
                        io.github.iamqwert.hypergreeze.records.GuardStats.recordFreezeExempt()
                        return@intercept false
                    }
                } catch (t: Throwable) {
                    module.logErrorThrottled(
                        "Failed to evaluate DomesticPolicyManager#isRestrictNet", t
                    )
                }
                chain.proceed()
            }
            module.deoptimize(isRestrictNetMethod)
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "DomesticPolicyManager#isRestrictNet hooked for GMS"
            )
        } catch (e: NoSuchMethodException) {
            env.logSkip("DomesticPolicyManager#isRestrictNet absent, skip")
        }
    }

    /**
     * Skip `updateAurogonUidRule(uid, true)` for GMS so the UDP packet filter
     * stays off. Only the allow=true direction is skipped; allow=false must run
     * or an installed filter would be stranded.
     */
    internal fun hookUdpPackageRestrict(env: HookEnv) {
        val module = env.module
        try {
            val greezeManagerServiceClass =
                env.classLoader.loadClass("com.miui.server.greeze.GreezeManagerService")
            val udpPackageRestrictMethod = greezeManagerServiceClass.getDeclaredMethod(
                "udpPackageRestrict",
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType
            )
            udpPackageRestrictMethod.isAccessible = true
            env.hookE(udpPackageRestrictMethod).intercept { chain: XposedInterface.Chain ->
                try {
                    val uid = chain.getArg(0)
                    val allow = chain.getArg(1) == true
                    if (uid is Int && allow && env.isGmsUid(uid)) {
                        if (!gmsUdpFilterLogged) {
                            gmsUdpFilterLogged = true
                            module.logGated(
                                Log.INFO, HookerSupport.TAG,
                                "udpPackageRestrict: skipped UDP filter for GMS (uid $uid)"
                            )
                        }
                        return@intercept null
                    }
                } catch (t: Throwable) {
                    module.logErrorThrottled(
                        "Failed to evaluate GreezeManagerService#udpPackageRestrict", t
                    )
                }
                chain.proceed()
            }
            module.deoptimize(udpPackageRestrictMethod)
            module.logGated(Log.INFO, HookerSupport.TAG, "GreezeManagerService#udpPackageRestrict hooked for GMS")
        } catch (e: ClassNotFoundException) {
            env.logSkip("GreezeManagerService absent, udpPackageRestrict skip")
        } catch (e: NoSuchMethodException) {
            env.logSkipOtherGeneration("GreezeManagerService#udpPackageRestrict")
        }
    }

    internal fun hookListAppsManager(env: HookEnv) {
        val module = env.module
        val ListAppsManagerClass =
            env.classLoader.loadClass("com.miui.server.greeze.power.ListAppsManager")
        // SYSTEM_BLACK_LIST is an exemption list: on CN builds GMS is in it on
        // purpose (charging-time freeze exemption) — do not prune it.
        val useDataField = findFirstField(
            ListAppsManagerClass, "mUseDataWhiteList", "USE_DATA_WHITE_LIST"
        )
        if (useDataField == null) {
            module.logGated(
                Log.ERROR, HookerSupport.TAG,
                "Failed to find ListAppsManager.mUseDataWhiteList or ListAppsManager.USE_DATA_WHITE_LIST"
            )
        }
        // Add GMS to the use-data set once after construction (the ROM does not on CN).
        if (useDataField != null) {
            for (constructor in ListAppsManagerClass.declaredConstructors) {
                env.hookE(constructor).intercept { chain: XposedInterface.Chain ->
                    try {
                        chain.proceed()
                    } finally {
                        try {
                            addGmsToUseDataWhiteList(module, useDataField, chain.thisObject)
                        } catch (t: Throwable) {
                            module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to modify use data whitelist", t)
                        }
                    }
                }
                module.deoptimize(constructor)
            }
        }
    }

    /** First declared field that exists, made accessible. Both ROM spellings are tried. */
    private fun findFirstField(owner: Class<*>, vararg names: String): Field? {
        for (name in names) {
            try {
                return owner.getDeclaredField(name).also { it.isAccessible = true }
            } catch (ignored: NoSuchFieldException) {
            }
        }
        return null
    }

    private fun addGmsToUseDataWhiteList(module: XposedInterface, field: Field, owner: Any) {
        val set = useDataWhiteListOf(field, owner) ?: return
        val added = set.add(HookerSupport.GMS_PACKAGE_NAME)
        if (!listAppsUseDataAddLogged) {
            listAppsUseDataAddLogged = true
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "ListAppsManager: added GMS to use-data whitelist (was absent=$added)"
            )
        }
    }

    /** The use-data set, cached so hot queries avoid a reflective field read. */
    @Volatile
    private var useDataWhiteListCache: MutableSet<String>? = null

    @Suppress("UNCHECKED_CAST")
    private fun useDataWhiteListOf(field: Field, owner: Any?): MutableSet<String>? {
        if (java.lang.reflect.Modifier.isStatic(field.modifiers)) {
            useDataWhiteListCache?.let { return it }
            val resolved = try {
                field.get(null) as? MutableSet<String>
            } catch (t: Throwable) {
                null
            }
            if (resolved != null) {
                useDataWhiteListCache = resolved
            }
            return resolved
        }
        return try {
            field.get(owner) as? MutableSet<String>
        } catch (t: Throwable) {
            null
        }
    }

    /** S9: allow GMS→c2dm past the autostart gate, before MIUIOP 10008 is read. */
    internal fun hookBroadcastQueueModernStubImpl(env: HookEnv) {
        val module = env.module
        val classLoader = env.classLoader
        try {
            val stubClass =
                classLoader.loadClass("com.android.server.am.BroadcastQueueModernStubImpl")
            val queueClass = classLoader.loadClass("com.android.server.am.BroadcastQueue")
            val recordClass = classLoader.loadClass("com.android.server.am.BroadcastRecord")
            val callerPackageField = try {
                recordClass.getDeclaredField("callerPackage").also { it.isAccessible = true }
            } catch (ignored: NoSuchFieldException) {
                null
            }
            val callingUidField = try {
                recordClass.getDeclaredField("callingUid").also { it.isAccessible = true }
            } catch (ignored: NoSuchFieldException) {
                null
            }
            val intentField = try {
                recordClass.getDeclaredField("intent").also { it.isAccessible = true }
            } catch (ignored: NoSuchFieldException) {
                null
            }
            if (intentField == null) {
                env.logSkip("BroadcastRecord#intent absent, checkApplicationAutoStart skip")
                return
            }
            if (callerPackageField == null && callingUidField == null) {
                env.logSkip(
                    "BroadcastRecord caller identity fields absent, checkApplicationAutoStart skip"
                )
                return
            }
            val checkApplicationAutoStartMethod = try {
                stubClass.getDeclaredMethod(
                    "checkApplicationAutoStart",
                    queueClass,
                    recordClass,
                    ResolveInfo::class.java
                )
            } catch (e: NoSuchMethodException) {
                env.logSkip("BroadcastQueueModernStubImpl#checkApplicationAutoStart absent, skip")
                return
            }
            env.hookE(checkApplicationAutoStartMethod).intercept { chain: XposedInterface.Chain ->
                try {
                    val broadcastRecord = chain.getArg(1)
                    val callerPackage = callerPackageField?.get(broadcastRecord) as? String
                    val callerPkgIsGms = HookerSupport.GMS_PACKAGE_NAME == callerPackage
                    val callerUidIsGms = !callerPkgIsGms && callingUidField != null &&
                        env.isGmsUid(callingUidField.getInt(broadcastRecord))
                    val intent = intentField.get(broadcastRecord) as? Intent
                    val resolveInfo = chain.getArg(2) as? ResolveInfo
                    val targetPackage = intent?.let { HookerSupport.targetPackageOf(it) }
                        ?: resolveInfo?.activityInfo?.applicationInfo?.packageName
                        ?: resolveInfo?.activityInfo?.packageName
                    if ((callerPkgIsGms || callerUidIsGms) &&
                        intent != null &&
                        HookerSupport.ACTION_REMOTE_INTENT == intent.action &&
                        targetPackage != null &&
                        AllowlistGate.moduleAppliesTo(module, env::systemContext, targetPackage)
                    ) {
                        val calleeUid = resolveInfo?.activityInfo?.applicationInfo?.uid
                        if (calleeUid != null) {
                            recordC2dmWakeWindow(calleeUid)
                        }
                        if (!broadcastGateAutostartAllowedLogged) {
                            broadcastGateAutostartAllowedLogged = true
                            module.logGated(
                                Log.INFO, HookerSupport.TAG,
                                "checkApplicationAutoStart: c2dm allowed for callee=$targetPackage " +
                                    "(matchedBy=${if (callerPkgIsGms) "callerPkg" else "callerUid"}, " +
                                    "answered at method entry, before MIUIOP 10008 is read)"
                            )
                        }
                        return@intercept true
                    }
                    // The only autostart gate this module answers is the branch
                    // above. A broader second branch was removed: real FCM pushes
                    // always come from GMS, so it never ran on shipped devices.
                } catch (t: Throwable) {
                    module.logErrorThrottled(
                        "Failed to evaluate BroadcastQueueModernStubImpl#checkApplicationAutoStart", t
                    )
                }
                chain.proceed()
            }
            module.deoptimize(checkApplicationAutoStartMethod)
        } catch (e: ClassNotFoundException) {
            env.logSkip("BroadcastQueueModernStubImpl class absent, checkApplicationAutoStart skip")
        }
    }

    /**
     * S10 warm-receiver gate: isRestrictReceiver. Short-circuiting its caller instead
     * would skip the native thawUidAsync("bc_action") and leave GMS retrying forever.
     */
    internal fun hookIsRestrictReceiver(env: HookEnv) {
        val module = env.module
        val classLoader = env.classLoader
        val greezeClass = try {
            classLoader.loadClass("com.miui.server.greeze.GreezeManagerService")
        } catch (e: ClassNotFoundException) {
            env.logSkip("GreezeManagerService absent, isRestrictReceiver not hooked")
            return
        }
        val isRestrictReceiverMethod = try {
            greezeClass.getDeclaredMethod(
                "isRestrictReceiver",
                Intent::class.java,
                Int::class.javaPrimitiveType,
                String::class.java,
                Int::class.javaPrimitiveType,
                String::class.java
            )
        } catch (e: NoSuchMethodException) {
            env.logSkip("GreezeManagerService#isRestrictReceiver absent, skip")
            return
        }
        val thawUidAsyncMethod = try {
            greezeClass.getDeclaredMethod(
                "thawUidAsync",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
        } catch (e: NoSuchMethodException) {
            env.logSkip("GreezeManagerService#thawUidAsync absent, isRestrictReceiver skip")
            return
        }
        // OS3/OS4 both declare isUidFrozen(int)Z; checking it avoids posting
        // redundant thawUidAsync runnables for already-unfrozen receivers.
        val isUidFrozenMethod = env.findMethod(
            greezeClass,
            "isUidFrozen",
            Int::class.javaPrimitiveType
        )?.also { it.isAccessible = true }
        val isUidFrozenInvoker = isUidFrozenMethod?.let { module.getInvoker(it) }
        // Extend the 2s anti-refreeze grace to 10s (aligned with GMS temp_allowlist).
        val powerStrategyModeField = try {
            greezeClass.getDeclaredField("mPowerStrategyMode")
                .also { it.isAccessible = true }
        } catch (ignored: NoSuchFieldException) {
            null
        }
        val getActionExecuteInvoker = try {
            val method = classLoader.loadClass("com.miui.server.greeze.power.PowerStrategyMode")
                .getDeclaredMethod("getActionExecute")
                .also { it.isAccessible = true }
            module.getInvoker(method)
        } catch (ignored: Throwable) {
            null
        }
        val tryDelayFreezeInvoker = try {
            val method = classLoader.loadClass("com.miui.server.greeze.power.ActionExecute")
                .getDeclaredMethod(
                    "tryDelayFreeze",
                    Int::class.javaPrimitiveType,
                    Long::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType
                ).also { it.isAccessible = true }
            module.getInvoker(method)
        } catch (ignored: Throwable) {
            null
        }
        val thawUidAsyncInvoker = module.getInvoker(thawUidAsyncMethod)
        env.hookE(isRestrictReceiverMethod).intercept { chain: XposedInterface.Chain ->
            try {
                val intent = chain.getArg(0) as? Intent
                val callerUid = chain.getArg(1)
                val callerPackage = chain.getArg(2) as? String
                val calleeUid = chain.getArg(3) as Int
                val calleePackage = chain.getArg(4) as? String
                // Two caller keys on purpose: callerPkgName is not always
                // populated on this hop, callerUid always is. This branch is
                // now the module's only c2dm allow (the isAllowBroadcast
                // duplicate was removed), so the uid fallback lives here —
                // without it a c2dm whose caller package string came through
                // empty would fall through to the ROM's freeze policy.
                val callerPkgIsGms = HookerSupport.GMS_PACKAGE_NAME == callerPackage
                val callerUidIsGms = callerUid is Int && env.isGmsUid(callerUid)
                if ((callerPkgIsGms || callerUidIsGms) &&
                    intent != null &&
                    HookerSupport.ACTION_REMOTE_INTENT == intent.action &&
                    AllowlistGate.moduleAppliesTo(module, env::systemContext, calleePackage)
                ) {
                    recordC2dmWakeWindow(calleeUid)
                    if (!broadcastGateAllowedLogged) {
                        broadcastGateAllowedLogged = true
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "isRestrictReceiver: c2dm allowed for callee=$calleePackage " +
                                "(callerUid=$callerUid, callerPkg=$callerPackage, " +
                                "matchedBy=${if (callerPkgIsGms) "callerPkg" else "callerUid"}, " +
                                "s17Flag=${(intent.flags and Intent.FLAG_INCLUDE_STOPPED_PACKAGES) != 0})"
                        )
                    }
                    if (powerStrategyModeField != null &&
                        getActionExecuteInvoker != null &&
                        tryDelayFreezeInvoker != null
                    ) {
                        try {
                            val mode = powerStrategyModeField.get(chain.thisObject)
                            val actionExecute =
                                if (mode != null) getActionExecuteInvoker.invoke(mode) else null
                            if (actionExecute != null) {
                                tryDelayFreezeInvoker.invoke(
                                    actionExecute,
                                    calleeUid,
                                    HookerSupport.C2DM_FREEZE_DELAY_MS,
                                    true
                                )
                                if (!c2dmFreezeDelayLogged) {
                                    c2dmFreezeDelayLogged = true
                                    module.logGated(
                                        Log.INFO, HookerSupport.TAG,
                                        "isRestrictReceiver: extended anti-refreeze grace to " +
                                            "${HookerSupport.C2DM_FREEZE_DELAY_MS}ms for " +
                                            "callee=$calleePackage (uid=$calleeUid)"
                                    )
                                }
                            }
                        } catch (t: Throwable) {
                            module.logErrorThrottled(
                                "isRestrictReceiver: tryDelayFreeze failed (non-fatal)", t
                            )
                        }
                    }
                    // Only invoke thawUidAsync when the uid is actually frozen
                    // (fall back to thawing if isUidFrozen is unavailable).
                    val frozen = if (isUidFrozenInvoker != null) {
                        isUidFrozenInvoker.invoke(chain.thisObject, calleeUid) == true
                    } else {
                        true
                    }
                    if (frozen) {
                        // Keep reason "bc_action" so module-triggered thaws are distinguishable.
                        thawUidAsyncInvoker.invoke(chain.thisObject, calleeUid, 1000, "bc_action")
                    }
                    return@intercept false
                }
            } catch (t: Throwable) {
                module.logErrorThrottled(
                    "Failed to evaluate GreezeManagerService#isRestrictReceiver", t
                )
            }
            chain.proceed()
        }
        module.deoptimize(isRestrictReceiverMethod)
    }

    // S11 (`isNeedCachedBroadcast` → false for c2dm) was removed on 2026-10-30.
    // It was shadowed end to end: the only caller of that method is
    // isRestrictReceiver's `else` branch, reached only when isAllowBroadcast
    // answered "restricted" — and the S10 hook answers the same c2dm question at
    // that method's entry, so the call site no longer runs. Its remaining face
    // was "c2dm from a caller that is not GMS", which the FCM hop never produces.
    // The trade is one layer instead of two: if S10 ever fails to install it
    // reports ERROR, and the ROM's freeze policy takes over as it does on a
    // device without this module.

    // ponytail: GMS is only ever APPENDED to the returned list, never removed
    //   from a ROM-side list. Comparable external modules remove GMS from
    //   `whiteApps` and from Millet's black/white lists on the assumption that
    //   they are restriction lists; that polarity has never been confirmed, and
    //   if any of them is an allow-list the removal tightens instead of
    //   loosening. Cost: the entry is rebuilt per query instead of persisted.
    //   Condition to revisit: bytecode or runtime proof of a list's polarity on
    //   this generation — and even then, prefer appending over removing.
    //
    // OS4 status (2026-10-30 second pass): the static seed already carries GMS —
    // `systemReady` loads sStaticWhiteList from framework-ext-res
    // `package_static_white_list_base` (0x110300ad, 33 entries, GMS included) —
    // so the append below is a no-op on this generation and the hook stays as an
    // OS3 hedge only. The `gms.persistent` append was removed with it: that is a
    // process name, not a package, and can never match an entry of a package
    // list.
    internal fun hookProcessPolicy(env: HookEnv) {
        val module = env.module
        val processPolicyClass = try {
            env.classLoader.loadClass("com.android.server.am.ProcessPolicy")
        } catch (e: ClassNotFoundException) {
            env.logSkip("ProcessPolicy class absent, skip")
            return
        }
        val getWhiteListMethod = try {
            processPolicyClass.getDeclaredMethod("getWhiteList", Int::class.javaPrimitiveType)
        } catch (e: NoSuchMethodException) {
            env.logSkip("ProcessPolicy#getWhiteList absent, skip")
            return
        }
        env.hookE(getWhiteListMethod).intercept { chain: XposedInterface.Chain ->
            val result = chain.proceed()
            try {
                val flags = chain.getArg(0)
                if (flags is Int && (flags and 1) != 0 && result is List<*>) {
                    // Only the returned copy is extended: getWhiteList builds a
                    // fresh ArrayList on every call (verified against the OS4
                    // miui-services dex), so an in-place add on `source` would
                    // have no observer — that write used to sit here.
                    val whiteList = ArrayList<Any?>(result)
                    HookerSupport.addIfAbsent(whiteList, HookerSupport.GMS_PACKAGE_NAME)
                    return@intercept whiteList
                }
            } catch (t: Throwable) {
                module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to extend ProcessPolicy white list", t)
            }
            result
        }
        module.deoptimize(getWhiteListMethod)
    }

    /**
     * P5 (defence): keep GMS out of the ROM's frozen-process wake-lock gate.
     *
     * `PowerManagerService#setWakeLockDisabledStateLocked` disables a cached
     * process's partial wakelocks unless
     * `PowerManagerServiceStub#isAllowWakeUpList(uid)` answers true; the stub
     * forwards to `GreezeManagerService#isAllowWakeUpList(uid)`, which resolves
     * the uid's packages and asks `AurogonImmobulusMode#isAllowWakeUpList(pkg)`
     * against `mAllowWakeUpPackageNameList` (built from the `_wakeuplist`
     * resource and refreshed by cloud). The module never injected GMS into that
     * list.
     *
     * Device facts (2026-10-28, `dumpsys power`): `no_cached_wake_locks=true`
     * and `disable_frozen_process_wakelocks=true (def)`, so the gate is live;
     * `dumpsys greezer` still shows GMS never frozen, so this stays defence in
     * depth rather than a claimed fix. Only the GMS uid is answered — every
     * other uid proceeds untouched.
     */
    internal fun hookAllowWakeUpList(env: HookEnv) {
        val module = env.module
        try {
            val greezeManagerServiceClass =
                env.classLoader.loadClass("com.miui.server.greeze.GreezeManagerService")
            val isAllowWakeUpListMethod = greezeManagerServiceClass.getDeclaredMethod(
                "isAllowWakeUpList", Int::class.javaPrimitiveType
            )
            env.hookE(isAllowWakeUpListMethod).intercept { chain: XposedInterface.Chain ->
                val result = chain.proceed()
                try {
                    val uid = chain.getArg(0)
                    if (uid is Int && env.isGmsUid(uid) && java.lang.Boolean.FALSE == result) {
                        // One-shot only when the ROM actually denied: a logged
                        // "kept" claim on an already-allowed call would be a
                        // sentinel that proves nothing.
                        if (!gmsWakeUpListAllowedLogged) {
                            gmsWakeUpListAllowedLogged = true
                            module.logGated(
                                Log.INFO, HookerSupport.TAG,
                                "GreezeManagerService#isAllowWakeUpList: re-allowed GMS " +
                                    "(uid $uid) after the ROM denied the wakelock"
                            )
                        }
                        return@intercept true
                    }
                } catch (t: Throwable) {
                    module.logGated(
                        Log.ERROR, HookerSupport.TAG, "isAllowWakeUpList hook failed", t
                    )
                }
                result
            }
            module.deoptimize(isAllowWakeUpListMethod)
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "GreezeManagerService#isAllowWakeUpList hooked for GMS"
            )
        } catch (e: ClassNotFoundException) {
            env.logSkip("GreezeManagerService class absent, isAllowWakeUpList skip")
        } catch (e: NoSuchMethodException) {
            env.logSkip("GreezeManagerService#isAllowWakeUpList absent, skip")
        }
    }

    // S31 (`isNeedCachedAlarmForAurogon` → false for GMS) was removed on
    // 2026-10-30, after the OS4 dex ruled it out end to end:
    //
    //   isNeedCachedAlarmForAurogonInner(uid)
    //     getFreezeState(uid) != FULLY_FROZEN → false
    //     isApp(uid) == false                → false
    //     !pkg.contains("xiaomi")            → false      ← GMS dies here
    //     …then mAurogonAlarmAllowList / ForbidList decide
    //
    // `com.google.android.gms` contains neither "xiaomi" nor "miui", so the ROM
    // answers false for the GMS uid before any policy list is consulted — the
    // hook's "true → false" branch had no input to act on, frozen or not. The
    // caller (`AlarmManagerService#triggerAlarmsLocked`) additionally requires
    // `isUidFrozen(creatorUid)`, which GMS never is on this device.

    internal fun hookAwareResourceControl(env: HookEnv) {
        val module = env.module
        val AwareResourceControlClass =
            env.classLoader.loadClass("com.miui.server.greeze.power.AwareResourceControl")
        val mNoNetworkBlackUidsField =
            AwareResourceControlClass.getDeclaredField("mNoNetworkBlackUids")
        mNoNetworkBlackUidsField.isAccessible = true
        for (constructor in AwareResourceControlClass.declaredConstructors) {
            env.hookE(constructor).intercept { chain: XposedInterface.Chain ->
                try {
                    chain.proceed()
                } finally {
                    try {
                        pruneGmsFromNoNetworkBlacklist(module, mNoNetworkBlackUidsField, chain.thisObject)
                    } catch (t: Throwable) {
                        module.logGated(
                            Log.ERROR, HookerSupport.TAG,
                            "Failed to modify AwareResourceControl.mNoNetworkBlackUids", t
                        )
                    }
                }
            }
            module.deoptimize(constructor)
        }
    }

    /**
     * S12/S13 safety net: tell greezer's freeze chain that GMS is no-restrict.
     *
     * Verified against OS3/OS4 miui-services.jar:
     * - AurogonImmobulusMode.isNoRestrictApp(String)Z  — the exact mNoRestrictAppSet
     *   check used by both lambda$triggerQuickFreeze$0 and PolicyMaker's filter chain.
     * - AurogonImmobulusMode.triggerQuickFreeze(I,I)V
     * - PolicyMaker.isAllowFreeze(I)I  — returns int (CANNOT_FREEZE constant).
     * - OS4 extra: isNoRestrictFreezeable(String,I)Z.
     *
     * All targets live in miui-services.jar (system_server). GMS itself is never
     * hooked — only the framework-side freeze policy is told to treat GMS as
     * no-restrict.
     */
    @Volatile
    private var sFreezeGateAnsweredLogged = false

    @Volatile
    private var sFreezeableAnsweredLogged = false

    internal fun hookGreezerNoRestrict(env: HookEnv) {
        val module = env.module
        val classLoader = env.classLoader
        try {
            val aurogonClass =
                classLoader.loadClass("com.miui.server.greeze.AurogonImmobulusMode")
            try {
                val isNoRestrictAppMethod = aurogonClass.getDeclaredMethod(
                    "isNoRestrictApp", String::class.java
                )
                env.hookE(isNoRestrictAppMethod).intercept { chain: XposedInterface.Chain ->
                    try {
                        val pkg = chain.getArg(0)
                        if (HookerSupport.GMS_PACKAGE_NAME == pkg) {
                            if (!sFreezeGateAnsweredLogged) {
                                sFreezeGateAnsweredLogged = true
                                module.logGated(
                                    Log.INFO, HookerSupport.TAG,
                                    "no-restrict chain: isNoRestrictApp(GMS) answered true " +
                                        "(freeze path consulted the module and skipped GMS)"
                                )
                            }
                            io.github.iamqwert.hypergreeze.records.GuardStats.recordFreezeExempt()
                            return@intercept true
                        }
                    } catch (t: Throwable) {
                        module.logErrorThrottled(
                            "Failed to evaluate AurogonImmobulusMode#isNoRestrictApp", t
                        )
                    }
                    chain.proceed()
                }
                module.deoptimize(isNoRestrictAppMethod)
            } catch (e: NoSuchMethodException) {
                env.logSkip("AurogonImmobulusMode#isNoRestrictApp absent, skip")
            }

            // OS4: isNoRestrictFreezeable(pkg, reason) — false means "do not freeze".
            try {
                val isNoRestrictFreezeableMethod = aurogonClass.getDeclaredMethod(
                    "isNoRestrictFreezeable", String::class.java, Int::class.javaPrimitiveType
                )
                env.hookE(isNoRestrictFreezeableMethod).intercept { chain: XposedInterface.Chain ->
                    try {
                        val pkg = chain.getArg(0)
                        if (HookerSupport.GMS_PACKAGE_NAME == pkg) {
                            if (!sFreezeableAnsweredLogged) {
                                sFreezeableAnsweredLogged = true
                                module.logGated(
                                    Log.INFO, HookerSupport.TAG,
                                    "no-restrict chain: isNoRestrictFreezeable(GMS) answered false " +
                                        "(the OS4 freezeable branch consulted the module)"
                                )
                            }
                            io.github.iamqwert.hypergreeze.records.GuardStats.recordFreezeExempt()
                            return@intercept false
                        }
                    } catch (t: Throwable) {
                        module.logErrorThrottled(
                            "Failed to evaluate AurogonImmobulusMode#isNoRestrictFreezeable", t
                        )
                    }
                    chain.proceed()
                }
                module.deoptimize(isNoRestrictFreezeableMethod)
            } catch (e: NoSuchMethodException) {
                env.logSkipOtherGeneration("AurogonImmobulusMode#isNoRestrictFreezeable")
            }

            // triggerQuickFreeze(uid, reason) — skip GMS entirely.
            val triggerQuickFreezeMethods = aurogonClass.declaredMethods.filter { m ->
                m.name == "triggerQuickFreeze" && m.parameterCount == 2
            }
            if (triggerQuickFreezeMethods.isEmpty()) {
                env.logSkip("AurogonImmobulusMode#triggerQuickFreeze(I,I) absent, skip")
            } else {
                for (method in triggerQuickFreezeMethods) {
                    method.isAccessible = true
                    env.hookE(method).intercept { chain: XposedInterface.Chain ->
                        try {
                            val uid = chain.getArg(0)
                            if (uid is Int && env.isGmsUid(uid)) {
                                return@intercept GmsSupport.skipValueFor(method.returnType)
                            }
                        } catch (t: Throwable) {
                            module.logErrorThrottled(
                                "Failed to evaluate AurogonImmobulusMode#triggerQuickFreeze", t
                            )
                        }
                        chain.proceed()
                    }
                    module.deoptimize(method)
                }
                module.logGated(Log.INFO, HookerSupport.TAG, "AurogonImmobulusMode#triggerQuickFreeze hooked")
            }
        } catch (e: ClassNotFoundException) {
            env.logSkip("AurogonImmobulusMode class absent, skip")
        } catch (e: Throwable) {
            module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to hook AurogonImmobulusMode", e)
        }

        // PolicyMaker.isAllowFreeze(uid): int return (CANNOT_FREEZE when in the
        // no-restrict set). Returning 0 / false for GMS closes the PowerStrategyMode
        // (tobg / from system) window before PowerKeeper regenerates the projection.
        try {
            val policyMakerClass =
                classLoader.loadClass("com.miui.server.greeze.power.PolicyMaker")
            val isAllowFreezeMethods = policyMakerClass.declaredMethods.filter { m ->
                m.name == "isAllowFreeze" && m.parameterCount == 1
            }
            if (isAllowFreezeMethods.isEmpty()) {
                env.logSkip("PolicyMaker#isAllowFreeze absent, skip")
            } else {
                for (method in isAllowFreezeMethods) {
                    method.isAccessible = true
                    env.hookE(method).intercept { chain: XposedInterface.Chain ->
                        try {
                            val uid = chain.getArg(0)
                            if (uid is Int && env.isGmsUid(uid)) {
                                return@intercept GmsSupport.skipValueFor(method.returnType)
                            }
                        } catch (t: Throwable) {
                            module.logErrorThrottled(
                                "Failed to evaluate PolicyMaker#isAllowFreeze", t
                            )
                        }
                        chain.proceed()
                    }
                    module.deoptimize(method)
                    module.logGated(
                        Log.INFO, HookerSupport.TAG,
                        "PolicyMaker#isAllowFreeze hooked (${method.returnType.simpleName})"
                    )
                }
            }
        } catch (e: ClassNotFoundException) {
            env.logSkip("PolicyMaker class absent, skip")
        } catch (e: Throwable) {
            module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to hook PolicyMaker#isAllowFreeze", e)
        }
    }

    private fun pruneGmsFromNoNetworkBlacklist(
        module: XposedInterface,
        blacklistField: Field,
        awareResourceControl: Any
    ) {
        val raw = blacklistField.get(awareResourceControl)
        if (raw !is Collection<*>) {
            return
        }
        @Suppress("UNCHECKED_CAST")
        val blacklist = raw as MutableCollection<Any?>
        // Name only: the OS4 field is List<String> seeded with package names, so a
        // uid can never be an element and remove(uid) was a guaranteed false that
        // additionally paid a PackageManager lookup on every construction.
        val removed = blacklist.remove(HookerSupport.GMS_PACKAGE_NAME)
        if (removed) {
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "Removed GMS from NoNetworkBlackUids (by package name)"
            )
        } else if (!noNetworkBlacklistMismatchLogged) {
            noNetworkBlacklistMismatchLogged = true
            module.logGated(
                Log.INFO, HookerSupport.TAG, "NoNetworkBlackUids (size=" + blacklist.size +
                    ") did not contain the GMS package name"
            )
        }
    }
}
