package io.github.iamqwert.hypergreeze.records

/** Overall connection health state for the top Hero card. */
internal enum class LinkHealthLevel {
    Healthy,
    Flaky,
    Connecting,
    Disconnected,
    Unknown
}

/** High-level verdict derived from the latest snapshot and recent events. */
internal data class LinkHealthVerdict(
    val level: LinkHealthLevel,
    /** Number of non-orderly or all closes in the last hour. */
    val recentCloses: Int,
    /** Most frequent close code in the last hour (or latest close when disconnected). */
    val primaryCloseCode: Int?,
    /** Current active/in-use network label (e.g. `WiFi 106`), empty if unknown. */
    val networkLabel: String,
    /** Current session uptime string from GMS snapshot (e.g. `2h 14m`), empty if unknown. */
    val uptimeLabel: String,
    /** Latest delivery total delay in ms when available. */
    val latestPushDelayMs: Int?,
    /** Whether the heartbeat path has seen a good heartbeat or is awaiting ack. */
    val awaitingHeartbeatAck: Boolean
)

/** One time bucket in the 24-hour stability pulse strip. */
internal enum class PulseStatus {
    NoData,
    Healthy,
    Watch,
    Error
}

internal data class PulseSlot(
    val startMs: Long,
    val endMs: Long,
    val status: PulseStatus,
    val eventCount: Int
)

/** Per-app push delivery summary computed from archived push events. */
internal data class AppPushStat(
    val packageName: String,
    val deliveredCount: Int,
    val failedCount: Int,
    val avgArrivalMs: Long?,
    val lastPushTs: Long
) {
    val totalCount: Int get() = deliveredCount + failedCount
}

/** Compact filter options for the main single-page feed. */
internal enum class FeedFilter {
    Curated,
    Push,
    Error
}

/**
 * One item in the curated single-page activity feed.
 *
 * Either a single high-signal [GcmEvent] or a collapsed burst of adjacent
 * network/reconnect/push-stage events so the feed reads like human updates
 * rather than raw ring lines.
 */
internal sealed interface FeedItem {
    val ts: Long
    val key: String
    val severity: EventSeverity

    data class Single(
        val event: GcmEvent,
        val kind: GcmEvent.EventKind,
        override val severity: EventSeverity
    ) : FeedItem {
        override val ts: Long get() = event.ts
        override val key: String get() = "s|${event.ts}|${event.text}"
    }

    /**
     * Multiple adjacent stages of a single push (Received + Acked + BroadcastCompleted)
     * collapsed into the most informative terminal event for that package.
     */
    data class PushBundle(
        val primary: GcmEvent,
        val primaryKind: GcmEvent.EventKind,
        val packageName: String,
        val stageCount: Int,
        override val severity: EventSeverity
    ) : FeedItem {
        override val ts: Long get() = primary.ts
        override val key: String get() = "p|${primary.ts}|$packageName|$stageCount"
    }

    /**
     * A short burst of network handover / reconnect lines collapsed into one
     * readable summary row.
     */
    data class ReconnectBurst(
        val latest: GcmEvent,
        val count: Int,
        val recovered: Boolean,
        override val severity: EventSeverity
    ) : FeedItem {
        override val ts: Long get() = latest.ts
        override val key: String get() = "r|${latest.ts}|$count"
    }
}

internal object RecordsAnalytics {

    private const val ONE_HOUR_MS = 60L * 60 * 1000
    private const val TWENTY_FOUR_HOURS_MS = 24L * ONE_HOUR_MS
    private const val PUSH_MERGE_WINDOW_MS = 10_000L
    private const val RECONNECT_BURST_WINDOW_MS = 30_000L

    fun evaluateLinkHealth(
        archive: RecordsStore.Archive,
        now: Long = System.currentTimeMillis()
    ): LinkHealthVerdict {
        val snapshot = archive.snapshot
            ?: return LinkHealthVerdict(
                level = LinkHealthLevel.Unknown,
                recentCloses = 0,
                primaryCloseCode = null,
                networkLabel = "",
                uptimeLabel = "",
                latestPushDelayMs = null,
                awaitingHeartbeatAck = false
            )
        val refTime = if (archive.fetchedAt > 0L) archive.fetchedAt else now
        val recentCloses = archive.events.filter { event ->
            event.ts >= refTime - ONE_HOUR_MS &&
                EventTaxonomy.kindOf(event) == GcmEvent.EventKind.Close
        }
        val nonOrderlyRecent = recentCloses.filter {
            EventTaxonomy.severity(it) != EventSeverity.Normal
        }
        val primaryCloseCode = if (snapshot.connected) {
            (nonOrderlyRecent.ifEmpty { recentCloses })
                .mapNotNull { GcmDumpParser.parseClose(it.text)?.code }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
        } else {
            archive.events.firstNotNullOfOrNull { event ->
                if (EventTaxonomy.kindOf(event) == GcmEvent.EventKind.Close) {
                    GcmDumpParser.parseClose(event.text)?.code
                } else {
                    null
                }
            }
        }

        val level = when {
            snapshot.connected && nonOrderlyRecent.isEmpty() -> LinkHealthLevel.Healthy
            snapshot.connected -> LinkHealthLevel.Flaky
            snapshot.connecting -> LinkHealthLevel.Connecting
            else -> LinkHealthLevel.Disconnected
        }

        val networkLabel = snapshot.network.inUse
            .ifBlank { snapshot.network.active }
            .ifBlank { snapshot.network.preferred }

        return LinkHealthVerdict(
            level = level,
            recentCloses = nonOrderlyRecent.size,
            primaryCloseCode = primaryCloseCode,
            networkLabel = networkLabel,
            uptimeLabel = snapshot.connectTime,
            latestPushDelayMs = snapshot.totalDelay?.totalMs,
            awaitingHeartbeatAck = snapshot.heartbeatAwaitingAck
        )
    }

    /**
     * Divides the trailing 24 hours ending at [now] into [slotCount] equal slots
     * (default 24 one-hour bars) ordered oldest → newest for left-to-right drawing.
     */
    fun build24hPulse(
        archive: RecordsStore.Archive,
        now: Long = System.currentTimeMillis(),
        slotCount: Int = 24
    ): List<PulseSlot> {
        if (slotCount <= 0) return emptyList()
        val refEnd = maxOf(now, archive.fetchedAt)
        val windowStart = refEnd - TWENTY_FOUR_HOURS_MS
        val stepMs = TWENTY_FOUR_HOURS_MS / slotCount

        val buckets = Array(slotCount) { mutableListOf<GcmEvent>() }
        for (event in archive.events) {
            if (event.ts < windowStart || event.ts > refEnd) continue
            val idx = ((event.ts - windowStart) / stepMs).toInt().coerceIn(0, slotCount - 1)
            buckets[idx].add(event)
        }

        return List(slotCount) { idx ->
            val start = windowStart + idx * stepMs
            val end = if (idx == slotCount - 1) refEnd else start + stepMs
            val list = buckets[idx]
            val status = when {
                list.isEmpty() -> {
                    // If this is the current (rightmost) slot and we have a fresh connected snapshot,
                    // reflect live connectivity even when the ring was quiet this hour.
                    val isLatestSlot = idx == slotCount - 1
                    val snap = archive.snapshot
                    if (isLatestSlot && snap != null && archive.fetchedAt >= start) {
                        when {
                            snap.connected -> PulseStatus.Healthy
                            snap.connecting -> PulseStatus.Watch
                            else -> PulseStatus.Error
                        }
                    } else {
                        PulseStatus.NoData
                    }
                }
                list.any { EventTaxonomy.severity(it) == EventSeverity.Error } -> PulseStatus.Error
                list.any { EventTaxonomy.severity(it) == EventSeverity.Watch } -> PulseStatus.Watch
                else -> PulseStatus.Healthy
            }
            PulseSlot(
                startMs = start,
                endMs = end,
                status = status,
                eventCount = list.size
            )
        }
    }

    /**
     * Aggregates push delivery counts and average arrival latency per app across
     * the archive. Counts terminal delivery outcomes (BroadcastCompleted /
     * ProxiedNotification) when present, falling back to MessageReceived so
     * apps that only show arrival lines still appear.
     */
    fun buildPushStats(events: List<GcmEvent>): List<AppPushStat> {
        val arrivals = EventTaxonomy.pushArrivals(events)
        data class Acc(
            var completed: Int = 0,
            var receivedOnly: Int = 0,
            var failed: Int = 0,
            var latencySum: Long = 0L,
            var latencyCount: Int = 0,
            var lastTs: Long = 0L
        )
        val map = LinkedHashMap<String, Acc>()
        for (event in events) {
            val kind = EventTaxonomy.kindOf(event)
            if (!isPushKind(kind)) continue
            val pkg = extractPackage(event, kind) ?: continue
            val acc = map.getOrPut(pkg) { Acc() }
            if (event.ts > acc.lastTs) acc.lastTs = event.ts
            when (kind) {
                GcmEvent.EventKind.BroadcastCompleted,
                GcmEvent.EventKind.ProxiedNotification -> {
                    acc.completed++
                    val ms = arrivals[event]
                        ?: GcmDumpParser.parseBroadcastCompleted(event.text)?.durationMs?.toLong()
                    if (ms != null && ms >= 0L) {
                        acc.latencySum += ms
                        acc.latencyCount++
                    }
                }
                GcmEvent.EventKind.MessageReceived -> {
                    acc.receivedOnly++
                }
                GcmEvent.EventKind.BroadcastFailed,
                GcmEvent.EventKind.BroadcastNoResponse,
                GcmEvent.EventKind.BroadcastCancelled -> {
                    acc.failed++
                }
                else -> Unit
            }
        }
        return map.entries.mapNotNull { (pkg, acc) ->
            val delivered = if (acc.completed > 0) acc.completed else acc.receivedOnly
            if (delivered == 0 && acc.failed == 0) return@mapNotNull null
            AppPushStat(
                packageName = pkg,
                deliveredCount = delivered,
                failedCount = acc.failed,
                avgArrivalMs = if (acc.latencyCount > 0) acc.latencySum / acc.latencyCount else null,
                lastPushTs = acc.lastTs
            )
        }.sortedWith(
            compareByDescending<AppPushStat> { it.totalCount }
                .thenByDescending { it.lastPushTs }
        )
    }

    /**
     * Produces a concise, high-signal activity feed for the main records page.
     *
     * Events are assumed newest-first (matching [RecordsStore.Archive.events]).
     */
    fun buildCuratedFeed(
        events: List<GcmEvent>,
        filter: FeedFilter,
        limit: Int = 10
    ): List<FeedItem> {
        val filtered = events.filter { event ->
            val kind = EventTaxonomy.kindOf(event)
            val severity = EventTaxonomy.severity(event, kind)
            when (filter) {
                FeedFilter.Curated -> isCuratedWorthy(kind, severity)
                FeedFilter.Push -> isPushKind(kind)
                FeedFilter.Error -> severity == EventSeverity.Watch || severity == EventSeverity.Error
            }
        }
        if (filtered.isEmpty()) return emptyList()

        val result = ArrayList<FeedItem>(minOf(limit, filtered.size))
        var i = 0
        while (i < filtered.size && result.size < limit) {
            val head = filtered[i]
            val headKind = EventTaxonomy.kindOf(head)
            val headSeverity = EventTaxonomy.severity(head, headKind)

            // 1. Merge adjacent push stages for the same package within 10s.
            if (isPushKind(headKind)) {
                val pkg = extractPackage(head, headKind)
                if (pkg != null) {
                    var j = i + 1
                    var best = head
                    var bestKind = headKind
                    var worstSeverity = headSeverity
                    while (j < filtered.size) {
                        val next = filtered[j]
                        val nextKind = EventTaxonomy.kindOf(next)
                        if (!isPushKind(nextKind)) break
                        if (extractPackage(next, nextKind) != pkg) break
                        if (head.ts - next.ts > PUSH_MERGE_WINDOW_MS) break
                        val nextSeverity = EventTaxonomy.severity(next, nextKind)
                        worstSeverity = maxSeverity(worstSeverity, nextSeverity)
                        if (pushStagePriority(nextKind) > pushStagePriority(bestKind)) {
                            best = next
                            bestKind = nextKind
                        }
                        j++
                    }
                    val count = j - i
                    result += if (count > 1) {
                        FeedItem.PushBundle(
                            primary = best,
                            primaryKind = bestKind,
                            packageName = pkg,
                            stageCount = count,
                            severity = worstSeverity
                        )
                    } else {
                        FeedItem.Single(head, headKind, headSeverity)
                    }
                    i = j
                    continue
                }
            }

            // 2. In Curated mode, collapse adjacent reconnect/network-churn bursts (>= 3 lines within 30s).
            if (filter == FeedFilter.Curated && isReconnectChurnKind(headKind)) {
                var j = i + 1
                var worstSeverity = headSeverity
                var sawConnected = headKind == GcmEvent.EventKind.Connected
                while (j < filtered.size) {
                    val next = filtered[j]
                    val nextKind = EventTaxonomy.kindOf(next)
                    if (!isReconnectChurnKind(nextKind)) break
                    if (filtered[j - 1].ts - next.ts > RECONNECT_BURST_WINDOW_MS) break
                    val nextSeverity = EventTaxonomy.severity(next, nextKind)
                    worstSeverity = maxSeverity(worstSeverity, nextSeverity)
                    if (nextKind == GcmEvent.EventKind.Connected) sawConnected = true
                    j++
                }
                val count = j - i
                if (count >= 3) {
                    result += FeedItem.ReconnectBurst(
                        latest = head,
                        count = count,
                        recovered = sawConnected && headKind == GcmEvent.EventKind.Connected,
                        severity = if (sawConnected && headKind == GcmEvent.EventKind.Connected && worstSeverity == EventSeverity.Watch) {
                            EventSeverity.Normal
                        } else {
                            worstSeverity
                        }
                    )
                    i = j
                    continue
                }
            }

            result += FeedItem.Single(head, headKind, headSeverity)
            i++
        }
        return result
    }

    private fun isCuratedWorthy(kind: GcmEvent.EventKind, severity: EventSeverity): Boolean {
        if (severity == EventSeverity.Error || severity == EventSeverity.Watch) return true
        return when (kind) {
            // Routine healthy heartbeats, protocol IQ, login requests, and normal doze flips stay out of the home feed.
            GcmEvent.EventKind.Heartbeat,
            GcmEvent.EventKind.IqStanza,
            GcmEvent.EventKind.Login,
            GcmEvent.EventKind.Doze,
            GcmEvent.EventKind.MessageAcked,
            GcmEvent.EventKind.Other -> false
            else -> true
        }
    }

    private fun isPushKind(kind: GcmEvent.EventKind): Boolean = when (kind) {
        GcmEvent.EventKind.MessageReceived,
        GcmEvent.EventKind.MessageAcked,
        GcmEvent.EventKind.BroadcastCompleted,
        GcmEvent.EventKind.ProxiedNotification,
        GcmEvent.EventKind.BroadcastCancelled,
        GcmEvent.EventKind.BroadcastFailed,
        GcmEvent.EventKind.BroadcastNoResponse -> true
        else -> false
    }

    private fun isReconnectChurnKind(kind: GcmEvent.EventKind): Boolean = when (kind) {
        GcmEvent.EventKind.Connected,
        GcmEvent.EventKind.Network,
        GcmEvent.EventKind.Reconnect,
        GcmEvent.EventKind.Close,
        GcmEvent.EventKind.ServerClose -> true
        else -> false
    }

    private fun pushStagePriority(kind: GcmEvent.EventKind): Int = when (kind) {
        GcmEvent.EventKind.BroadcastFailed,
        GcmEvent.EventKind.BroadcastNoResponse -> 5
        GcmEvent.EventKind.BroadcastCancelled -> 4
        GcmEvent.EventKind.BroadcastCompleted,
        GcmEvent.EventKind.ProxiedNotification -> 3
        GcmEvent.EventKind.MessageReceived -> 2
        GcmEvent.EventKind.MessageAcked -> 1
        else -> 0
    }

    private fun maxSeverity(a: EventSeverity, b: EventSeverity): EventSeverity {
        fun rank(s: EventSeverity) = when (s) {
            EventSeverity.Error -> 3
            EventSeverity.Watch -> 2
            EventSeverity.Normal -> 1
            EventSeverity.Unknown -> 0
        }
        return if (rank(a) >= rank(b)) a else b
    }

    private fun extractPackage(event: GcmEvent, kind: GcmEvent.EventKind): String? = when (kind) {
        GcmEvent.EventKind.MessageReceived -> GcmDumpParser.parseMessageReceived(event.text)?.packageName
        GcmEvent.EventKind.MessageAcked -> GcmDumpParser.parseMessageAcked(event.text)?.packageName
        GcmEvent.EventKind.BroadcastCompleted -> GcmDumpParser.parseBroadcastCompleted(event.text)?.packageName
        GcmEvent.EventKind.BroadcastFailed,
        GcmEvent.EventKind.BroadcastNoResponse -> GcmDumpParser.parseBroadcastTarget(event.text)
        GcmEvent.EventKind.BroadcastCancelled -> GcmDumpParser.parseCancelledTarget(event.text)
        GcmEvent.EventKind.ProxiedNotification -> GcmDumpParser.parseProxiedTarget(event.text)
        else -> null
    }
}
