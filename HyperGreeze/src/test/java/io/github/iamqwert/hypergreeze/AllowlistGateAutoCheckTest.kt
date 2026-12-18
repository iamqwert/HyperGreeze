package io.github.iamqwert.hypergreeze

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowlistGateAutoCheckTest {

    @Test
    fun autoCheckAllowsRequiresEnabledAndPresentBaseline() {
        assertFalse(
            AllowlistGate.autoCheckAllows(
                packageName = "a",
                enabled = false,
                baseline = emptySet(),
                widened = setOf("a"),
                confirmed = setOf("a"),
                scanFresh = true,
                onDemandQualifies = { true }
            )
        )
        assertFalse(
            AllowlistGate.autoCheckAllows(
                packageName = "a",
                enabled = true,
                baseline = null,
                widened = setOf("a"),
                confirmed = setOf("a"),
                scanFresh = true,
                onDemandQualifies = { true }
            )
        )
    }

    @Test
    fun baselineAlwaysBlocksEvenWhenWidenedOrConfirmed() {
        var probed = false
        assertFalse(
            AllowlistGate.autoCheckAllows(
                packageName = "a",
                enabled = true,
                baseline = setOf("a"),
                widened = setOf("a"),
                confirmed = setOf("a"),
                scanFresh = false,
                onDemandQualifies = { probed = true; true }
            )
        )
        assertFalse(probed)
    }

    @Test
    fun freshScanMissAnswersFalseWithoutOnDemandProbe() {
        var probed = false
        assertFalse(
            AllowlistGate.autoCheckAllows(
                packageName = "a",
                enabled = true,
                baseline = emptySet(),
                widened = emptySet(),
                confirmed = emptySet(),
                scanFresh = true,
                onDemandQualifies = { probed = true; true }
            )
        )
        assertFalse(probed)
    }

    @Test
    fun staleScanMissFallsBackToOnDemandProbe() {
        assertTrue(
            AllowlistGate.autoCheckAllows(
                packageName = "a",
                enabled = true,
                baseline = emptySet(),
                widened = emptySet(),
                confirmed = emptySet(),
                scanFresh = false,
                onDemandQualifies = { it == "a" }
            )
        )
        assertFalse(
            AllowlistGate.autoCheckAllows(
                packageName = "b",
                enabled = true,
                baseline = emptySet(),
                widened = emptySet(),
                confirmed = emptySet(),
                scanFresh = false,
                onDemandQualifies = { it == "a" }
            )
        )
    }

    @Test
    fun widenedOrConfirmedAnswerTrueWithoutOnDemandProbe() {
        var probed = false
        val probe: (String) -> Boolean = { probed = true; false }
        assertTrue(
            AllowlistGate.autoCheckAllows(
                packageName = "a",
                enabled = true,
                baseline = emptySet(),
                widened = setOf("a"),
                confirmed = emptySet(),
                scanFresh = false,
                onDemandQualifies = probe
            )
        )
        assertTrue(
            AllowlistGate.autoCheckAllows(
                packageName = "a",
                enabled = true,
                baseline = emptySet(),
                widened = emptySet(),
                confirmed = setOf("a"),
                scanFresh = false,
                onDemandQualifies = probe
            )
        )
        assertFalse(probed)
    }

    @Test
    fun isAutoScanFreshTreatsNeverScannedAndStaleAsNotFresh() {
        val stale = HookerSupport.ALLOWLIST_STALE_MS
        assertFalse(AllowlistGate.isAutoScanFresh(lastScanMs = 0L, nowMs = stale * 10))
        assertTrue(AllowlistGate.isAutoScanFresh(lastScanMs = 1_000L, nowMs = 1_000L + stale - 1))
        assertFalse(AllowlistGate.isAutoScanFresh(lastScanMs = 1_000L, nowMs = 1_000L + stale))
    }
}
