package io.github.iamqwert.hypergreeze.records

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class GcmTimestampTest {

    private fun time(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int = 0,
        millis: Int = 0
    ): Long = Calendar.getInstance().apply {
        set(year, month - 1, day, hour, minute, second)
        set(Calendar.MILLISECOND, millis)
    }.timeInMillis

    @Test
    fun parsesCurrentYearDateUsingProvidedNow() {
        val now = time(2026, 6, 15, 12, 0)
        assertEquals(
            time(2026, 5, 15, 10, 30, 45, 123),
            GcmDumpParser.timestamp(5, 15, 10, 30, 45, 123, now = now)
        )
    }

    @Test
    fun newYearJanuaryReadingParsesDecemberAsPreviousYear() {
        val now = time(2026, 1, 1, 0, 30)
        assertEquals(
            time(2025, 12, 31, 23, 59, 59, 999),
            GcmDumpParser.timestamp(12, 31, 23, 59, 59, 999, now = now)
        )
    }

    @Test
    fun dateMoreThanThirtyDaysAheadIsTreatedAsLastYear() {
        val now = time(2026, 6, 15, 12, 0)
        assertEquals(
            time(2025, 8, 1, 10, 0),
            GcmDumpParser.timestamp(8, 1, 10, 0, 0, 0, now = now)
        )
        assertEquals(
            time(2026, 7, 1, 10, 0),
            GcmDumpParser.timestamp(7, 1, 10, 0, 0, 0, now = now)
        )
    }

    @Test
    fun leapDayParsesInLeapYear() {
        val now = time(2024, 3, 1, 12, 0)
        val ts = GcmDumpParser.timestamp(2, 29, 10, 0, 0, 0, now = now)
        assertNotNull(ts)
        assertTrue(ts!! < now)
    }

    @Test
    fun timezoneDefaultDoesNotChangeSameDateFields() {
        val previous = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val now = time(2026, 6, 15, 12, 0)
            assertEquals(
                time(2026, 6, 15, 0, 0, 1, 0),
                GcmDumpParser.timestamp(6, 15, 0, 0, 1, 0, now = now)
            )
        } finally {
            TimeZone.setDefault(previous)
        }
    }
}
