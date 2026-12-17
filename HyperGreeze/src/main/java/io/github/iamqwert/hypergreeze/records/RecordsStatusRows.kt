package io.github.iamqwert.hypergreeze.records

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.iamqwert.hypergreeze.R
import java.util.Locale

/** Verdict folded into the 连接状态 row: connected flag plus closes in the last hour (null when bare state suffices). */
@Composable
internal fun connectionVerdictDetail(archive: RecordsStore.Archive): String? {
    val snapshot = archive.snapshot ?: return null
    // Use the read's clock, not "now", so unrelated recompositions do not shift the window.
    val readAt = if (archive.fetchedAt > 0L) archive.fetchedAt else System.currentTimeMillis()
    val closes = remember(archive.events, readAt) {
        archive.events.filter { event ->
            event.ts >= readAt - VERDICT_WINDOW_MS &&
                EventTaxonomy.kindOf(event) == GcmEvent.EventKind.Close
        }
    }
    val latestClose = remember(archive.events) {
        archive.events.firstNotNullOfOrNull { event ->
            if (EventTaxonomy.kindOf(event) == GcmEvent.EventKind.Close) event else null
        }
    }
    // Close codes most frequent first; an unparsable code keeps its own bucket so counts add up.
    val reasonCounts = remember(closes) {
        closes.groupingBy { GcmDumpParser.parseClose(it.text)?.code }
            .eachCount()
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<Int?, Int>> { it.value }
                    .thenBy { it.key ?: Int.MAX_VALUE }
            )
    }
    if (snapshot.connected) {
        if (closes.isEmpty()) return stringResource(R.string.records_verdict_no_drops)
        val separator = stringResource(R.string.records_list_separator)
        val onlyCode = reasonCounts.singleOrNull()?.key
        if (reasonCounts.size == 1) {
            // One reason all hour: name it.
            return if (onlyCode != null) {
                stringResource(
                    R.string.records_verdict_drops_reason,
                    closes.size,
                    closeText(onlyCode)
                )
            } else {
                stringResource(R.string.records_verdict_drops, closes.size)
            }
        }
        // Several reasons: list the split instead of inventing a winner.
        val parts = ArrayList<String>(reasonCounts.size)
        for ((code, count) in reasonCounts) {
            parts += if (code != null) {
                stringResource(R.string.records_verdict_reason_count, closeText(code), count)
            } else {
                stringResource(R.string.records_verdict_reason_unknown_count, count)
            }
        }
        return stringResource(
            R.string.records_verdict_reasons,
            closes.size,
            parts.joinToString(separator)
        )
    }
    val last = latestClose ?: return null
    val ago = secondsText(((readAt - last.ts) / 1000).coerceAtLeast(0L).toInt())
    val reason = GcmDumpParser.parseClose(last.text)?.code?.let { closeText(it) }
    return if (reason != null) {
        stringResource(R.string.records_verdict_last_reason, ago, reason)
    } else {
        stringResource(R.string.records_verdict_last, ago)
    }
}

/**
 * Connection block. State is three-way: `Connecting` has no Client block, so a
 * two-way read would show it as disconnected.
 */
@Composable
internal fun connectionConfigRows(
    snapshot: GcmSnapshot,
    /** The newest close the event ring still holds: code and when it fired. */
    lastClose: Pair<Int, Long>?,
    /** The verdict folded into the 状态 row; null when it has nothing to add. */
    stateDetail: String?,
    /** What the 更新于 row reads — a clock, or the reason it cannot date the read. */
    updatedValue: String
): List<Pair<String, String>> {
    return buildList {
        val state = when {
            snapshot.connected -> stringResource(R.string.records_connected_state)
            snapshot.connecting -> stringResource(R.string.records_connecting_state)
            else -> stringResource(R.string.records_disconnected_state)
        }
        add(
            stringResource(R.string.records_connection_state) to if (stateDetail != null) {
                stringResource(R.string.records_state_note, state, stateDetail)
            } else {
                state
            }
        )
        if (snapshot.endpoint.isNotEmpty()) {
            add(stringResource(R.string.records_endpoint) to snapshot.endpoint)
        }
        // Directly under 服务端: the two answer the same question — which server,
        // and how long has this session with it been up. The counters below
        // (stream / connects / limit) are identities and budgets, not the pair.
        add(stringResource(R.string.records_connected_for) to snapshot.connectTime.ifEmpty { "—" })
        // The read's own timestamp, directly under the session's age: both
        // answer "how recent is what I am reading".
        add(stringResource(R.string.records_updated_label) to updatedValue)
        val lastDuration = snapshot.lastConnectionDurationS
        if (lastDuration != null && lastDuration > 0) {
            add(stringResource(R.string.records_last_connection) to secondsText(lastDuration))
        }
        if (lastClose != null) {
            add(
                stringResource(R.string.records_last_close) to
                    closeText(lastClose.first) + stringResource(R.string.records_list_separator) +
                    timeOf(lastClose.second)
            )
        }
        if (snapshot.disconnectTime.isNotEmpty()) {
            add(stringResource(R.string.records_disconnect_time) to snapshot.disconnectTime)
        }
        add(stringResource(R.string.records_stream) to snapshot.streamId.ifEmpty { "—" })
        add(stringResource(R.string.records_connects) to snapshot.connects.toString())
        val limits = snapshot.connectionsLimitByType
        if (limits.isNotEmpty()) {
            val same = limits.distinctBy { it.value }.size == 1
            add(
                stringResource(R.string.records_connections_limit) to if (same) {
                    limits.first().value.toString()
                } else {
                    limits.joinToString(stringResource(R.string.records_list_separator)) {
                        typeLabel(snapshot, it.type) + " " + it.value
                    }
                }
            )
        }
        // The host-fallback policy the reconnect path is allowed to use. GMS
        // prints it as an enum name; the page names the handful that exist and
        // passes anything else through unchanged rather than guessing at it.
        if (snapshot.fallbackMode.isNotEmpty()) {
            add(
                stringResource(R.string.records_fallback_mode) to
                    fallbackModeText(snapshot.fallbackMode)
            )
        }
        // Shown because it explains a reset the reader would otherwise blame on
        // the network: every counter above belongs to one GMS process.
        if (snapshot.pid > 0) {
            add(stringResource(R.string.records_gms_pid) to snapshot.pid.toString())
        }
    }
}

/** The network block: what GCM sees as active, preferred and available. */
@Composable
internal fun networkConfigRows(snapshot: GcmSnapshot): List<Pair<String, String>> {
    return buildList {
        add(stringResource(R.string.records_network_active) to snapshot.network.active.ifEmpty { "—" })
        add(stringResource(R.string.records_network_preferred) to snapshot.network.preferred.ifEmpty { "—" })
        add(stringResource(R.string.records_network_client) to snapshot.network.inUse.ifEmpty { "—" })
        if (snapshot.network.available.isNotEmpty()) {
            add(
                stringResource(R.string.records_network_available) to
                    snapshot.network.available.joinToString(
                        stringResource(R.string.records_list_separator)
                    )
            )
        }
    }
}

/**
 * The keepalive strategy the snapshot exposes: the adaptive switch per
 * transport, the algorithm it landed on, the next alarm, and — when the dump
 * prints them — the four readings that say whether the link is actually
 * healthy rather than merely up.
 *
 * The adaptive switch is per transport because GMS reports it per transport:
 * cellular and WiFi routinely disagree, and a single folded value (the first
 * line of the block) hid exactly the difference a reader wants.
 */
@Composable
internal fun heartbeatConfigRows(snapshot: GcmSnapshot): List<Pair<String, String>> {
    val separator = stringResource(R.string.records_list_separator)
    return buildList {
        val flags = snapshot.adaptiveHeartbeatByType
        if (flags.isNotEmpty()) {
            val same = flags.distinctBy { it.enabled }.size == 1
            add(
                stringResource(R.string.records_heartbeat_adaptive) to if (same) {
                    stringResource(if (flags.first().enabled) R.string.records_on else R.string.records_off)
                } else {
                    // The on/off words are read before the join: a join lambda
                    // is not a composable context, so `stringResource` cannot be
                    // called inside it.
                    val on = stringResource(R.string.records_on)
                    val off = stringResource(R.string.records_off)
                    flags.joinToString(separator) {
                        typeLabel(snapshot, it.type) + " " + if (it.enabled) on else off
                    }
                }
            )
        }
        snapshot.heartbeat?.let {
            add(
                stringResource(R.string.records_heartbeat_algorithm) to
                    stringResource(
                        R.string.records_heartbeat_value,
                        it.intervalMs,
                        it.phase,
                        it.good,
                        it.bad
                    )
            )
        }
        if (snapshot.heartbeatAlarm.isNotEmpty()) {
            add(
                stringResource(R.string.records_heartbeat_alarm) to
                    if (snapshot.heartbeatAlarmInitialS.isNotEmpty()) {
                        stringResource(
                            R.string.records_heartbeat_alarm_value,
                            snapshot.heartbeatAlarm,
                            snapshot.heartbeatAlarmInitialS
                        )
                    } else {
                        snapshot.heartbeatAlarm
                    }
            )
        }
        // The link-health readings. Each is printed only when it has something
        // to say, so an absent row means "nothing to report", never "all fine".
        if (snapshot.heartbeatAwaitingAck) {
            add(
                stringResource(R.string.records_heartbeat_ack) to
                    stringResource(R.string.records_heartbeat_ack_value)
            )
        }
        if (snapshot.lastPing.isNotEmpty()) {
            add(stringResource(R.string.records_last_ping) to snapshot.lastPing)
        }
        if (snapshot.lastHeartbeatReset.isNotEmpty()) {
            add(
                stringResource(R.string.records_heartbeat_reset) to
                    stringResource(R.string.records_ago, snapshot.lastHeartbeatReset)
            )
        }
        snapshot.seenGoodHeartbeat?.let {
            add(
                stringResource(R.string.records_seen_good_heartbeat) to
                    stringResource(if (it) R.string.records_yes else R.string.records_no)
            )
        }
    }
}

/**
 * The push-side structured state: the two client lists by app name, the
 * high-priority quota, the pending count, and the last delivery's delay split.
 *
 * The queue list is spelled out in full — every app, not a count and a sample.
 * It answers "which apps does GMS think support the queue", and a truncated
 * list answers it for exactly the apps the reader already knew about. The
 * affinity list stays capped: it is a ranking, and the head of a ranking is the
 * whole of what it says.
 *
 * Names, not package ids: the package is an implementation detail a reader has
 * to look up, and the same resolver the event rows use is already here. An app
 * that is no longer installed falls back to its package id, which is the only
 * name it has left.
 */
@Composable
internal fun pushConfigRows(
    snapshot: GcmSnapshot,
    /** Package id to display name, resolved by the caller for both lists. */
    appLabels: Map<String, String>,
    /**
     * App Standby bucket per package, read by the hook side in the same query
     * (see `StandbyQuota`). Empty when it could not be read.
     */
    standbyBuckets: Map<String, Int> = emptyMap(),
    /**
     * Manifest scan versus GMS's own registration list (see `PushHealth`).
     * Null when the comparison could not be made — the rows then stay absent
     * instead of claiming agreement.
     */
    pushDiff: PushHealth.Diff? = null
): List<Pair<String, String>> {
    return buildList {
        val queuedNames = snapshot.queuedPackages.map { appLabels[it] ?: it }
        add(
            stringResource(R.string.records_queued_clients) to
                if (queuedNames.isEmpty()) {
                    snapshot.queuedClients.toString()
                } else {
                    countList(queuedNames)
                }
        )
        // The two lists disagreeing is the finding, so each side gets its own
        // row and an agreeing pair says nothing at all. "Declared, not
        // registered" is the one that costs the user pushes: the app carries
        // the SDK and GMS has no record of it. The reverse is usually residue
        // from an uninstall — worth showing, not worth alarming about.
        pushDiff?.let { diff ->
            // Every name, no cap ([countList], not [countWithNames]): these two
            // rows exist so a reader can act on a specific app, and a list cut
            // off at four hides exactly the apps they have not looked at yet.
            if (diff.declaredOnly.isNotEmpty()) {
                add(
                    stringResource(R.string.records_push_declared_only) to
                        countList(diff.declaredOnly.map { appLabels[it] ?: it })
                )
            }
            if (diff.registeredOnly.isNotEmpty()) {
                add(
                    stringResource(R.string.records_push_registered_only) to
                        countList(diff.registeredOnly.map { appLabels[it] ?: it })
                )
            }
        }
        val affinity = snapshot.affinityScores.map {
            (appLabels[it.packageName] ?: it.packageName) + " " + scoreText(it.score)
        }
        add(
            stringResource(R.string.records_affinity_clients) to
                if (affinity.isEmpty()) {
                    snapshot.affinityClients.toString()
                } else {
                    countWithNames(affinity)
                }
        )
        // The apps GMS will cap today, from its own standby-bucket table. Only
        // the ones that *have* a cap are listed: ACTIVE / WORKING_SET apps are
        // unlimited, and printing "unlimited" for the other ten lines would
        // bury the two that matter. Tightest first — 5/day is the state that
        // makes a push disappear, 20/day is a warning.
        val capped = standbyBuckets.entries
            .filter { StandbyQuota.isLimited(it.value) }
            .sortedBy { StandbyQuota.quotaFor(it.value) }
            .map { (pkg, bucket) ->
                val name = appLabels[pkg] ?: pkg
                name + " " + stringResource(
                    R.string.records_quota_per_day, StandbyQuota.quotaFor(bucket)
                )
            }
        if (capped.isNotEmpty()) {
            // Every capped app, no cap on the list itself: the row exists to
            // name the apps GMS will throttle today, and "…等 N 个" would hide
            // exactly the ones a reader has not thought about yet. Same rule as
            // the client-queue row above ([countList]); only the affinity list
            // stays truncated, because it is a ranking.
            add(stringResource(R.string.records_quota_limited) to countList(capped))
        }
        if (snapshot.highPriorityQuota.isNotEmpty()) {
            add(stringResource(R.string.records_high_priority) to snapshot.highPriorityQuota)
        }
        if (snapshot.pendingMessages >= 0) {
            add(
                stringResource(R.string.records_pending_messages) to
                    if (snapshot.pendingMessages == 0) {
                        stringResource(R.string.records_pending_none)
                    } else {
                        stringResource(R.string.records_pending_count, snapshot.pendingMessages)
                    }
            )
        }
        // One delivery's delay, split the way GMS measures it. This is the only
        // first-hand answer to "why did the push arrive late" — the total alone
        // never says which of the three stages spent the time.
        snapshot.totalDelay?.let {
            add(
                stringResource(R.string.records_delivery_delay) to
                    stringResource(
                        R.string.records_delivery_delay_value,
                        it.totalMs,
                        it.serverToClientMs,
                        it.queueMs,
                        it.broadcastMs
                    )
            )
        }
    }
}

/** The anomaly-side structured state: failed logins and the reconnect policy. */
@Composable
internal fun errorConfigRows(snapshot: GcmSnapshot): List<Pair<String, String>> {
    val separator = stringResource(R.string.records_list_separator)
    return buildList {
        add(stringResource(R.string.records_failed_logins) to snapshot.failedLogins.toString())
        if (snapshot.reconnectAlarm.isNotEmpty()) {
            add(stringResource(R.string.records_reconnect_alarm) to snapshot.reconnectAlarm)
        }
        if (snapshot.globalBackoff.isNotEmpty()) {
            // `PT4.026S` is Duration's own syntax; the row reads it as a time.
            add(stringResource(R.string.records_global_backoff) to durationText(snapshot.globalBackoff))
        }
        if (snapshot.networkBackoffs.isNotEmpty()) {
            // A loop, not `map`: `durationText` reads string resources, and a
            // lambda passed to map/joinToString is not a composable context.
            val parts = mutableListOf<String>()
            for (backoff in snapshot.networkBackoffs) {
                parts += backoff.network + " " + durationText(backoff.duration)
            }
            add(stringResource(R.string.records_network_backoff) to parts.joinToString(separator))
        }
        val within = snapshot.wakelockReadsWithin
        val exceeded = snapshot.wakelockReadsExceeded
        if (within != null && exceeded != null) {
            add(
                stringResource(R.string.records_wakelock_reads) to
                    stringResource(R.string.records_wakelock_reads_value, within, exceeded)
            )
        }
    }
}

/** The window the status page's one-sentence verdict counts closes in. */
private const val VERDICT_WINDOW_MS = 60L * 60 * 1000

/** How many names a status row spells out before it says 等 and stops. */
private const val INLINE_NAMES = 3

/** `Cell` / `WiFi` when the dump names that transport, `type N` when it does not. */
private fun typeLabel(snapshot: GcmSnapshot, type: Int): String =
    snapshot.networkTypeNames[type] ?: "type $type"

/**
 * The `Fallback mode:` enum as the page's own words.
 *
 * GMS prints the enum name — `FALLBACK_NONE` in older builds, lowercased on
 * newer ones — so the lookup folds case. The set is closed and small; a value
 * outside it is shown verbatim, because inventing a translation for an unknown
 * mode would be worse than the raw token.
 */
@Composable
private fun fallbackModeText(mode: String): String = when (mode.uppercase(Locale.ROOT)) {
    "FALLBACK_NONE" -> stringResource(R.string.records_fallback_none)
    "FALLBACK_NONE_DISALLOW_VPN_BYPASS" -> stringResource(R.string.records_fallback_none_vpn)
    "FALLBACK_CELLULAR" -> stringResource(R.string.records_fallback_cellular)
    "FALLBACK_CONSTRAINED" -> stringResource(R.string.records_fallback_constrained)
    "FALLBACK_RESTRICTED_SATELLITE" -> stringResource(R.string.records_fallback_satellite)
    // The sixth and last member of GMS's enum (`Lhzln`), which the table was
    // missing: the seven `FALLBACK_*` this enum can print are exactly the ones
    // below plus this one. Anything else reaching `else` is a token this build
    // has never seen, not a translation gap.
    "FALLBACK_ALTERNATIVE_HOSTPORT" -> stringResource(R.string.records_fallback_hostport)
    "FALLBACK_MODE_UNKNOWN" -> stringResource(R.string.records_fallback_unknown)
    else -> mode
}

@Composable
private fun secondsText(seconds: Int): String = secondsText(seconds, rememberEventText())

/**
 * `java.time.Duration.toString()` — `PT12S`, `PT4.026S`, `PT1M30S` — as the
 * same kind of sentence the rest of the page uses. Text that will not parse is
 * shown raw: GMS's own syntax beats a blank row.
 */
@Composable
private fun durationText(raw: String): String {
    val millis = try {
        java.time.Duration.parse(raw).toMillis()
    } catch (_: Throwable) {
        return raw
    }
    val seconds = millis / 1000.0
    if (seconds >= 60) return secondsText((millis / 1000).toInt())
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
    val text = if (seconds % 1.0 == 0.0) {
        seconds.toInt().toString()
    } else {
        String.format(locale, "%.2f", seconds)
    }
    return stringResource(R.string.records_seconds, text)
}

/** An affinity score, two decimals — the dump's own precision, not more. */
private fun scoreText(score: Double): String =
    String.format(Locale.getDefault(), "%.2f", score)

/**
 * `3 个，a，b，c 等` — a count with the names that make it useful, capped so the
 * row stays a row. For a list whose *tail* is the point (the client queue) use
 * [countList] instead; this one is for rankings, where the head is the answer.
 */
@Composable
private fun countWithNames(names: List<String>): String {
    val separator = stringResource(R.string.records_list_separator)
    val shown = names.take(INLINE_NAMES)
    val head = stringResource(R.string.records_count, names.size) + separator +
        shown.joinToString(separator)
    return if (names.size > shown.size) head + stringResource(R.string.records_more) else head
}

/** `3 个，a，b，c` — every name, no cap: the value wraps instead of truncating. */
@Composable
private fun countList(names: List<String>): String {
    val separator = stringResource(R.string.records_list_separator)
    return stringResource(R.string.records_count, names.size) + separator +
        names.joinToString(separator)
}

/**
 * A close code as the page's own words: the official gloss when the table has
 * one, the bare number when it does not. Same table the event titles read.
 */
@Composable
private fun closeText(code: Int): String {
    val gloss = closeGlossRes(code)
    return if (gloss != null) {
        stringResource(gloss)
    } else {
        stringResource(R.string.records_close_code, code)
    }
}
