package io.github.iamqwert.hypergreeze.records

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RecordsStoreTest {

    private lateinit var dir: Path
    private lateinit var file: java.io.File

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("records-store-test")
        file = dir.resolve("records.json").toFile()
    }

    @After
    fun tearDown() {
        dir.toFile().deleteRecursively()
    }

    private fun snapshot(pid: Int): GcmSnapshot = GcmSnapshot(
        pid = pid,
        connected = true,
        endpoint = "mtalk.google.com:5228",
        streamId = "1/1",
        connects = 1,
        failedLogins = 0,
        connectTime = "00:00",
        heartbeatAlarm = "",
        heartbeatAlarmInitialS = "",
        heartbeat = null,
        reconnectAlarm = "",
        globalBackoff = "",
        network = NetworkStatus("WiFi 1", "WiFi 1", "WiFi 1", listOf("WiFi 1")),
        queuedClients = 0,
        affinityClients = 0,
        highPriorityQuota = "",
        pendingMessages = 0
    )

    private fun event(ts: Long, text: String, net: Int = 1): GcmEvent =
        GcmEvent(ts, net, GcmEvent.EventKind.Other, text)

    private fun dump(pid: Int, vararg events: GcmEvent): GcmDump =
        GcmDump(snapshot(pid), events.toList())

    @Test
    fun captureDedupesByCursorAndOrdersNewestFirst() {
        val first = RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(1_000, "a")),
            maxRows = 100,
            now = 10_000
        )
        assertEquals(listOf("a"), first.archive.events.map { it.text })

        val second = RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(1_000, "a"), event(2_000, "b")),
            maxRows = 100,
            now = 10_000
        )
        assertEquals(2, second.archive.events.size)
        assertEquals(listOf("b", "a"), second.archive.events.map { it.text })
        assertFalse(second.gmsRestarted)
    }

    @Test
    fun pidChangeInsertsRestartMarker() {
        RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(1_000, "a")),
            maxRows = 100,
            now = 10_000
        )
        val second = RecordsStore.captureTo(
            file = file,
            dump = dump(2, event(2_000, "c")),
            maxRows = 100,
            now = 10_000
        )
        assertTrue(second.gmsRestarted)
        assertEquals(GcmEvent.EventKind.GmsRestart, second.archive.events.first().kind)
        assertEquals(2, second.archive.events.count { it.kind == GcmEvent.EventKind.Other })
        assertEquals(
            listOf("c", "a"),
            second.archive.events.filter { it.kind == GcmEvent.EventKind.Other }.map { it.text }
        )
    }

    @Test
    fun restartInsertsGapMarkerCoveringUnobservedWindow() {
        RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(1_000, "a")),
            maxRows = 100,
            now = 2_000
        )
        val second = RecordsStore.captureTo(
            file = file,
            dump = dump(2, event(9_000, "c")),
            maxRows = 100,
            now = 20_000
        )
        val gap = second.archive.events.firstOrNull { it.kind == GcmEvent.EventKind.SamplingGap }
        assertTrue("expected a SamplingGap marker on restart", gap != null)
        // The new ring's oldest line is where captured history resumes.
        assertEquals(9_000L, gap?.ts)
        assertEquals("SamplingGap 7s", gap?.text)
    }

    @Test
    fun restartWithEmptyRingEndsGapAtCaptureTime() {
        RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(1_000, "a")),
            maxRows = 100,
            now = 2_000
        )
        val second = RecordsStore.captureTo(
            file = file,
            dump = dump(2),
            maxRows = 100,
            now = 20_000
        )
        val gap = second.archive.events.firstOrNull { it.kind == GcmEvent.EventKind.SamplingGap }
        assertTrue("expected a SamplingGap marker on restart", gap != null)
        assertEquals(20_000L, gap?.ts)
        assertEquals("SamplingGap 18s", gap?.text)
    }

    @Test
    fun overflowInsertsSamplingGapMarker() {
        RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(1_000, "a")),
            maxRows = 100,
            now = 2_000
        )
        val second = RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(5_000, "b"), event(6_000, "c")),
            maxRows = 100,
            now = 7_000
        )
        val gap = second.archive.events.firstOrNull { it.kind == GcmEvent.EventKind.SamplingGap }
        assertTrue("expected a SamplingGap marker", gap != null)
        assertEquals("SamplingGap 4s", gap?.text)
        assertEquals(listOf("c", "b", "a"), second.archive.events
            .filter { it.kind == GcmEvent.EventKind.Other }
            .map { it.text })
    }

    @Test
    fun trimRetainsOnlyRecentRowsAndHonorsMaxRows() {
        val now = 100_000_000L
        val capture = RecordsStore.captureTo(
            file = file,
            dump = dump(
                1,
                event(now - RecordsStore.RETENTION_MS - 1, "expired"),
                event(now - 3_000, "oldest-kept"),
                event(now - 2_000, "middle"),
                event(now - 1_000, "newest")
            ),
            maxRows = 2,
            now = now
        )
        assertEquals(listOf("newest", "middle"), capture.archive.events.map { it.text })
    }

    @Test
    fun corruptArchiveRecoversAsEmptyAndCanBeRewritten() {
        file.writeText("{ definitely not json")
        val loaded = RecordsStore.loadFrom(file)
        assertNull(loaded.snapshot)
        assertTrue(loaded.events.isEmpty())

        val captured = RecordsStore.captureTo(
            file = file,
            dump = dump(1, event(1_000, "recovered")),
            maxRows = 10,
            now = 10_000
        )
        assertEquals(listOf("recovered"), captured.archive.events.map { it.text })
        assertEquals(1, RecordsStore.loadFrom(file).snapshot?.pid)
    }

    @Test
    fun roundTripKeepsHookSummaryBucketsAndPreviousNetwork() {
        val previous = GcmDumpParser.NetworkRef("Cell", "103", null, null)
        val networkEvent = GcmEvent(
            ts = 1_000,
            net = 1,
            kind = GcmEvent.EventKind.Network,
            text = "Active network switched to WiFi 102, was Cell 103",
            previousNetwork = previous
        )
        RecordsStore.captureTo(
            file = file,
            dump = dump(1, networkEvent),
            maxRows = 10,
            hookSummary = "5 hook(s) installed",
            standbyBuckets = mapOf("com.example.app" to 5),
            now = 10_000
        )
        val loaded = RecordsStore.loadFrom(file)
        assertEquals("5 hook(s) installed", loaded.hookSummary)
        assertEquals(mapOf("com.example.app" to 5), loaded.standbyBuckets)
        assertEquals("Cell", loaded.events.single().previousNetwork?.transport)
        assertEquals("103", loaded.events.single().previousNetwork?.netId)
    }

    @Test
    fun concurrentCapturesLeaveAValidArchiveAndNoTempFile() {
        val threads = 8
        val ready = CountDownLatch(threads)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(threads)
        try {
            repeat(threads) { index ->
                pool.execute {
                    ready.countDown()
                    start.await(5, TimeUnit.SECONDS)
                    RecordsStore.captureTo(
                        file = file,
                        dump = dump(1, event(1_000L + index * 100, "event-$index")),
                        maxRows = 200,
                        now = 10_000
                    )
                }
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            pool.shutdown()
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        val loaded = RecordsStore.loadFrom(file)
        assertEquals(1, loaded.snapshot?.pid)
        assertTrue(loaded.events.isNotEmpty())
        assertFalse(java.io.File(file.parentFile, "${file.name}.tmp").exists())
    }
}
