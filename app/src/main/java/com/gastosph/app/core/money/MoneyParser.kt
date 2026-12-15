package com.gastosph.app.core.money

import java.math.BigDecimal
import java.math.BigInteger

/** Result of parsing a user-entered monetary string into exact [Money]. */
sealed interface MoneyParseResult {
    data class Success(val money: Money) : MoneyParseResult
    data class Failure(val reason: MoneyParseError) : MoneyParseResult
}

enum class MoneyParseError {
    BLANK,
    INVALID_FORMAT,
    TOO_MANY_DECIMALS,
    MUST_BE_POSITIVE,
    OUT_OF_RANGE,
}

/**
 * Parses decimal input strings into exact [Money] minor units using [BigDecimal]
 * without ever passing through [Float] or [Double] (spec §19.1, §19.3, OD-004).
 */
object MoneyParser {

    /**
     * Parses a user-entered amount string into [Money] for [currency].
     *
     * @param input decimal string (grouping commas and surrounding whitespace are tolerated).
     * @param currency target currency whose [CurrencyCode.fractionDigits] defines exact scale.
     * @param requirePositive when true (default for transactions, budgets, goals), rejects <= 0.
     */
    fun parse(
        input: String,
        currency: CurrencyCode,
        requirePositive: Boolean = true,
    ): MoneyParseResult {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) {
            return MoneyParseResult.Failure(MoneyParseError.BLANK)
        }
        // Reject scientific notation (e.g. "1e5") or non-numeric characters explicitly.
        if (!DECIMAL_REGEX.matches(cleaned)) {
            return MoneyParseResult.Failure(MoneyParseError.INVALID_FORMAT)
        }

        val decimal = try {
            BigDecimal(cleaned)
        } catch (_: NumberFormatException) {
            return MoneyParseResult.Failure(MoneyParseError.INVALID_FORMAT)
        }

        val normalized = decimal.stripTrailingZeros()
        val effectiveScale = normalized.scale().coerceAtLeast(0)
        val allowedScale = currency.fractionDigits
        if (effectiveScale > allowedScale) {
            return MoneyParseResult.Failure(MoneyParseError.TOO_MANY_DECIMALS)
        }

        val minorBigInteger = try {
            decimal.movePointRight(allowedScale).toBigIntegerExact()
        } catch (_: ArithmeticException) {
            return MoneyParseResult.Failure(MoneyParseError.TOO_MANY_DECIMALS)
        }

        if (minorBigInteger < MIN_LONG_BIG_INTEGER || minorBigInteger > MAX_LONG_BIG_INTEGER) {
            return MoneyParseResult.Failure(MoneyParseError.OUT_OF_RANGE)
        }
        val minorLong = minorBigInteger.toLong()

        if (requirePositive && minorLong <= 0L) {
            return MoneyParseResult.Failure(MoneyParseError.MUST_BE_POSITIVE)
        }

        return MoneyParseResult.Success(Money(minorLong, currency))
    }

    private val DECIMAL_REGEX = Regex("^[+-]?(\\d+(\\.\\d*)?|\\.\\d+)$")
    private val MIN_LONG_BIG_INTEGER: BigInteger = BigInteger.valueOf(Long.MIN_VALUE)
    private val MAX_LONG_BIG_INTEGER: BigInteger = BigInteger.valueOf(Long.MAX_VALUE)
}
