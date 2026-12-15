package com.gastosph.app.core.designsystem.component

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.CurrencyMismatchException
import com.gastosph.app.core.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialProgressMetricsTest {

    @Test
    fun `computes normal, warning, and exceeded budget progress accurately`() {
        val limit = Money(100_000L, CurrencyCode.PHP)

        val normal = FinancialProgressMetrics.compute(
            current = Money(50_000L, CurrencyCode.PHP),
            target = limit,
            warningThresholdPercent = 80,
        )
        assertEquals(50, normal.percentWhole)
        assertEquals(Money(50_000L, CurrencyCode.PHP), normal.remaining)
        assertEquals(ProgressStatus.NORMAL, normal.status)
        assertFalse(normal.isExceeded)

        val warning = FinancialProgressMetrics.compute(
            current = Money(80_000L, CurrencyCode.PHP),
            target = limit,
            warningThresholdPercent = 80,
        )
        assertEquals(80, warning.percentWhole)
        assertEquals(Money(20_000L, CurrencyCode.PHP), warning.remaining)
        assertEquals(ProgressStatus.WARNING, warning.status)
        assertFalse(warning.isExceeded)

        val exceeded = FinancialProgressMetrics.compute(
            current = Money(125_000L, CurrencyCode.PHP),
            target = limit,
            warningThresholdPercent = 80,
        )
        assertEquals(125, exceeded.percentWhole)
        assertEquals(Money(-25_000L, CurrencyCode.PHP), exceeded.remaining)
        assertEquals(1f, exceeded.visualFraction, 0.0001f)
        assertEquals(ProgressStatus.EXCEEDED, exceeded.status)
        assertTrue(exceeded.isExceeded)
    }

    @Test
    fun `handles zero target safely without division by zero`() {
        val zeroZero = FinancialProgressMetrics.compute(
            current = Money.zero(CurrencyCode.PHP),
            target = Money.zero(CurrencyCode.PHP),
        )
        assertEquals(0, zeroZero.percentWhole)
        assertEquals(0f, zeroZero.visualFraction, 0.0001f)
        assertEquals(ProgressStatus.NORMAL, zeroZero.status)
    }

    @Test(expected = CurrencyMismatchException::class)
    fun `rejects mixed currencies between current and target`() {
        FinancialProgressMetrics.compute(
            current = Money(10_000L, CurrencyCode.PHP),
            target = Money(50_000L, CurrencyCode.of("USD")),
        )
    }
}
