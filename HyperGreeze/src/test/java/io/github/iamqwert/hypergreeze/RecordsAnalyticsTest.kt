package io.github.iamqwert.hypergreeze

import io.github.iamqwert.hypergreeze.records.FeedFilter
import io.github.iamqwert.hypergreeze.records.FeedItem
import io.github.iamqwert.hypergreeze.records.GcmEvent
import io.github.iamqwert.hypergreeze.records.GcmSnapshot
import io.github.iamqwert.hypergreeze.records.GuardStatsSnapshot
import io.github.iamqwert.hypergreeze.records.LinkHealthLevel
import io.github.iamqwert.hypergreeze.records.NetworkStatus
import io.github.iamqwert.hypergreeze.records.PulseStatus
import io.github.iamqwert.hypergreeze.records.RecordsAnalytics
import io.github.iamqwert.hypergreeze.records.RecordsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsAnalyticsTest {

    @Test
    fun guardStatsEncodeDecodeRoundTrip() {
        val original = GuardStatsSnapshot(
            freezeExempts = 14L,
            broadcastGuards = 29L,
            alarmGuards = 7L,
            sleepWakelockGuards = 3L,
            sinceMs = 1_700_000_000_000L
        )
        val encoded = original.encode()
        val decoded = GuardStatsSnapshot.decode(encoded)
        assertEquals(original, decoded)
        assertEquals(53L, decoded?.total)
    }

    @Test
    fun guardStatsDecodeRejectsInvalidPayload() {
        assertNull(GuardStatsSnapshot.decode(null))
        assertNull(GuardStatsSnapshot.decode(""))
        assertNull(GuardStatsSnapshot.decode("v2;f=1"))
    }

    @Test
    fun evaluateLinkHealthDistinguishesHealthyAndFlaky() {
        val now = 1_700_000_000_000L
        val connectedSnap = sampleSnapshot(connected = true)
        val healthyArchive = RecordsStore.Archive(
            snapshot = connectedSnap,
            fetchedAt = now,
            events = listOf(
                GcmEvent(now - 60_000L, 106, GcmEvent.EventKind.Connected, "Connected")
            )
        )
        val healthy = RecordsAnalytics.evaluateLinkHealth(healthyArchive, now)
        assertEquals(LinkHealthLevel.Healthy, healthy.level)
        assertEquals(0, healthy.recentCloses)

        val flakyArchive = RecordsStore.Archive(
            snapshot = connectedSnap,
            fetchedAt = now,
            events = listOf(
                GcmEvent(now - 120_000L, 106, GcmEvent.EventKind.Close, "Close err:6 time:300")
            )
        )
        val flaky = RecordsAnalytics.evaluateLinkHealth(flakyArchive, now)
        assertEquals(LinkHealthLevel.Flaky, flaky.level)
        assertEquals(1, flaky.recentCloses)
        assertEquals(6, flaky.primaryCloseCode)
    }

    @Test
    fun build24hPulseMapsBucketsAndLiveFallback() {
        val now = 1_700_000_000_000L
        val archive = RecordsStore.Archive(
            snapshot = sampleSnapshot(connected = true),
            fetchedAt = now,
            events = listOf(
                GcmEvent(now - 3 * 3_600_000L, 106, GcmEvent.EventKind.Close, "Close err:6 time:100"),
                GcmEvent(now - 6 * 3_600_000L, 106, GcmEvent.EventKind.Connected, "Connected")
            )
        )
        val slots = RecordsAnalytics.build24hPulse(archive, now, slotCount = 24)
        assertEquals(24, slots.size)
        assertEquals(PulseStatus.Healthy, slots.last().status)
        assertTrue(slots.any { it.status == PulseStatus.Error })
    }

    @Test
    fun buildCuratedFeedFiltersHeartbeatsAndBundlesPushStages() {
        val now = 1_700_000_000_000L
        val events = listOf(
            GcmEvent(
                now - 1_000L, 106, GcmEvent.EventKind.BroadcastCompleted,
                "Successful broadcast to com.example.chat (id=0:m1 time=120ms priority=HIGH)"
            ),
            GcmEvent(now - 1_200L, 106, GcmEvent.EventKind.MessageAcked, "Acked com.example.chat:0 0:m1"),
            GcmEvent(now - 1_300L, 106, GcmEvent.EventKind.MessageReceived, "Received com.example.chat 0:m1"),
            GcmEvent(now - 5_000L, 106, GcmEvent.EventKind.Heartbeat, "Sent Client HB; interval sent: 600000"),
            GcmEvent(now - 6_000L, 106, GcmEvent.EventKind.Heartbeat, "Received Client HB Ack, interval received: 600000")
        )
        val feed = RecordsAnalytics.buildCuratedFeed(events, FeedFilter.Curated, limit = 10)
        assertEquals(1, feed.size)
        val item = feed.first() as? FeedItem.PushBundle
        assertNotNull(item)
        assertEquals("com.example.chat", item?.packageName)
        assertEquals(GcmEvent.EventKind.BroadcastCompleted, item?.primaryKind)
    }

    @Test
    fun buildCuratedFeedCollapsesReconnectBursts() {
        val now = 1_700_000_000_000L
        val events = listOf(
            GcmEvent(now - 1_000L, 107, GcmEvent.EventKind.Connected, "Connected"),
            GcmEvent(now - 2_000L, 107, GcmEvent.EventKind.Reconnect, "Connecting using Cell 107"),
            GcmEvent(now - 3_000L, 106, GcmEvent.EventKind.Network, "Active network switched to Cell 107, was WiFi 106"),
            GcmEvent(now - 4_000L, 106, GcmEvent.EventKind.Close, "Close err:27 time:900")
        )
        val feed = RecordsAnalytics.buildCuratedFeed(events, FeedFilter.Curated, limit = 10)
        assertEquals(1, feed.size)
        val burst = feed.first() as? FeedItem.ReconnectBurst
        assertNotNull(burst)
        assertEquals(4, burst?.count)
        assertTrue(burst?.recovered == true)
    }

    private fun sampleSnapshot(connected: Boolean): GcmSnapshot = GcmSnapshot(
        pid = 4812,
        connected = connected,
        endpoint = "mtalk.google.com:5228",
        streamId = "12",
        connects = 3,
        failedLogins = 0,
        connectTime = "2h 15m",
        heartbeatAlarm = "12:30:00",
        heartbeatAlarmInitialS = "600",
        heartbeat = null,
        reconnectAlarm = "",
        globalBackoff = "",
        network = NetworkStatus(
            active = "WiFi 106",
            preferred = "WiFi 106",
            inUse = "WiFi 106",
            available = listOf("WiFi 106")
        ),
        queuedClients = 2,
        affinityClients = 2,
        highPriorityQuota = "",
        pendingMessages = 0
    )
}
