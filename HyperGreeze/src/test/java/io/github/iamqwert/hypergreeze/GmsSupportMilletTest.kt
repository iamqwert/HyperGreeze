package io.github.iamqwert.hypergreeze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-function and fault-injection tests for the MILLET no-restrict repair. */
class GmsSupportMilletTest {

    private val module = FakeXposedFramework().xposedInterface

    private class ScriptedMilletStore(
        private val readResults: List<() -> String?>,
        private val writeResult: (String) -> Boolean = { true }
    ) : MilletStore {
        val writes = mutableListOf<String>()
        var readCalls = 0

        override fun read(): String? {
            val index = readCalls++
            if (index >= readResults.size) throw AssertionError("unexpected read #$index")
            return readResults[index]()
        }

        override fun write(value: String): Boolean {
            writes += value
            return writeResult(value)
        }
    }

    private fun reads(vararg results: () -> String?): List<() -> String?> = results.toList()

    private fun value(result: String?): () -> String? = { result }

    private fun failure(message: String): () -> String? = { throw IllegalStateException(message) }

    @Test
    fun parseNormalizesNullDuplicatesAndWhitespaceWhileKeepingOrder() {
        assertEquals(emptyList<String>(), MilletSetting.parse(null))
        assertEquals(emptyList<String>(), MilletSetting.parse(""))
        assertEquals(emptyList<String>(), MilletSetting.parse("  "))
        assertEquals(emptyList<String>(), MilletSetting.parse("null"))
        assertEquals(
            listOf("com.a", "com.b", "com.c"),
            MilletSetting.parse(" com.a, , com.b , com.a,,com.c ")
        )
    }

    @Test
    fun appendGmsIsIdempotentAndSerializesWithCommaSpace() {
        assertEquals(
            listOf(HookerSupport.GMS_PACKAGE_NAME),
            MilletSetting.appendGms(null)
        )
        assertEquals(
            listOf("com.a", HookerSupport.GMS_PACKAGE_NAME),
            MilletSetting.appendGms("com.a")
        )
        assertEquals(
            listOf("com.a", HookerSupport.GMS_PACKAGE_NAME, "com.b"),
            MilletSetting.appendGms("com.a, ${HookerSupport.GMS_PACKAGE_NAME}, com.b")
        )
        assertEquals(
            "com.a, ${HookerSupport.GMS_PACKAGE_NAME}",
            MilletSetting.serialize(MilletSetting.appendGms("com.a, , com.a"))
        )
    }

    @Test
    fun keepsAllAllowsConcurrentAppendButRejectsMissingEntries() {
        val required = listOf("com.a", HookerSupport.GMS_PACKAGE_NAME)
        assertTrue(MilletSetting.keepsAll("com.a, ${HookerSupport.GMS_PACKAGE_NAME}, com.extra", required))
        assertEquals(false, MilletSetting.keepsAll("com.a, com.extra", required))
        assertEquals(false, MilletSetting.keepsAll(null, required))
    }

    @Test
    fun alreadyPresentDoesNotWrite() {
        val store = ScriptedMilletStore(reads(value("com.a, ${HookerSupport.GMS_PACKAGE_NAME}")))

        assertEquals(MilletOutcome.AlreadyPresent, GmsSupport.reconcileMillet(module, store))

        assertEquals(emptyList<String>(), store.writes)
    }

    @Test
    fun repairPreservesExistingOrderAndAppendsGms() {
        val store = ScriptedMilletStore(
            reads(value("com.a, com.b"), value("com.a, com.b"), value("com.a, com.b, ${HookerSupport.GMS_PACKAGE_NAME}"))
        )

        assertEquals(MilletOutcome.Repaired, GmsSupport.reconcileMillet(module, store))

        assertEquals(listOf("com.a, com.b, ${HookerSupport.GMS_PACKAGE_NAME}"), store.writes)
        assertEquals(3, store.readCalls)
    }

    @Test
    fun readFailureSkipsRepair() {
        val store = ScriptedMilletStore(reads(failure("settings read failed")))

        assertEquals(MilletOutcome.FailedRead, GmsSupport.reconcileMillet(module, store))

        assertEquals(emptyList<String>(), store.writes)
    }

    @Test
    fun concurrentChangeBeforeWriteDefersRepair() {
        val store = ScriptedMilletStore(reads(value("com.a"), value("com.a, com.other")))

        assertEquals(MilletOutcome.DeferredConcurrent, GmsSupport.reconcileMillet(module, store))

        assertEquals(emptyList<String>(), store.writes)
        assertEquals(2, store.readCalls)
    }

    @Test
    fun stabilityReadFailureDefersRepair() {
        val store = ScriptedMilletStore(reads(value("com.a"), failure("second read failed")))

        assertEquals(MilletOutcome.DeferredConcurrent, GmsSupport.reconcileMillet(module, store))

        assertEquals(emptyList<String>(), store.writes)
    }

    @Test
    fun writeFailureOrFalseDoesNotVerify() {
        val throwing = ScriptedMilletStore(
            reads(value("com.a"), value("com.a")),
            writeResult = { throw IllegalStateException("putString failed") }
        )
        assertEquals(MilletOutcome.FailedWrite, GmsSupport.reconcileMillet(module, throwing))
        assertEquals(listOf("com.a, ${HookerSupport.GMS_PACKAGE_NAME}"), throwing.writes)
        assertEquals(2, throwing.readCalls)

        val rejected = ScriptedMilletStore(
            reads(value("com.a"), value("com.a")),
            writeResult = { false }
        )
        assertEquals(MilletOutcome.FailedWrite, GmsSupport.reconcileMillet(module, rejected))
        assertEquals(2, rejected.readCalls)
    }

    @Test
    fun verificationFailureIsNotReportedAsRepaired() {
        val gmsRemoved = ScriptedMilletStore(
            reads(value("com.a"), value("com.a"), value("com.a, com.other"))
        )
        assertEquals(MilletOutcome.FailedVerify, GmsSupport.reconcileMillet(module, gmsRemoved))

        val existingDropped = ScriptedMilletStore(
            reads(value("com.a, com.b"), value("com.a, com.b"), value("com.b, ${HookerSupport.GMS_PACKAGE_NAME}"))
        )
        assertEquals(MilletOutcome.FailedVerify, GmsSupport.reconcileMillet(module, existingDropped))

        val verifyReadFailed = ScriptedMilletStore(
            reads(value("com.a"), value("com.a"), failure("verify read failed"))
        )
        assertEquals(MilletOutcome.FailedVerify, GmsSupport.reconcileMillet(module, verifyReadFailed))
    }

    @Test
    fun concurrentAppendAfterWriteStillCountsAsRepaired() {
        val store = ScriptedMilletStore(
            reads(
                value("com.a"),
                value("com.a"),
                value("com.a, ${HookerSupport.GMS_PACKAGE_NAME}, com.extra")
            )
        )

        assertEquals(MilletOutcome.Repaired, GmsSupport.reconcileMillet(module, store))
    }
}
