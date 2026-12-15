package com.gastosph.app.core.money

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MoneyTest {

    @Test
    fun `currency code resolves fraction digits per ISO 4217 metadata`() {
        assertEquals(2, CurrencyCode.of("php").fractionDigits)
        assertEquals("PHP", CurrencyCode.of(" php ").code)
        assertEquals(2, CurrencyCode.of("USD").fractionDigits)
        assertEquals(0, CurrencyCode.of("JPY").fractionDigits)
        assertEquals(3, CurrencyCode.of("KWD").fractionDigits)
        assertNull(CurrencyCode.ofOrNull("INVALID"))
        assertNull(CurrencyCode.ofOrNull("ZZZ"))
    }

    @Test
    fun `parser converts exact decimal inputs to minor units for 0, 2, and 3 decimal currencies`() {
        val php = MoneyParser.parse("1,250.50", CurrencyCode.PHP)
        assertEquals(MoneyParseResult.Success(Money(125_050L, CurrencyCode.PHP)), php)

        val jpy = MoneyParser.parse("1500", CurrencyCode.of("JPY"))
        assertEquals(MoneyParseResult.Success(Money(1_500L, CurrencyCode.of("JPY"))), jpy)

        val kwd = MoneyParser.parse("12.345", CurrencyCode.of("KWD"))
        assertEquals(MoneyParseResult.Success(Money(12_345L, CurrencyCode.of("KWD"))), kwd)

        val trailingZeroJpy = MoneyParser.parse("500.00", CurrencyCode.of("JPY"))
        assertEquals(MoneyParseResult.Success(Money(500L, CurrencyCode.of("JPY"))), trailingZeroJpy)
    }

    @Test
    fun `parser rejects invalid format, excess decimals, zero or negative when positive required, and overflow`() {
        assertEquals(
            MoneyParseResult.Failure(MoneyParseError.BLANK),
            MoneyParser.parse("   ", CurrencyCode.PHP),
        )
        assertEquals(
            MoneyParseResult.Failure(MoneyParseError.INVALID_FORMAT),
            MoneyParser.parse("1e5", CurrencyCode.PHP),
        )
        assertEquals(
            MoneyParseResult.Failure(MoneyParseError.TOO_MANY_DECIMALS),
            MoneyParser.parse("12.345", CurrencyCode.PHP),
        )
        assertEquals(
            MoneyParseResult.Failure(MoneyParseError.TOO_MANY_DECIMALS),
            MoneyParser.parse("10.5", CurrencyCode.of("JPY")),
        )
        assertEquals(
            MoneyParseResult.Failure(MoneyParseError.MUST_BE_POSITIVE),
            MoneyParser.parse("0", CurrencyCode.PHP, requirePositive = true),
        )
        assertEquals(
            MoneyParseResult.Failure(MoneyParseError.MUST_BE_POSITIVE),
            MoneyParser.parse("-5.00", CurrencyCode.PHP, requirePositive = true),
        )
        assertEquals(
            MoneyParseResult.Success(Money(-500L, CurrencyCode.PHP)),
            MoneyParser.parse("-5.00", CurrencyCode.PHP, requirePositive = false),
        )
        assertEquals(
            MoneyParseResult.Failure(MoneyParseError.OUT_OF_RANGE),
            MoneyParser.parse("99999999999999999999.99", CurrencyCode.PHP),
        )
    }

    @Test
    fun `formatter renders exact amounts with currency context`() {
        assertEquals(
            "PHP 1,250.50",
            MoneyFormatter.formatWithCode(Money(125_050L, CurrencyCode.PHP), Locale.US),
        )
        assertEquals(
            "-PHP 50.05",
            MoneyFormatter.formatWithCode(Money(-5_005L, CurrencyCode.PHP), Locale.US),
        )
        assertEquals(
            "JPY 1,500",
            MoneyFormatter.formatWithCode(Money(1_500L, CurrencyCode.of("JPY")), Locale.US),
        )
        assertEquals(
            "KWD 12.345",
            MoneyFormatter.formatWithCode(Money(12_345L, CurrencyCode.of("KWD")), Locale.US),
        )
        assertEquals("125.50", MoneyFormatter.formatPlainNumber(Money(12_550L, CurrencyCode.PHP)))
    }

    @Test
    fun `exact arithmetic works for same currency and checks state flags`() {
        val a = Money(10_025L, CurrencyCode.PHP)
        val b = Money(2_575L, CurrencyCode.PHP)
        assertEquals(Money(12_600L, CurrencyCode.PHP), a + b)
        assertEquals(Money(7_450L, CurrencyCode.PHP), a - b)
        assertEquals(Money(-10_025L, CurrencyCode.PHP), -a)
        assertEquals(a, (-a).abs())
        assertTrue(a > b)
        assertFalse(Money.zero(CurrencyCode.PHP).isPositive)
        assertTrue(Money.zero(CurrencyCode.PHP).isZero)
    }

    @Test(expected = CurrencyMismatchException::class)
    fun `adding unlike currencies throws CurrencyMismatchException`() {
        Money(100L, CurrencyCode.PHP) + Money(100L, CurrencyCode.of("USD"))
    }

    @Test(expected = CurrencyMismatchException::class)
    fun `summing mixed currencies throws CurrencyMismatchException`() {
        Money.sum(
            CurrencyCode.PHP,
            listOf(Money(100L, CurrencyCode.PHP), Money(200L, CurrencyCode.of("USD"))),
        )
    }

    @Test(expected = ArithmeticException::class)
    fun `addition overflow throws ArithmeticException`() {
        Money(Long.MAX_VALUE, CurrencyCode.PHP) + Money(1L, CurrencyCode.PHP)
    }
}
