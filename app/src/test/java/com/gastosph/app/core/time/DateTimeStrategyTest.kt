package com.gastosph.app.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class DateTimeStrategyTest {

    private val manila: ZoneId = ZoneId.of("Asia/Manila")

    @Test
    fun `iso local date round-trips cleanly`() {
        val date = LocalDate.of(2026, 12, 15)
        val encoded = DateTimeStrategy.formatLocalDate(date)
        assertEquals("2026-12-15", encoded)
        assertEquals(date, DateTimeStrategy.parseLocalDate(encoded))
    }

    @Test
    fun `local date range converts to inclusive start and exclusive next-day start`() {
        val start = LocalDate.of(2026, 12, 1)
        val end = LocalDate.of(2026, 12, 31)
        val bounds = DateTimeStrategy.localDateRangeToEpochBounds(start, end, manila)

        val beforeStart = ZonedDateTime.of(2026, 11, 30, 23, 59, 59, 999_000_000, manila).toInstant().toEpochMilli()
        val exactStart = ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, manila).toInstant().toEpochMilli()
        val lastMilliOfEnd = ZonedDateTime.of(2026, 12, 31, 23, 59, 59, 999_000_000, manila).toInstant().toEpochMilli()
        val nextDayStart = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, manila).toInstant().toEpochMilli()

        assertFalse(beforeStart in bounds)
        assertTrue(exactStart in bounds)
        assertTrue(lastMilliOfEnd in bounds)
        assertFalse(nextDayStart in bounds)
    }

    @Test
    fun `epoch millis resolves to expected local date across UTC midnight`() {
        // 2026-12-15 16:30 UTC is already 2026-12-16 00:30 in Asia/Manila (UTC+8).
        val instant = ZonedDateTime.of(2026, 12, 15, 16, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(LocalDate.of(2026, 12, 16), DateTimeStrategy.epochMillisToLocalDate(instant, manila))
        assertEquals(LocalDate.of(2026, 12, 15), DateTimeStrategy.epochMillisToLocalDate(instant, ZoneId.of("UTC")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `end date before start date is rejected`() {
        DateTimeStrategy.localDateRangeToEpochBounds(
            startDate = LocalDate.of(2026, 12, 10),
            endDate = LocalDate.of(2026, 12, 9),
            zoneId = manila,
        )
    }
}
