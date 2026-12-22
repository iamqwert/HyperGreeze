package io.github.iamqwert.hypergreeze.records

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.iamqwert.hypergreeze.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun eventTitleRes(kind: GcmEvent.EventKind): Int = when (kind) {
    GcmEvent.EventKind.Connected -> R.string.records_event_connected
    GcmEvent.EventKind.Login -> R.string.records_event_login
    GcmEvent.EventKind.Heartbeat -> R.string.records_event_heartbeat
    GcmEvent.EventKind.Network -> R.string.records_event_network
    GcmEvent.EventKind.Reconnect -> R.string.records_event_reconnect
    GcmEvent.EventKind.Close -> R.string.records_event_close
    GcmEvent.EventKind.ServerClose -> R.string.records_event_close
    GcmEvent.EventKind.Doze -> R.string.records_event_doze
    GcmEvent.EventKind.IqStanza -> R.string.records_event_iq_stanza
    GcmEvent.EventKind.MessageReceived -> R.string.records_event_message_received
    GcmEvent.EventKind.MessageAcked -> R.string.records_event_message_acked
    GcmEvent.EventKind.BroadcastCompleted -> R.string.records_event_broadcast_completed
    GcmEvent.EventKind.BroadcastFailed -> R.string.records_event_broadcast_failed
    GcmEvent.EventKind.BroadcastNoResponse -> R.string.records_event_broadcast_no_response
    GcmEvent.EventKind.ProxiedNotification -> R.string.records_event_proxied
    GcmEvent.EventKind.BroadcastCancelled -> R.string.records_event_broadcast_cancelled
    GcmEvent.EventKind.GmsRestart -> R.string.records_event_restart
    GcmEvent.EventKind.SamplingGap -> R.string.records_event_sampling_gap_plain
    GcmEvent.EventKind.Transport -> R.string.records_event_transport
    GcmEvent.EventKind.Other -> R.string.records_event_other
}

/**
 * The close-code title gloss, one resource per official code: the Chinese
 * build reads the project's literal gloss, the English build reads GMS's own
 * `ERR_*` name. Null for codes outside the table — they keep the plain
 * 连接关闭 title. The glosses for 15/17/28/30/35 are literal readings only;
 * their deeper semantics are unverified (noted for the record).
 */
internal fun closeGlossRes(code: Int): Int? = when (code) {
    1 -> R.string.records_close_gloss_1
    3 -> R.string.records_close_gloss_3
    4 -> R.string.records_close_gloss_4
    6 -> R.string.records_close_gloss_6
    10 -> R.string.records_close_gloss_10
    11 -> R.string.records_close_gloss_11
    14 -> R.string.records_close_gloss_14
    15 -> R.string.records_close_gloss_15
    16 -> R.string.records_close_gloss_16
    17 -> R.string.records_close_gloss_17
    18 -> R.string.records_close_gloss_18
    19 -> R.string.records_close_gloss_19
    20 -> R.string.records_close_gloss_20
    21 -> R.string.records_close_gloss_21
    22 -> R.string.records_close_gloss_22
    23 -> R.string.records_close_gloss_23
    24 -> R.string.records_close_gloss_24
    25 -> R.string.records_close_gloss_25
    26 -> R.string.records_close_gloss_26
    27 -> R.string.records_close_gloss_27
    28 -> R.string.records_close_gloss_28
    29 -> R.string.records_close_gloss_29
    30 -> R.string.records_close_gloss_30
    31 -> R.string.records_close_gloss_31
    32 -> R.string.records_close_gloss_32
    33 -> R.string.records_close_gloss_33
    34 -> R.string.records_close_gloss_34
    35 -> R.string.records_close_gloss_35
    36 -> R.string.records_close_gloss_36
    else -> null
}

/** The push chain's stage qualifier, or null when [kind] is not a push event. */
internal fun pushStageLabelRes(kind: GcmEvent.EventKind): Int? = when (kind) {
    GcmEvent.EventKind.MessageReceived -> R.string.records_push_stage_received
    GcmEvent.EventKind.MessageAcked -> R.string.records_push_stage_acked
    GcmEvent.EventKind.BroadcastCompleted -> R.string.records_push_stage_completed
    GcmEvent.EventKind.BroadcastFailed -> R.string.records_push_stage_failed
    GcmEvent.EventKind.BroadcastNoResponse -> R.string.records_push_stage_no_response
    GcmEvent.EventKind.ProxiedNotification -> R.string.records_push_stage_proxied
    GcmEvent.EventKind.BroadcastCancelled -> R.string.records_push_stage_cancelled
    else -> null
}

/**
 * The row's whole visible content: one fully-Chinese title line that folds in
 * the payload a first read needs — heartbeat and login intervals, alarm and
 * reconnect delays, the backoff duration, a failed attempt's Chinese gloss,
 * handover targets and both networks of a takeover. Everything else (raw
 * codes, host names, message ids) stays in the tap-to-expand raw line — the
 * detail second line is gone by design. The mapping mirrors
 * [GcmDumpParser.classify]'s prefix dispatch; an unrecognised raw shape falls
 * back to the plain kind label (fail-open, like the parser), its text one
 * tap away.
 *
 * Folding style: one Chinese sentence, payload attached after a comma —
 * `收到服务端心跳，间隔 230000 ms`, `被新连接顶替，连接关闭`. No `·`
 * separators and no brackets anywhere: a second clause is always a comma
 * clause, and a value that cannot fold this way stays in the raw line.
 * English build reads the same folding with English base titles.
 */

/**
 * The two lookups a title needs, as an interface instead of the Compose
 * runtime.
 *
 * Titles are the part of this page that keeps being wrong (`GcmNetwork{…}`
 * reaching the screen, a bare `Cell` standing in for a handover), and until
 * now the only way to check one was to install a build and read a screenshot.
 * Making the lookup a parameter is what lets a JVM test call [eventTitle] and
 * assert which resource carried which argument. Production supplies it from
 * [rememberEventText]; tests supply their own table.
 */
internal interface EventText {
    fun get(id: Int): String
    fun format(id: Int, vararg args: Any): String
}

/**
 * The production [EventText]: the app's resources, re-resolved when the
 * configuration changes (locale, font scale), exactly like `stringResource`.
 */
@Composable
internal fun rememberEventText(): EventText {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    return remember(resources, configuration) {
        object : EventText {
            override fun get(id: Int): String = resources.getString(id)
            override fun format(id: Int, vararg args: Any): String =
                resources.getString(id, *args)
        }
    }
}

internal fun eventTitle(
    event: GcmEvent,
    kind: GcmEvent.EventKind,
    uptimeSeconds: Long? = null,
    strings: EventText
): String {
    // These two locals are the seam. They shadow the Compose functions of the
    // same name on purpose: the body below is the one that shipped, unchanged,
    // so a refactor cannot quietly pick the wrong resource id along the way.
    fun stringResource(id: Int): String = strings.get(id)
    fun stringResource(id: Int, vararg args: Any): String = strings.format(id, *args)
    return when (kind) {
    GcmEvent.EventKind.Doze -> when {
        event.text.startsWith("Client Entering doze") ->
            stringResource(R.string.records_doze_entering)
        event.text.startsWith("Client Exiting doze") ->
            stringResource(R.string.records_doze_exiting)
        event.text.startsWith("Sending enter doze bit") ->
            stringResource(R.string.records_doze_bit_enter)
        event.text == "Force release of GOOGLE_C2DM lock" ->
            stringResource(R.string.records_doze_lock_release)
        event.text.startsWith("Force releasing GOOGLE_C2DM lock") -> {
            val delay = GcmDumpParser.parseLockReleaseDelay(event.text)
            if (delay != null) {
                stringResource(R.string.records_doze_lock_release_after, delay)
            } else {
                stringResource(R.string.records_doze_lock_release)
            }
        }
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Network -> {
        val target = GcmDumpParser.parseNetworkTarget(event.text)
        // Both network lines of one change are bound at parse time: a handover
        // line's own `was`, or the sibling line of a callback — so the row
        // never has to re-read the text to answer "came from where".
        val previous = event.previousNetwork
        val change = GcmDumpParser.classifyNetworkChange(target, previous)
        // A network that went away and a network that lost its link are the
        // same news to the reader; GMS just prints them on different lines.
        val down = GcmDumpParser.isNetworkGone(event.text) ||
            change == GcmDumpParser.NetworkChange.Dropped
        when {
            event.text.startsWith("Active network is now cellular, but already") ->
                stringResource(R.string.records_event_network_cellular_fallback)
            target == null -> stringResource(eventTitleRes(kind))
            // The identity leads: `Cell 100 网络已断开` says WHICH network in
            // one glance, and repeated rows still read as separate networks.
            down -> stringResource(
                R.string.records_event_network_dropped,
                networkName(target)
            )
            change == GcmDumpParser.NetworkChange.Restored -> stringResource(
                R.string.records_event_network_restored,
                networkName(target)
            )
            // Two networks of one transport are told apart by the netId alone:
            // `Cell 网络已从 100 切换到 107` says "the mobile data moved to
            // another network" in the shortest form that stays true — dropping
            // the numbers would read as no change at all.
            change == GcmDumpParser.NetworkChange.Handover &&
                previous != null &&
                previous.transport == target.transport &&
                previous.netId != null && target.netId != null ->
                stringResource(
                    R.string.records_event_network_switched_same,
                    target.transport,
                    previous.netId,
                    target.netId
                ) + downSuffix(target, strings)
            change == GcmDumpParser.NetworkChange.Handover && previous != null ->
                stringResource(
                    R.string.records_event_network_switched,
                    networkName(previous),
                    networkName(target)
                ) + downSuffix(target, strings)
            // A shape that names only one end (`onGcmNetworkChanged`, or a
            // handover with no paired sibling) has nothing to compare with —
            // the row states where the client is and stops there.
            event.text.startsWith("Active network is now ") && !target.isDown ->
                stringResource(R.string.records_event_network_now, networkName(target))
            else -> stringResource(
                R.string.records_event_network_switched_to,
                networkName(target)
            ) + downSuffix(target, strings)
        }
    }
    GcmEvent.EventKind.Heartbeat -> when {
        // Routine keepalive traffic carries its conclusion only. The
        // negotiated interval is a link parameter, not something a reader can
        // act on — it stays in the raw line, one tap away.
        event.text.startsWith("Received Server HB") ->
            stringResource(R.string.records_hb_server_received)
        event.text.startsWith("Sent Server HB Ack") ->
            stringResource(R.string.records_hb_server_ack)
        event.text.startsWith("Sent Client HB") ->
            stringResource(R.string.records_hb_client_sent)
        event.text.startsWith("Received Client HB Ack") ->
            stringResource(R.string.records_hb_client_ack)
        // This line is the watchdog *firing*, not the alarm being armed: the
        // number is `now - scheduled trigger time`, i.e. how far off schedule
        // the delivery was. Positive means the system delayed it (doze
        // batching), negative means it woke before its deadline.
        event.text.startsWith("Heartbeat alarm delay") -> {
            val base = stringResource(R.string.records_hb_alarm_fired)
            when (val skew = GcmDumpParser.parseHeartbeatAlarmDelay(event.text)) {
                null -> base
                else -> if (skew >= 0) {
                    base + stringResource(R.string.records_hb_alarm_late_by, skew)
                } else {
                    base + stringResource(R.string.records_hb_alarm_early_by, -skew)
                }
            }
        }
        event.text.startsWith("Heartbeat alarm fired early") ->
            stringResource(R.string.records_hb_alarm_early)
        event.text.startsWith("Alarm ") -> {
            val late = GcmDumpParser.parseAlarmLate(event.text)
            if (late != null) {
                stringResource(R.string.records_hb_alarm_late, late)
            } else {
                stringResource(eventTitleRes(kind))
            }
        }
        event.text.startsWith("Heartbeat timeout, GCM connection reset") ->
            stringResource(R.string.records_hb_timeout)
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Close -> {
        // Every code in GMS's official table gets a title qualifier — the
        // Chinese build reads the project gloss, the English build reads the
        // official `ERR_*` name itself. A code outside the table reads
        // 未知关闭原因; a raw shape that parses to no code at all keeps the
        // plain title.
        val code = GcmDumpParser.parseClose(event.text)?.code
        val glossRes = code?.let(::closeGlossRes)
        // An orderly ending (FIN, manual, replaced) is a whole sentence on its
        // own — appending 连接关闭 to 连接正常结束 only repeats itself. Every
        // other code keeps the outcome clause.
        val orderly = code != null && EventTaxonomy.severity(event, kind) == EventSeverity.Normal
        // How old the connection was when it ended. The reason alone cannot
        // tell a flapping link from a session that lived for an hour; the two
        // share close codes. Absent for a close whose `Connected` start has
        // rolled out of the archive — the row then says nothing rather than
        // guessing.
        val age = uptimeSeconds?.takeIf { it > 0 }?.let { secondsText(it.toInt(), strings) }
        val ageClause = if (age != null) {
            stringResource(R.string.records_close_uptime, age)
        } else {
            ""
        }
        val base = when {
            glossRes != null && orderly -> stringResource(glossRes)
            glossRes != null ->
                stringResource(R.string.records_close_with, stringResource(glossRes))
            code != null ->
                stringResource(
                    R.string.records_close_with,
                    stringResource(R.string.records_close_gloss_unknown)
                )
            else -> stringResource(R.string.records_event_close)
        }
        base + ageClause
    }
    GcmEvent.EventKind.ServerClose -> when {
        event.text == "Received Close" -> stringResource(R.string.records_server_close_received)
        event.text == "Disconnected" -> stringResource(R.string.records_event_disconnected)
        event.text.startsWith("Disconnect since no networks") ->
            stringResource(R.string.records_disconnect_no_network)
        event.text.startsWith("Disconnect since GCM is no longer enabled") ->
            stringResource(R.string.records_disconnect_disabled)
        event.text == "Sent Close" -> stringResource(R.string.records_server_close_sent)
        event.text.startsWith("Closing because of a remote restart") ->
            stringResource(R.string.records_close_remote_restart)
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Reconnect -> when {
        // The failed attempt's Chinese gloss (same table as the close titles)
        // rides the title; a code outside the table keeps the plain phrase.
        event.text.startsWith("Failed connection err") -> {
            val gloss = GcmDumpParser.parseFailedConnectionCode(event.text)
                ?.let(::closeGlossRes)
            if (gloss != null) {
                stringResource(R.string.records_event_failed_connection_with,
                    stringResource(gloss))
            } else {
                stringResource(R.string.records_event_failed_connection)
            }
        }
        event.text.startsWith("Failed to connect to") ->
            stringResource(R.string.records_event_host_fallback)
        event.text.startsWith("Skipping connect attempt since the network is suspended") ->
            stringResource(R.string.records_event_connect_skipped_suspended)
        event.text.startsWith("Skipping connect attempt since there is no active network") ->
            stringResource(R.string.records_event_connect_skipped_no_network)
        event.text.startsWith("No addresses for host") ->
            stringResource(R.string.records_event_no_addresses)
        event.text.startsWith("Starting parallel") -> {
            val pair = GcmDumpParser.parseParallelSwitch(event.text)
            if (pair != null) {
                stringResource(
                    R.string.records_event_parallel_with, pair.first, pair.second
                )
            } else {
                stringResource(R.string.records_event_parallel_takeover)
            }
        }
        event.text.startsWith("Connecting using") -> {
            val target = GcmDumpParser.parseConnectingUsing(event.text)
            when {
                target == null -> stringResource(eventTitleRes(kind))
                GcmDumpParser.parseConnectingFallbackPort(event.text) ->
                    stringResource(R.string.records_event_connecting_fallback, target)
                else -> stringResource(R.string.records_event_connecting, target)
            }
        }
        event.text.startsWith("Global backoff") -> {
            val duration = GcmDumpParser.parseGlobalBackoff(event.text)
            if (duration != null) {
                stringResource(R.string.records_global_backoff_event) +
                    stringResource(R.string.records_join_raw, duration)
            } else {
                stringResource(R.string.records_global_backoff_event)
            }
        }
        event.text.startsWith("Reconnect alarm") -> {
            val base = stringResource(R.string.records_event_reconnect_alarm_scheduled)
            when (val delay = GcmDumpParser.parseReconnectAlarmDelay(event.text)) {
                null -> base
                else -> if (delay >= 0) {
                    base + stringResource(R.string.records_reconnect_delay, delay)
                } else {
                    base + stringResource(R.string.records_delay_overdue, -delay)
                }
            }
        }
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.IqStanza -> when {
        event.text.startsWith("Sent IqStanza") ->
            stringResource(R.string.records_iq_stanza_sent)
        event.text.startsWith("Received IqStanza") ->
            stringResource(R.string.records_iq_stanza_received)
        // `Sent <stanza>` for a stanza this build does not name: the token
        // stays in the raw line rather than becoming English noise in a title.
        event.text.startsWith("Sent ") ->
            stringResource(R.string.records_iq_stanza_sent_untyped)
        else -> stringResource(eventTitleRes(kind))
    }
    GcmEvent.EventKind.Login -> when {
        event.text.startsWith("Sent LoginRequest") ->
            stringResource(R.string.records_event_login)
        event.text.startsWith("Login failed on server") ->
            stringResource(R.string.records_login_failed_server)
        event.text.startsWith("Missing Android ID or token") ->
            stringResource(R.string.records_login_missing_credentials)
        event.text.startsWith("Invalid appId") ->
            stringResource(R.string.records_login_invalid_app_id)
        event.text.startsWith("Got new GCM ID/token") ->
            stringResource(R.string.records_login_new_token)
        event.text.startsWith("Sending IID SYNC") ->
            stringResource(R.string.records_login_iid_sync)
        event.text.startsWith("Sending IID ") ->
            stringResource(R.string.records_login_iid_broadcast)
        event.text.startsWith("Received message before LoginResponse") ->
            stringResource(R.string.records_login_message_before_response)
        // `Login error <code> <detail>`: the two payloads stay in the raw line.
        else -> stringResource(R.string.records_event_login_failed)
    }

    // Writer-thread and read faults: GMS logged them on the event ring, so the
    // page must name them instead of filing them under 其他.
    GcmEvent.EventKind.Transport -> when {
        event.text.startsWith("IOException in writerThread") ->
            stringResource(R.string.records_transport_writer_io)
        event.text.startsWith("IOException while handling message") ->
            stringResource(R.string.records_transport_handle_io)
        event.text.startsWith("Unexpected error in writerThread") ->
            stringResource(R.string.records_transport_write_error)
        event.text.startsWith("Read took too long") -> {
            val detail = GcmDumpParser.parseReadTooLong(event.text)
            if (detail != null) {
                stringResource(R.string.records_transport_read_slow, detail.first, detail.second)
            } else {
                stringResource(eventTitleRes(kind))
            }
        }
        else -> stringResource(eventTitleRes(kind))
    }
    // The store's overflow/restart marker. The marker's own timestamp is the
    // end of the gap and `SamplingGap Ns` carries its length, so both clock
    // bounds are recoverable; "missing from A to B (about X)" is the reading.
    GcmEvent.EventKind.SamplingGap -> {
        val seconds = GcmDumpParser.parseSamplingGapSeconds(event.text)
        val start = if (seconds != null && seconds > 0) {
            event.ts - seconds * 1000L
        } else {
            0L
        }
        if (seconds != null && seconds > 0 && start > 0) {
            stringResource(
                R.string.records_event_sampling_gap,
                timeOf(start),
                timeOf(event.ts),
                secondsText(seconds.toInt(), strings)
            )
        } else {
            stringResource(R.string.records_event_sampling_gap_plain)
        }
    }
    else -> stringResource(eventTitleRes(kind))
    }
}

/** `，但已断开` for a title that landed on a network the dump marks as gone. */
private fun downSuffix(ref: GcmDumpParser.NetworkRef, strings: EventText): String =
    if (ref.isDown) strings.get(R.string.records_network_down_suffix) else ""

/**
 * A network as a row writes it: transport and netId (`Cell 103`) — the pair
 * the dump's `GcmNetwork{…}` object carries.
 *
 * The netId is not decoration. Without it every handover between two networks
 * of the same transport renders as `切换为 Cell，原为 Cell`, which says nothing
 * at all — while "mobile data came back on a different network" and "the same
 * network object came back" are two very different stories (the netId is
 * monotonic within a boot and never reused, so a new number means a new
 * network object: a cell-tower handover while riding a train). See
 * FCM_HOOK_TECH_DOC.md §5.7.2 on `GcmNetwork{N …}`.
 *
 * The dump's `DISCONNECTED` tail is not part of the name: the row's verb says
 * it (`… 网络已断开`), so repeating it in brackets only lengthened the title.
 * A space, not `·`: one glyph of punctuation per row is a glyph not spent on
 * the numbers.
 */
private fun networkName(ref: GcmDumpParser.NetworkRef): String =
    if (ref.netId == null) ref.transport else ref.transport + " " + ref.netId

/** The package an event names, for the app-label cache; null when it names none. */
internal fun eventPackage(event: GcmEvent): String? =
    GcmDumpParser.parseMessageReceived(event.text)?.packageName
        ?: GcmDumpParser.parseMessageAcked(event.text)?.packageName
        ?: GcmDumpParser.parseBroadcastCompleted(event.text)?.packageName
        ?: GcmDumpParser.parseProxiedTarget(event.text)
        ?: GcmDumpParser.parseCancelledTarget(event.text)
        ?: GcmDumpParser.parseBroadcastTarget(event.text)

/** One day's run of events, newest first within the day. */
internal class EventDay(
    val year: Int,
    val dayOfYear: Int,
    val firstTs: Long
) {
    val events = ArrayList<GcmEvent>()
}

/**
 * Events arrive newest first, so a single pass is enough: a new day starts
 * whenever the calendar day changes. [EventDay.firstTs] supplies the header's
 * date.
 */
internal fun groupByDay(events: List<GcmEvent>): List<EventDay> {
    val days = ArrayList<EventDay>()
    var current: EventDay? = null
    for (event in events) {
        val calendar = Calendar.getInstance().apply { timeInMillis = event.ts }
        val year = calendar.get(Calendar.YEAR)
        val dayOfYear = calendar.get(Calendar.DAY_OF_YEAR)
        val day = current
        if (day == null || day.year != year || day.dayOfYear != dayOfYear) {
            val created = EventDay(year, dayOfYear, event.ts)
            created.events.add(event)
            days += created
            current = created
        } else {
            day.events.add(event)
        }
    }
    return days
}

/** 「今天」/「昨天」by calendar day, `MM-dd` otherwise. */
internal fun dayLabel(ts: Long, today: String, yesterday: String): String {
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val now = Calendar.getInstance()
    if (sameDay(now, then)) return today
    val previous = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(previous, then)) return yesterday
    return SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(ts))
}

private fun sameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

/** `HH:mm:ss`, today or not — the day header carries the date and the raw
 * line a tap reveals carries the milliseconds. */
internal fun timeShort(ts: Long): String {
    if (ts == 0L) return "—"
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ts))
}


/** `HH:mm:ss` today, `MM-dd HH:mm:ss` otherwise. */
internal fun timeOf(ts: Long): String {
    if (ts == 0L) return "—"
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "HH:mm:ss" else "MM-dd HH:mm:ss"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(ts))
}

/** A whole number of seconds as a duration a row can read. */
internal fun secondsText(seconds: Int, strings: EventText): String {
    val minutes = seconds / 60
    return when {
        minutes < 1 -> strings.format(R.string.records_seconds, seconds.toString())
        minutes < 60 -> strings.format(R.string.records_minutes, minutes, seconds % 60)
        else -> strings.format(R.string.records_hours, minutes / 60, minutes % 60)
    }
}

/**
 * The clauses a push row adds after its stage word, in reading order:
 * `，到达后 2.3 秒`, `，耗时 322 ms`, `，错误码 3`, `，高优先级`. Each part is
 * only there when the data carries it, so an absence never reads as a value.
 *
 * `到达后` is the end-to-end half — see [EventTaxonomy.pushArrivals]; the
 * broadcast's own `time=` only ever covered its last hop, which left "the push
 * took 8 seconds" with no number attached to the 8 seconds.
 */
internal fun pushStageSuffix(
    event: GcmEvent,
    kind: GcmEvent.EventKind,
    arrivalMs: Long?,
    strings: EventText
): String {
    val duration = if (kind == GcmEvent.EventKind.BroadcastCompleted) {
        GcmDumpParser.parseBroadcastCompleted(event.text)
    } else {
        null
    }
    val errorCode = if (kind == GcmEvent.EventKind.BroadcastFailed) {
        GcmDumpParser.parseBroadcastErrorCode(event.text)
    } else {
        null
    }
    val priority = if (pushStageLabelRes(kind) != null) {
        GcmDumpParser.parseBroadcastPriority(event.text)
    } else {
        null
    }
    return buildString {
        // The two measurements overlap: 到达后 starts at GMS's own `Received`,
        // so the broadcast's `time=` is only the last hop of it. Printing both
        // pushed the priority clause — the part a 完成 row is read for — off
        // the end of an 11 sp line (`普通优先级` became `普通…`), so the
        // superset wins and `耗时` appears only when the arrival is unknown,
        // e.g. a 完成 row whose `Received` has rolled out of the archive.
        val arrival = arrivalMs?.takeIf { it >= 0 }
        if (arrival != null) {
            append(arrivalClause(arrival, strings))
        }
        if (duration != null && arrival == null) {
            append(strings.format(R.string.records_push_duration, duration.durationMs))
        }
        if (errorCode != null) {
            append(strings.format(R.string.records_push_error_code, errorCode))
        }
        if (priority != null) {
            append(strings.get(priorityClauseRes(priority)))
        }
    }
}

/**
 * `，到达后 840 ms` under a second, `，到达后 2.3 秒` above it.
 *
 * Tenths come from integer arithmetic (`ms / 100`) rather than a decimal
 * format: `%.1f` would print `2,3` under a comma-decimal locale, and every
 * other number on this page is a plain integer.
 */
private fun arrivalClause(arrivalMs: Long, strings: EventText): String {
    if (arrivalMs < 1000) {
        return strings.format(R.string.records_push_arrival_ms, arrivalMs)
    }
    val tenths = arrivalMs / 100
    return strings.format(
        R.string.records_push_arrival_s,
        tenths / 10,
        tenths % 10
    )
}

@Composable
internal fun pushStageSuffix(event: GcmEvent, kind: GcmEvent.EventKind, arrivalMs: Long?): String =
    pushStageSuffix(event, kind, arrivalMs, rememberEventText())

/** `priority=HIGH` → the clause GMS's own wording maps onto; unknown stays off. */
private fun priorityClauseRes(priority: String): Int = when (priority) {
    "HIGH" -> R.string.records_push_priority_high
    "NORMAL" -> R.string.records_push_priority_normal
    else -> R.string.records_push_priority_other
}
