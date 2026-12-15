package com.gastosph.app.core.money

import java.util.Currency
import java.util.Locale

/**
 * Validated ISO 4217 currency code backed by [java.util.Currency] metadata (OD-004).
 *
 * Uses [Currency.getDefaultFractionDigits] instead of assuming every currency has two
 * decimal places (spec §19.1), supporting 0-decimal (e.g. JPY), 2-decimal (PHP, USD),
 * and 3-decimal (KWD, BHD) currencies.
 */
@JvmInline
value class CurrencyCode private constructor(val code: String) {

    val javaCurrency: Currency
        get() = Currency.getInstance(code)

    /** Number of minor-unit decimal places (0, 2, 3, ...). */
    val fractionDigits: Int
        get() = javaCurrency.defaultFractionDigits.coerceAtLeast(0)

    /** Display symbol for the given [locale], falling back to the ISO code. */
    fun symbol(locale: Locale = Locale.US): String = javaCurrency.getSymbol(locale)

    override fun toString(): String = code

    companion object {
        val PHP: CurrencyCode = of("PHP")

        /**
         * Parses and validates an ISO 4217 code (case-insensitive, trimmed).
         * @throws IllegalArgumentException if [raw] is not a recognized ISO 4217 currency code.
         */
        fun of(raw: String): CurrencyCode {
            val normalized = raw.trim().uppercase(Locale.ROOT)
            require(normalized.length == 3) { "Currency code must be a 3-letter ISO 4217 code: '$raw'" }
            // Validates against JVM ISO 4217 registry; throws IllegalArgumentException if unknown.
            Currency.getInstance(normalized)
            return CurrencyCode(normalized)
        }

        fun ofOrNull(raw: String): CurrencyCode? = runCatching { of(raw) }.getOrNull()
    }
}
