package com.gastosph.app.core.money

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Formats [Money] values using exact [java.math.BigDecimal] formatting (never converting
 * through [Double]) and always includes explicit currency context (spec §4.1, FR-REP-008).
 */
object MoneyFormatter {

    /**
     * Formats [money] with its ISO 4217 code (e.g., `"PHP 1,250.50"`, `"-PHP 50.00"`,
     * `"JPY 1,500"`, `"KWD 12.345"`).
     *
     * Using the ISO code avoids ambiguous `"$"` symbols when a user holds wallets in
     * multiple dollar-denominated currencies (e.g., USD, AUD, CAD, SGD).
     */
    fun formatWithCode(
        money: Money,
        locale: Locale = Locale.US,
    ): String {
        val sign = if (money.isNegative) "-" else ""
        val formattedAbs = formatUnsignedNumber(money, locale)
        return "$sign${money.currency.code} $formattedAbs"
    }

    /**
     * Formats [money] with the currency's display symbol for [locale]
     * (e.g., `"₱1,250.50"` for PHP when supported, falling back to `"PHP 1,250.50"`).
     */
    fun formatWithSymbol(
        money: Money,
        locale: Locale = Locale.forLanguageTag("en-PH"),
    ): String {
        val sign = if (money.isNegative) "-" else ""
        val formattedAbs = formatUnsignedNumber(money, locale)
        val symbol = money.currency.symbol(locale)
        val separator = if (symbol == money.currency.code) " " else ""
        return "$sign$symbol$separator$formattedAbs"
    }

    /** Formats only the numeric magnitude without currency, for editable text fields. */
    fun formatPlainNumber(money: Money): String =
        money.toMajorBigDecimal().toPlainString()

    private fun formatUnsignedNumber(money: Money, locale: Locale): String {
        val digits = money.currency.fractionDigits
        val symbols = DecimalFormatSymbols.getInstance(locale)
        val pattern = if (digits == 0) {
            "#,##0"
        } else {
            "#,##0." + "0".repeat(digits)
        }
        val formatter = DecimalFormat(pattern, symbols).apply {
            roundingMode = RoundingMode.UNNECESSARY
        }
        val absDecimal = money.toMajorBigDecimal().abs()
        return formatter.format(absDecimal)
    }
}
