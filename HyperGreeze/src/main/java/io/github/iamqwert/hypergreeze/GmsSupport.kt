package io.github.iamqwert.hypergreeze

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import io.github.libxposed.api.XposedInterface
import java.util.concurrent.atomic.AtomicBoolean

/** Pure, order-preserving helpers for the `MILLET_NO_RESTRICT_APP` setting. */
internal object MilletSetting {

    fun parse(raw: String?): List<String> {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed == "null") return emptyList()
        val entries = LinkedHashSet<String>()
        for (part in trimmed.split(',')) {
            val entry = part.trim()
            if (entry.isNotEmpty()) entries.add(entry)
        }
        return entries.toList()
    }

    fun appendGms(
        raw: String?,
        gmsPackage: String = HookerSupport.GMS_PACKAGE_NAME
    ): List<String> {
        val entries = parse(raw).toMutableList()
        if (!entries.contains(gmsPackage)) entries.add(gmsPackage)
        return entries
    }

    fun serialize(entries: List<String>): String = entries.joinToString(", ")

    /** Whether [raw] still contains every [required] entry after a concurrent write. */
    fun keepsAll(raw: String?, required: Collection<String>): Boolean =
        parse(raw).toSet().containsAll(required)
}

/** Side-effect boundary for the Millet repair, injectable in unit tests. */
internal interface MilletStore {
    fun read(): String?
    fun write(value: String): Boolean
}

internal enum class MilletOutcome {
    AlreadyPresent, Repaired, DeferredConcurrent, FailedRead, FailedWrite, FailedVerify
}

/**
 * GMS no-restrict persistence repair (P3/P4 repair half) and outbound recovery.
 *
 * The PowerKeeper GMS hooks (`NetdExecutor`, `GmsObserver`, `PowerKeeperAppConfigure`)
 * live in [PowerKeeperHooks]; the greezer freeze-path safety net lives in
 * [GreezeHooks]. This object owns only the write-back of GMS into
 * `MILLET_NO_RESTRICT_APP` / userTable and the outbound reconnect nudge.
 */
internal object GmsSupport {

    /** Guards userTable write-back against re-entry via hooked config writers. */
    private val userTableReassertInFlight = AtomicBoolean(false)

    /** Serial background worker for blocking provider / Settings / Chimera IPC. */
    @Volatile
    private var ioHandler: Handler? = null

    private fun backgroundIoHandler(): Handler {
        val existing = ioHandler
        if (existing != null) return existing
        synchronized(this) {
            if (ioHandler == null) {
                val thread = HandlerThread("fcmlive-gms-io").apply {
                    isDaemon = true
                    start()
                }
                ioHandler = Handler(thread.looper)
            }
            return ioHandler!!
        }
    }

    /**
     * Read Settings.System.MILLET_NO_RESTRICT_APP and append GMS when missing.
     * Preserves every existing entry and ordering, checks stability before writing,
     * and verifies the result before triggering P4 recovery so an already-frozen
     * GMS gets a chance to reconnect. Also writes GMS's userTable.bgControl back
     * to "noRestrict" so the source row matches.
     *
     * Write-surface audit (2026-10-03, extended 2026-10-08, recounted
     * 2026-10-26): the module persists anything outside its own prefs in exactly
     * **three** places —
     *
     *  1. this one: `Settings.System.MILLET_NO_RESTRICT_APP`, GMS appended;
     *  2. [ensureGmsUserTableBgControl]: the PowerKeeper `userTable` row for GMS,
     *     `bgControl = noRestrict`;
     *  3. the WeChat doze keepout (default off) — and that one is **indirect**:
     *     the hook drops WeChat from `CommonAdapter.addPowerSaveWhitelistApps`'
     *     argument list and the *ROM* then writes `/data/system/deviceidle.xml`
     *     without it. The module never touches that file.
     *
     * The earlier "five places" count was wrong and is retired: it still listed
     * the autostart `10053` switch-op backfill, which 4.2.0 deleted, and the
     * fifth entry was never identified by anyone. Three is the whole surface;
     * a fourth would have to be a new write, and it has to justify itself
     * against this list.
     *
     * All three widen a restriction; none can blacklist an app, and there is no
     * path that leaves an app worse off after uninstalling the module than it
     * was before installing it. Runtime-only effects a reboot erases — sleep-mode
     * uid injections, netd/DNS rule rewrites, in-memory hook answers — are
     * deliberately not counted here: this list tracks what persists.
     */
    @Volatile
    private var sMilletPresentLogged = false

    @Volatile
    private var sNoContextLogged = false

    /**
     * Offloads [ensureGmsInMilletSetting] (which touches ContentResolver,
     * Settings.System and blocking Chimera recovery) off the hook callback
     * thread onto the serial [backgroundIoHandler].
     */
    internal fun postEnsureGmsInMilletSetting(
        module: XposedInterface,
        getSystemContext: () -> Context?
    ) {
        try {
            backgroundIoHandler().post {
                try {
                    ensureGmsInMilletSetting(module, getSystemContext)
                } catch (t: Throwable) {
                    module.logGated(Log.ERROR, HookerSupport.TAG, "Failed to repair MILLET_NO_RESTRICT_APP", t)
                }
            }
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "Failed to schedule MILLET_NO_RESTRICT_APP repair", t)
        }
    }

    /**
     * Offloads [ensureGmsUserTableBgControl] off the `fillScenarioContent` hook
     * chain so provider query/update/insert IPC never blocks PowerKeeper.
     */
    internal fun postEnsureGmsUserTableBgControl(
        module: XposedInterface,
        getSystemContext: () -> Context?
    ) {
        try {
            backgroundIoHandler().post {
                try {
                    ensureGmsUserTableBgControl(module, getSystemContext)
                } catch (t: Throwable) {
                    module.logGated(Log.WARN, HookerSupport.TAG, "P3: userTable write-back failed", t)
                }
            }
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "P3: failed to schedule userTable write-back", t)
        }
    }

    internal fun ensureGmsInMilletSetting(
        module: XposedInterface,
        getSystemContext: () -> Context?
    ) {
        ensureGmsUserTableBgControl(module, getSystemContext)
        val context = getSystemContext() ?: getPowerKeeperContext()
        if (context == null) {
            if (!sNoContextLogged) {
                sNoContextLogged = true
                module.logGated(
                    Log.WARN, HookerSupport.TAG,
                    "MILLET_NO_RESTRICT_APP: no system or PowerKeeper Context, skip repair"
                )
            }
            return
        }
        val resolver = context.contentResolver
        val outcome = reconcileMillet(
            module,
            object : MilletStore {
                override fun read(): String? =
                    android.provider.Settings.System.getString(
                        resolver,
                        HookerSupport.MILLET_NO_RESTRICT_APP_KEY
                    )

                override fun write(value: String): Boolean =
                    android.provider.Settings.System.putString(
                        resolver,
                        HookerSupport.MILLET_NO_RESTRICT_APP_KEY,
                        value
                    )
            }
        )
        // P4: if GMS was frozen during the missing-entry window, nudge it awake.
        if (outcome == MilletOutcome.Repaired) {
            recoverGmsConnection(module, context)
        }
    }

    /**
     * Read → compute → stability re-read → write → verify against concurrent writers.
     * Only [MilletOutcome.Repaired] means the setting was changed and GMS is present,
     * so callers can gate outbound recovery on a verified repair.
     */
    internal fun reconcileMillet(
        module: XposedInterface,
        store: MilletStore,
        gmsPackage: String = HookerSupport.GMS_PACKAGE_NAME
    ): MilletOutcome {
        val initial = try {
            store.read()
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: read failed, skip repair", t)
            return MilletOutcome.FailedRead
        }
        val existing = MilletSetting.parse(initial)
        if (existing.contains(gmsPackage)) {
            if (!sMilletPresentLogged) {
                sMilletPresentLogged = true
                module.logGated(
                    Log.INFO, HookerSupport.TAG,
                    "MILLET_NO_RESTRICT_APP: GMS already present (${existing.size} entries)"
                )
            }
            return MilletOutcome.AlreadyPresent
        }
        val desired = MilletSetting.appendGms(initial, gmsPackage)
        val candidate = MilletSetting.serialize(desired)
        val stable = try {
            store.read()
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: stability read failed, deferred", t)
            return MilletOutcome.DeferredConcurrent
        }
        if (stable != initial) {
            module.logGated(Log.WARN, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: changed concurrently, deferred")
            return MilletOutcome.DeferredConcurrent
        }
        val written = try {
            store.write(candidate)
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: append failed", t)
            return MilletOutcome.FailedWrite
        }
        if (!written) {
            module.logGated(Log.WARN, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: append returned false")
            return MilletOutcome.FailedWrite
        }
        val verified = try {
            store.read()
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: verify read failed", t)
            return MilletOutcome.FailedVerify
        }
        if (!MilletSetting.keepsAll(verified, desired)) {
            module.logGated(Log.WARN, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: verify failed after append (was: $initial)")
            return MilletOutcome.FailedVerify
        }
        module.logGated(Log.INFO, HookerSupport.TAG, "MILLET_NO_RESTRICT_APP: appended GMS (was: $initial)")
        return MilletOutcome.Repaired
    }

    /**
     * Write-back: set GMS's PowerKeeper userTable.bgControl to "noRestrict".
     *
     * P1 already injects GMS into the no-restrict projection and P3 rewrites
     * the compiled scenario; this keeps the *source* row aligned so
     * dealNoRestrictApp() and any regeneration that literally filters
     * bgControl="noRestrict" include GMS without leaning on the interceptors.
     * Only the GMS row is touched; other packages keep whatever the user set.
     */
    internal fun ensureGmsUserTableBgControl(
        module: XposedInterface,
        getSystemContext: () -> Context?
    ) {
        if (!userTableReassertInFlight.compareAndSet(false, true)) return
        try {
            val pk = getPowerKeeperContext()
            val sys = getSystemContext()
            val context = pk ?: sys
            if (context == null) {
                module.logGated(Log.WARN, HookerSupport.TAG, "userTable: no Context (powerKeeper=$pk system=$sys), skip write-back")
                return
            }
            module.logGated(Log.INFO, HookerSupport.TAG, "userTable: ensure GMS bgControl via ${if (pk != null) "powerkeeper" else "system"}")
            val uri = android.net.Uri.parse(HookerSupport.USER_TABLE_URI)
            val existingByUser = LinkedHashMap<Int, String?>()
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(HookerSupport.COL_USER_ID, HookerSupport.COL_BG_CONTROL),
                    "${HookerSupport.COL_PKG_NAME} = ?",
                    arrayOf(HookerSupport.GMS_PACKAGE_NAME),
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val userId = if (cursor.isNull(0)) 0 else cursor.getInt(0)
                        val bgControl = cursor.getString(1)
                        existingByUser[userId] = bgControl
                    }
                }
            } catch (t: Throwable) {
                module.logGated(Log.WARN, HookerSupport.TAG, "userTable: query failed", t)
                return
            }
            val targetUserIds = collectGmsTargetUserIds(context, existingByUser.keys)
            module.logGated(
                Log.INFO, HookerSupport.TAG,
                "userTable: GMS current rows=$existingByUser targetUsers=$targetUserIds"
            )
            for (userId in targetUserIds) {
                val current = existingByUser[userId]
                if (current == HookerSupport.BG_CONTROL_NO_RESTRICT) continue

                val values = android.content.ContentValues()
                values.put(HookerSupport.COL_BG_CONTROL, HookerSupport.BG_CONTROL_NO_RESTRICT)
                if (existingByUser.containsKey(userId)) {
                    try {
                        val updated = context.contentResolver.update(
                            uri,
                            values,
                            "${HookerSupport.COL_PKG_NAME} = ? AND ${HookerSupport.COL_USER_ID} = ?",
                            arrayOf(HookerSupport.GMS_PACKAGE_NAME, userId.toString())
                        )
                        module.logGated(
                            Log.INFO, HookerSupport.TAG,
                            "userTable: update user=$userId $current -> ${HookerSupport.BG_CONTROL_NO_RESTRICT} count=$updated"
                        )
                        if (updated > 0) continue
                    } catch (t: Throwable) {
                        module.logGated(Log.WARN, HookerSupport.TAG, "userTable: update failed for user=$userId", t)
                    }
                }
                values.put(HookerSupport.COL_PKG_NAME, HookerSupport.GMS_PACKAGE_NAME)
                values.put(HookerSupport.COL_USER_ID, userId)
                values.put(HookerSupport.COL_LAST_CONFIGURED, System.currentTimeMillis())
                try {
                    val inserted = context.contentResolver.insert(uri, values)
                    module.logGated(Log.INFO, HookerSupport.TAG, "userTable: insert user=$userId result=$inserted")
                } catch (t: Throwable) {
                    module.logGated(Log.WARN, HookerSupport.TAG, "userTable: insert GMS row failed for user=$userId", t)
                }
            }
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "userTable: ensure failed", t)
        } finally {
            userTableReassertInFlight.set(false)
        }
    }

    /**
     * Collect every userId whose PowerKeeper `userTable` should keep a GMS
     * `noRestrict` row: always user 0, every userId already present in
     * `existingUserIds`, plus any secondary user (e.g. XSpace userId=999 or
     * work profile) where GMS is actually installed.
     */
    private fun collectGmsTargetUserIds(
        context: Context,
        existingUserIds: Set<Int>
    ): Set<Int> {
        val targets = LinkedHashSet<Int>()
        targets.add(0)
        targets.addAll(existingUserIds)
        for (handle in HookerSupport.allUserHandles(context)) {
            val uid = HookerSupport.userIdOf(handle)
            if (uid == 0 || targets.contains(uid)) continue
            val userCtx = HookerSupport.createContextForUser(context, handle) ?: continue
            try {
                userCtx.packageManager.getApplicationInfo(HookerSupport.GMS_PACKAGE_NAME, 0)
                targets.add(uid)
            } catch (ignored: Throwable) {
                // GMS not installed in this secondary user; do not insert a row.
            }
        }
        return targets
    }

    /**
     * P4: ask GMS/GSF to re-establish its FCM connection and un-freeze.
     *
     * All actions are outbound IPC TO GMS/GSF (broadcasts + content query),
     * not hooks inside GMS. Inspired by FCMGuard's heartbeat approach:
     * GCM_RECONNECT alone may miss the MCS/GTalk reconnect paths on some
     * builds, so GTALK_HEARTBEAT and MCS_HEARTBEAT are also sent. GSF
     * (com.google.android.gsf) participates in the FCM transport chain
     * alongside GMS and is included as a target.
     */
    internal fun recoverGmsConnection(module: XposedInterface, context: Context) {
        sendRecoveryBroadcasts(module, context)
        queryChimera(module, context)
    }

    /**
     * The broadcast half of P4, split out because the two halves have different
     * cost: this one returns immediately, [queryChimera] blocks.
     */
    internal fun sendRecoveryBroadcasts(module: XposedInterface, context: Context) {
        for (target in arrayOf(HookerSupport.GMS_PACKAGE_NAME, HookerSupport.GSF_PACKAGE_NAME)) {
            for (action in HookerSupport.RECOVERY_BROADCAST_ACTIONS) {
                try {
                    val intent = Intent(action)
                    intent.setPackage(target)
                    context.sendBroadcast(intent)
                } catch (t: Throwable) {
                    module.logGated(Log.WARN, HookerSupport.TAG, "Failed to send $action to $target", t)
                }
            }
        }
        module.logGated(Log.INFO, HookerSupport.TAG, "P4: recovery broadcasts sent to GMS+GSF")
    }

    /**
     * The provider half of P4. Separate from the broadcasts because it is the
     * blocking call of the pair: callers that must not block (a hook chain) run it
     * on their own thread.
     */
    internal fun queryChimera(module: XposedInterface, context: Context) {
        try {
            val uri = android.net.Uri.parse(HookerSupport.CHIMERA_PROVIDER_URI)
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor?.close()
            module.logGated(Log.INFO, HookerSupport.TAG, "Chimera provider query completed")
        } catch (t: Throwable) {
            module.logGated(Log.WARN, HookerSupport.TAG, "Chimera provider query failed (non-fatal)", t)
        }
    }

    /**
     * PowerKeeper's own Context, distinct from system_server's.
     * Cached after the first successful lookup in this process.
     */
    @Volatile
    private var powerKeeperContext: Context? = null

    private fun getPowerKeeperContext(): Context? {
        if (powerKeeperContext != null) return powerKeeperContext
        return try {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val currentApplication = activityThreadClass.getMethod("currentApplication")
            val ctx = currentApplication.invoke(null)
            if (ctx is Context) {
                powerKeeperContext = ctx
                ctx
            } else {
                null
            }
        } catch (ignored: Throwable) {
            null
        }
    }

    internal fun skipValueFor(returnType: Class<*>): Any? {
        if (returnType == Void.TYPE || !returnType.isPrimitive) {
            return null
        }
        return when (returnType) {
            Boolean::class.javaPrimitiveType -> java.lang.Boolean.FALSE
            Int::class.javaPrimitiveType -> 0
            Long::class.javaPrimitiveType -> 0L
            Short::class.javaPrimitiveType -> 0.toShort()
            Byte::class.javaPrimitiveType -> 0.toByte()
            Char::class.javaPrimitiveType -> 0.toChar()
            Float::class.javaPrimitiveType -> 0f
            Double::class.javaPrimitiveType -> 0.0
            else -> null
        }
    }
}
