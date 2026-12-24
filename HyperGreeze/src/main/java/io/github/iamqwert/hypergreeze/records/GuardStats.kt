package io.github.iamqwert.hypergreeze.records

import java.util.concurrent.atomic.AtomicLong

/**
 * Immutable snapshot of hook-side guard interventions since the current
 * `system_server` boot.
 *
 * Carried alongside the GCM dump in [RecordsProtocol.EXTRA_GUARD_STATS] so the
 * records page can show what the module actually protected without polling,
 * spawning background threads, or touching disk from `system_server`.
 */
data class GuardStatsSnapshot(
    /** Freeze exemptions and unfreeze/net-restrict protections for GMS/allowlisted apps. */
    val freezeExempts: Long = 0L,
    /** FCM broadcast/job wakeups explicitly allowed past HyperOS restrictions. */
    val broadcastGuards: Long = 0L,
    /** GMS heartbeat/keepalive alarms prevented from deferral or denial. */
    val alarmGuards: Long = 0L,
    /** Sleep-mode whitelist and partial wakelock exemptions for GMS. */
    val sleepWakelockGuards: Long = 0L,
    /** Wall-clock timestamp (ms) when the hook process initialized these counters. */
    val sinceMs: Long = 0L
) {
    val total: Long
        get() = freezeExempts + broadcastGuards + alarmGuards + sleepWakelockGuards

    val isEmpty: Boolean
        get() = total == 0L && sinceMs == 0L

    fun encode(): String =
        "v1;f=$freezeExempts;b=$broadcastGuards;a=$alarmGuards;s=$sleepWakelockGuards;t=$sinceMs"

    companion object {
        fun decode(raw: String?): GuardStatsSnapshot? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split(';')
            if (parts.firstOrNull() != "v1") return null
            var f = 0L
            var b = 0L
            var a = 0L
            var s = 0L
            var t = 0L
            for (i in 1 until parts.size) {
                val part = parts[i]
                val eq = part.indexOf('=')
                if (eq <= 0 || eq >= part.length - 1) continue
                val key = part.substring(0, eq)
                val value = part.substring(eq + 1).toLongOrNull()?.coerceAtLeast(0L) ?: continue
                when (key) {
                    "f" -> f = value
                    "b" -> b = value
                    "a" -> a = value
                    "s" -> s = value
                    "t" -> t = value
                }
            }
            return GuardStatsSnapshot(
                freezeExempts = f,
                broadcastGuards = b,
                alarmGuards = a,
                sleepWakelockGuards = s,
                sinceMs = t
            )
        }
    }
}

/**
 * Lock-free, allocation-free hook-side counters in `system_server`.
 *
 * Incremented only on real module interventions; never logs, never blocks,
 * never allocates on the hot path.
 */
internal object GuardStats {
    private val freezeExempts = AtomicLong(0L)
    private val broadcastGuards = AtomicLong(0L)
    private val alarmGuards = AtomicLong(0L)
    private val sleepWakelockGuards = AtomicLong(0L)
    private val sinceMs = AtomicLong(0L)

    private fun ensureStarted() {
        if (sinceMs.get() == 0L) {
            sinceMs.compareAndSet(0L, System.currentTimeMillis())
        }
    }

    internal fun recordFreezeExempt() {
        ensureStarted()
        freezeExempts.incrementAndGet()
    }

    internal fun recordBroadcastGuard() {
        ensureStarted()
        broadcastGuards.incrementAndGet()
    }

    internal fun recordAlarmGuard() {
        ensureStarted()
        alarmGuards.incrementAndGet()
    }

    internal fun recordSleepWakelockGuard() {
        ensureStarted()
        sleepWakelockGuards.incrementAndGet()
    }

    internal fun snapshot(): GuardStatsSnapshot {
        ensureStarted()
        return GuardStatsSnapshot(
            freezeExempts = freezeExempts.get(),
            broadcastGuards = broadcastGuards.get(),
            alarmGuards = alarmGuards.get(),
            sleepWakelockGuards = sleepWakelockGuards.get(),
            sinceMs = sinceMs.get()
        )
    }

    internal fun encodeCurrent(): String = snapshot().encode()
}
