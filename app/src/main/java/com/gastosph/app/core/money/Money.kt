package com.gastosph.app.core.money

import java.math.BigDecimal

/**
 * Thrown when an arithmetic or comparison operation attempts to combine two [Money]
 * values with different currencies (spec §19.2, FR-DASH-007, FR-BUD-007).
 */
class CurrencyMismatchException(
    val left: CurrencyCode,
    val right: CurrencyCode,
) : IllegalArgumentException("Cannot combine amounts in different currencies: $left and $right")

/**
 * Exact monetary amount stored in signed 64-bit integer minor units paired with an ISO 4217
 * [CurrencyCode] (spec §19.1, FR-TXN-008, NFR-DATA-001, OD-004).
 *
 * Binary floating-point types ([Float], [Double]) are never used.
 */
data class Money(
    val amountMinor: Long,
    val currency: CurrencyCode,
) : Comparable<Money> {

    val isZero: Boolean get() = amountMinor == 0L
    val isPositive: Boolean get() = amountMinor > 0L
    val isNegative: Boolean get() = amountMinor < 0L

    /** Exact decimal representation in major units (for formatting or display boundaries only). */
    fun toMajorBigDecimal(): BigDecimal = BigDecimal.valueOf(amountMinor, currency.fractionDigits)

    /**
     * Exact checked addition.
     * @throws CurrencyMismatchException if currencies differ.
     * @throws ArithmeticException on 64-bit integer overflow.
     */
    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return Money(Math.addExact(amountMinor, other.amountMinor), currency)
    }

    /**
     * Exact checked subtraction.
     * @throws CurrencyMismatchException if currencies differ.
     * @throws ArithmeticException on 64-bit integer overflow.
     */
    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return Money(Math.subtractExact(amountMinor, other.amountMinor), currency)
    }

    /**
     * Exact checked negation.
     * @throws ArithmeticException if [amountMinor] == [Long.MIN_VALUE].
     */
    operator fun unaryMinus(): Money = Money(Math.negateExact(amountMinor), currency)

    /**
     * Exact checked absolute value.
     * @throws ArithmeticException if [amountMinor] == [Long.MIN_VALUE].
     */
    fun abs(): Money = if (amountMinor < 0L) -this else this

    override fun compareTo(other: Money): Int {
        requireSameCurrency(other)
        return amountMinor.compareTo(other.amountMinor)
    }

    private fun requireSameCurrency(other: Money) {
        if (currency != other.currency) {
            throw CurrencyMismatchException(currency, other.currency)
        }
    }

    companion object {
        fun zero(currency: CurrencyCode): Money = Money(0L, currency)

        /**
         * Sums a collection of [Money] values that must all share [currency].
         * Throws [CurrencyMismatchException] if any element has a different currency
         * and [ArithmeticException] on overflow.
         */
        fun sum(currency: CurrencyCode, values: Iterable<Money>): Money {
            var total = 0L
            for (value in values) {
                if (value.currency != currency) {
                    throw CurrencyMismatchException(currency, value.currency)
                }
                total = Math.addExact(total, value.amountMinor)
            }
            return Money(total, currency)
        }
    }
}
