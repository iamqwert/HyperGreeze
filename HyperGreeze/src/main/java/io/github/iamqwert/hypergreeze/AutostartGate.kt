package io.github.iamqwert.hypergreeze

import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

/**
 * MIUI autostart gate — the service-bind checkpoint.
 *
 * `AutoStartManagerServiceStubImpl#isAllowStartService` is the stub a MIUI bind
 * passes through before the autostart answer is returned; its record is the same
 * per-app autostart entry MIUIOP 10008 gates at its root. With the experiment
 * switch on, a `false` verdict is re-answered `true` for a checked app; with it
 * off, the ROM's verdict proceeds untouched.
 *
 * The ROM's body runs first, and only its denial is overridden (2026-11-01).
 * Decoded from the OS4 miui-services dex, the 4-arg overload is, in order:
 * resolve the service → `BarrageListenerServiceStub#isAllowStartBarrage(pkg)`
 * (false ⇒ "MiBarrage: Disallowing to start service" + deny) →
 * `AppOpsManager#noteOpNoThrow(10008, uid, pkg, "…#isAllowStartService")`
 * (anything but MODE_ALLOWED ⇒ "MIUILOG- Reject service" + deny). Answering
 * `true` at entry skipped the barrage gate and the appop bookkeeping, which
 * this module never meant to touch; `chain.proceed()` first keeps both running.
 *
 * What `proceed()` cannot bring back is attribution: it returns one `boolean`,
 * so a `false` from the resolve step, from the barrage gate and from a 10008
 * miss are indistinguishable here. The override is therefore "the ROM denied
 * this call", not "the autostart record denied it" — including a 10008 miss the
 * user created by switching autostart OFF in 手机管家, which a checked app's
 * switch will then override. Read this gate as *removing a MIUI veto*, never as
 * *restoring AOSP*: AOSP has no per-app autostart boolean to restore, and its
 * own limits on this path (`startServiceLocked`'s background rule, app standby,
 * OOM adj) are left exactly as they are.
 *
 * Where the answer is read — counted by call edge on the OS4 miui-services dex,
 * the 3-arg shape `(Context, Intent, int)` has four outside readers:
 * `ActiveServiceManagementImpl#canBindService`,
 * `AccountManagerServiceImpl#canBindService`,
 * `SyncManagerStubImpl#canBindService` and
 * `SecurityManagerService#isAllowStartService`; the 4-arg shape is read by the
 * job verdict, `JobServiceContextImpl#checkIfCancelJob`. Binding is the one this
 * switch exists for; account sync, sync adapters, the security centre's own
 * query and job cancellation inherit the same answer and are not push paths.
 * The hook sits on the method, so it cannot tell the five apart: all of them
 * widen or none does. That is why the UI row names them instead of claiming a
 * bind-only scope.
 *
 * Neither overload sits on the `startService` path either
 * (`ActiveServices#startServiceLocked` has no MIUI call edge), so this is not
 * how a c2dm push brings a dead app up — that runs on the broadcast path
 * (S9/S10/S17).
 *
 * The process rung (`ProcessManagerService#isAllowAutoStart`) is retired
 * (2026-12-08). Ten call sites read it — restart / xmsf / camera / ODM /
 * `isForceStopEnable` / `isFastBootEnable` — and widening it short-circuited
 * seven later checks inside `ProcessStarter#isAllowRestartProcessLock`, flipped
 * the force-stop verdict to "not stoppable" and *granted* fast boot; none of
 * that is delivery, and a c2dm cold start never touched it. Preload never went
 * through it either: `MiuiAppLaunchPreloadImpl#checkIfAutoStartApp` reads the
 * raw 10008 record through `AppOpsUtils#getApplicationAutoStart`.
 *
 * The restart gate (`canRestartServiceLocked`) and the appop root gate
 * (`MIUIOP 10008` reads system-wide) stay retired: `restart DENIED` is
 * observable from the ROM's autostart manager and does not block delivery, and
 * answering the appop root would change every caller of `10008`, not just the
 * push path.
 *
 * Nothing is written — the answer exists for the duration of one call, so
 * flipping the switch off restores the ROM's own behaviour at the next start.
 */
internal object AutostartGate {

    /**
     * Diagnostics: one line per (package, entry) the gate re-answered, keyed by
     * `package|action|component`. Per entry rather than per package so a second
     * entry point for the same app is not swallowed by the first — that is the
     * only data telling us *which* checkpoint a checked app actually hits
     * (FCM messaging-service bind vs. a Job verdict vs. account sync).
     * Only denied-and-re-allowed calls reach the insert, so the set stays
     * bounded by the checked apps and the services they declare.
     */
    private val autostartGateBypassLogged = ConcurrentHashMap.newKeySet<String>()

    private const val AUTOSTART_STUB_CLASS =
        "com.android.server.am.AutoStartManagerServiceStubImpl"
    private const val ALLOW_START_SERVICE_METHOD = "isAllowStartService"

    /**
     * Install the hook on every `isAllowStartService` overload that returns
     * boolean — the stub carries a 3- and a 4-parameter shape on this ROM, and
     * both route the same decision. The Intent is found among the arguments
     * rather than by position, because the two shapes place it differently.
     */
    internal fun hookAutostartGate(
        env: HookEnv,
        // The switch is read per call, so a flip takes effect on the next
        // qualifying bind without a reload.
        isServiceReleaseEnabled: () -> Boolean
    ) {
        hookServiceStart(env, isServiceReleaseEnabled)
    }

    private fun hookServiceStart(
        env: HookEnv,
        isReleaseEnabled: () -> Boolean
    ) {
        val module = env.module
        val stubClass = try {
            env.classLoader.loadClass(AUTOSTART_STUB_CLASS)
        } catch (ignored: ClassNotFoundException) {
            env.logSkipOtherGeneration("AutoStartManagerServiceStubImpl#$ALLOW_START_SERVICE_METHOD")
            return
        }
        val methods: List<Method> = stubClass.declaredMethods.filter {
            it.name == ALLOW_START_SERVICE_METHOD &&
                it.returnType == Boolean::class.javaPrimitiveType
        }
        if (methods.isEmpty()) {
            env.logSkip("$AUTOSTART_STUB_CLASS#$ALLOW_START_SERVICE_METHOD absent, skip")
            return
        }
        for (method in methods) {
            method.isAccessible = true
            env.hookE(method).intercept { chain: XposedInterface.Chain ->
                val result = chain.proceed()
                try {
                    if (java.lang.Boolean.FALSE == result && isReleaseEnabled()) {
                        val intent = chain.args.firstOrNull { it is Intent } as? Intent
                        // The stub is also asked for component-less starts; a
                        // null target cannot be matched against the allowlist,
                        // so those keep the ROM's denial.
                        val target = intent?.component?.packageName ?: intent?.getPackage()
                        if (intent != null && target != null &&
                            AllowlistGate.moduleAppliesTo(module, env::systemContext, target)
                        ) {
                            // Fires only when the ROM actually denied, so
                            // silence means "the gate never had to answer",
                            // not "the hook never ran". The three fields are
                            // what tells the entry apart: an FCM messaging
                            // bind carries MESSAGING_EVENT, a Job verdict
                            // carries the JobService component, and account
                            // sync carries the sync adapter's own action.
                            val action = intent.action ?: "-"
                            val component = intent.component?.className ?: "-"
                            if (autostartGateBypassLogged.add("$target|$action|$component")) {
                                module.logGated(
                                    Log.INFO, HookerSupport.TAG,
                                    "autostart gate: re-allowed $target (action=$action, " +
                                        "component=$component, ${method.parameterCount}-arg) " +
                                        "after the ROM denied the service start"
                                )
                            }
                            return@intercept true
                        }
                    }
                } catch (t: Throwable) {
                    module.logGated(
                        Log.ERROR, HookerSupport.TAG, "isAllowStartService hook failed", t
                    )
                }
                result
            }
            module.deoptimize(method)
        }
    }
}
