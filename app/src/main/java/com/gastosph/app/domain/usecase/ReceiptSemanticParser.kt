package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.MoneyFormatter
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.domain.model.ParsedReceiptDraft
import com.gastosph.app.domain.model.ParsedReceiptItemDraft
import com.gastosph.app.domain.model.ReceiptField
import com.gastosph.app.domain.model.ReceiptQuantity
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure-Kotlin semantic parser that converts raw OCR text lines into an editable
 * [ParsedReceiptDraft] (spec FR-RCP-003, FR-RCP-004, FR-RCP-014).
 *
 * Strictly extracts ONLY the 6 approved fields:
 * store name, purchase date, item name, quantity, unit price, and total amount.
 * Never extracts tax, subtotal, discount, payment card, cashier, or address.
 */
@Singleton
class ReceiptSemanticParser @Inject constructor() {

    fun parse(
        ocrLines: List<String>,
        currency: CurrencyCode = CurrencyCode.PHP,
    ): ParsedReceiptDraft {
        val cleanedLines = ocrLines.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanedLines.isEmpty()) {
            return ParsedReceiptDraft(
                uncertainFields = setOf(
                    ReceiptField.STORE_NAME,
                    ReceiptField.PURCHASE_DATE,
                    ReceiptField.TOTAL_AMOUNT,
                ),
                warnings = listOf("No text was detected on this image. Enter receipt details manually."),
            )
        }

        val uncertain = mutableSetOf<ReceiptField>()
        val warnings = mutableListOf<String>()

        val storeName = extractStoreName(cleanedLines)
        if (storeName == null) {
            uncertain += ReceiptField.STORE_NAME
            warnings += "Store name could not be identified confidently."
        }

        val (purchaseDate, dateAmbiguous) = extractPurchaseDate(cleanedLines)
        if (purchaseDate == null) {
            uncertain += ReceiptField.PURCHASE_DATE
            warnings += "Purchase date was not detected."
        } else if (dateAmbiguous) {
            uncertain += ReceiptField.PURCHASE_DATE
            warnings += "Date format may be ambiguous (MM/DD vs DD/MM); please verify."
        }

        val (totalMinor, totalConfident) = extractTotalAmountMinor(cleanedLines, currency)
        val totalText = totalMinor?.let {
            MoneyFormatter.formatPlainNumber(com.gastosph.app.core.money.Money(it, currency))
        }.orEmpty()
        if (totalMinor == null) {
            uncertain += ReceiptField.TOTAL_AMOUNT
            warnings += "Total amount was not detected; please verify and enter it."
        } else if (!totalConfident) {
            uncertain += ReceiptField.TOTAL_AMOUNT
            warnings += "Total amount was inferred without an explicit TOTAL label; please verify."
        }

        val items = extractItems(cleanedLines, currency)
        if (items.isEmpty()) {
            warnings += "No line items were automatically detected; you can add them manually below."
        } else if (items.any { it.isUncertain }) {
            uncertain += ReceiptField.ITEM_NAME
            uncertain += ReceiptField.UNIT_PRICE
        }

        // Cross-check descriptive items sum vs total as a helpful review aid (§24.4, FR-RCP-014).
        if (totalMinor != null && items.isNotEmpty()) {
            val computedItemsMinor = computeItemsSumMinor(items, currency)
            if (computedItemsMinor != null && computedItemsMinor != totalMinor) {
                warnings += "Extracted item totals differ from the receipt total. Please review both before saving."
            }
        }

        return ParsedReceiptDraft(
            storeName = storeName.orEmpty(),
            purchaseDate = purchaseDate,
            totalAmountText = totalText,
            items = items,
            uncertainFields = uncertain,
            warnings = warnings,
        )
    }

    private fun extractStoreName(lines: List<String>): String? {
        for (line in lines.take(6)) {
            val upper = line.uppercase(Locale.ROOT)
            if (STORE_SKIP_KEYWORDS.any { upper.contains(it) }) continue
            if (line.length < 2) continue
            val letterCount = line.count { it.isLetter() }
            if (letterCount < 2) continue
            if (extractLastAmountToken(line) != null && letterCount < 5) continue
            return line
        }
        return null
    }

    private fun extractPurchaseDate(lines: List<String>): Pair<LocalDate?, Boolean> {
        for (line in lines) {
            // 1. Unambiguous ISO: YYYY-MM-DD or YYYY/MM/DD
            ISO_DATE_REGEX.find(line)?.let { match ->
                val year = match.groupValues[1].toIntOrNull()
                val month = match.groupValues[2].toIntOrNull()
                val day = match.groupValues[3].toIntOrNull()
                val parsed = safeLocalDate(year, month, day)
                if (parsed != null) return parsed to false
            }

            // 2. Named month: e.g. Dec 15, 2026 or 15 Dec 2026
            NAMED_MONTH_REGEX.find(line)?.let { match ->
                val raw = match.value.replace(Regex("\\s+"), " ").trim()
                for (formatter in NAMED_DATE_FORMATTERS) {
                    val parsed = runCatching { LocalDate.parse(raw, formatter) }.getOrNull()
                    if (parsed != null) return parsed to false
                }
            }

            // 3. Slash/dash numeric: MM/DD/YYYY or DD/MM/YYYY
            NUMERIC_DATE_REGEX.find(line)?.let { match ->
                val a = match.groupValues[1].toIntOrNull() ?: return@let
                val b = match.groupValues[2].toIntOrNull() ?: return@let
                val rawYear = match.groupValues[3].toIntOrNull() ?: return@let
                val year = if (rawYear < 100) 2000 + rawYear else rawYear
                // Prefer MM/DD/YYYY (common in PH/US) when both <= 12, flagging ambiguity.
                when {
                    a in 1..12 && b in 1..12 -> {
                        val parsed = safeLocalDate(year, a, b)
                        if (parsed != null) return parsed to (a != b)
                    }
                    a in 1..12 && b in 13..31 -> {
                        val parsed = safeLocalDate(year, a, b)
                        if (parsed != null) return parsed to false
                    }
                    b in 1..12 && a in 13..31 -> {
                        val parsed = safeLocalDate(year, b, a)
                        if (parsed != null) return parsed to false
                    }
                }
            }
        }
        return null to false
    }

    private fun extractTotalAmountMinor(
        lines: List<String>,
        currency: CurrencyCode,
    ): Pair<Long?, Boolean> {
        // Scan bottom-up for explicit TOTAL / GRAND TOTAL / AMOUNT DUE lines.
        for (i in lines.indices.reversed()) {
            val line = lines[i]
            val upper = line.uppercase(Locale.ROOT)
            if (NON_TOTAL_KEYWORDS.any { upper.contains(it) }) continue
            if (TOTAL_KEYWORDS.any { upper.contains(it) }) {
                val tokenOnSameLine = extractLastAmountToken(line)
                val parsedSame = tokenOnSameLine?.let { parsePositiveMinor(it, currency) }
                if (parsedSame != null) return parsedSame to true

                // Sometimes the amount is printed on the very next OCR line.
                val nextLine = lines.getOrNull(i + 1)
                val parsedNext = nextLine?.let(::extractLastAmountToken)?.let { parsePositiveMinor(it, currency) }
                if (parsedNext != null) return parsedNext to true
            }
        }

        // Fallback: largest positive monetary value on the receipt, marked uncertain.
        val allAmounts = lines.mapNotNull { extractLastAmountToken(it)?.let { tok -> parsePositiveMinor(tok, currency) } }
        val max = allAmounts.maxOrNull()
        return max to false
    }

    private fun extractItems(
        lines: List<String>,
        currency: CurrencyCode,
    ): List<ParsedReceiptItemDraft> {
        val result = mutableListOf<ParsedReceiptItemDraft>()
        for (line in lines) {
            val upper = line.uppercase(Locale.ROOT)
            if (ITEM_SKIP_KEYWORDS.any { upper.contains(it) }) continue
            if (ISO_DATE_REGEX.containsMatchIn(line) || NUMERIC_DATE_REGEX.containsMatchIn(line)) continue

            // Pattern A: "<qty> x <item name> <line/unit price>" or "<qty>x <item name> <price>"
            val matchA = QTY_PREFIX_ITEM_REGEX.matchEntire(line)
            if (matchA != null) {
                val qtyRaw = matchA.groupValues[1]
                val name = matchA.groupValues[2].trim()
                val priceRaw = matchA.groupValues[3]
                val qty = ReceiptQuantity.parseOrNull(qtyRaw)
                val amountMinor = parsePositiveMinor(priceRaw, currency)
                if (qty != null && amountMinor != null && name.any { it.isLetter() }) {
                    // Derive unit price from line total when qty > 1 (or keep exact when qty == 1).
                    val unitMinor = BigDecimal.valueOf(amountMinor)
                        .divide(qty.value, 0, RoundingMode.HALF_EVEN)
                        .longValueExact()
                    val unitMoney = com.gastosph.app.core.money.Money(unitMinor, currency)
                    result += ParsedReceiptItemDraft(
                        itemName = name,
                        quantityText = qty.storageText,
                        unitPriceText = MoneyFormatter.formatPlainNumber(unitMoney),
                        isUncertain = qty.value.compareTo(BigDecimal.ONE) != 0,
                    )
                    continue
                }
            }

            // Pattern B: "<item name> <qty> @ <unitPrice>"
            val matchB = ITEM_AT_PRICE_REGEX.matchEntire(line)
            if (matchB != null) {
                val name = matchB.groupValues[1].trim()
                val qtyRaw = matchB.groupValues[2]
                val unitPriceRaw = matchB.groupValues[3]
                val qty = ReceiptQuantity.parseOrNull(qtyRaw)
                val unitMinor = parsePositiveMinor(unitPriceRaw, currency)
                if (qty != null && unitMinor != null && name.any { it.isLetter() }) {
                    val unitMoney = com.gastosph.app.core.money.Money(unitMinor, currency)
                    result += ParsedReceiptItemDraft(
                        itemName = name,
                        quantityText = qty.storageText,
                        unitPriceText = MoneyFormatter.formatPlainNumber(unitMoney),
                        isUncertain = false,
                    )
                    continue
                }
            }

            // Pattern C: "<item name> <amount>" (assumes qty = 1)
            val matchC = SIMPLE_ITEM_REGEX.matchEntire(line)
            if (matchC != null) {
                val name = matchC.groupValues[1].trim()
                val priceRaw = matchC.groupValues[2]
                val amountMinor = parsePositiveMinor(priceRaw, currency)
                if (amountMinor != null && name.length >= 2 && name.count { it.isLetter() } >= 2) {
                    val unitMoney = com.gastosph.app.core.money.Money(amountMinor, currency)
                    result += ParsedReceiptItemDraft(
                        itemName = name,
                        quantityText = "1",
                        unitPriceText = MoneyFormatter.formatPlainNumber(unitMoney),
                        isUncertain = false,
                    )
                }
            }
        }
        return result
    }

    private fun computeItemsSumMinor(
        items: List<ParsedReceiptItemDraft>,
        currency: CurrencyCode,
    ): Long? {
        var total = 0L
        for (item in items) {
            val qty = ReceiptQuantity.parseOrNull(item.quantityText) ?: return null
            val unitParsed = MoneyParser.parse(item.unitPriceText, currency, requirePositive = true)
            val unitMoney = (unitParsed as? MoneyParseResult.Success)?.money ?: return null
            val lineTotal = runCatching { qty.computeLineTotal(unitMoney) }.getOrNull() ?: return null
            total = runCatching { Math.addExact(total, lineTotal.amountMinor) }.getOrNull() ?: return null
        }
        return total
    }

    private fun extractLastAmountToken(line: String): String? =
        AMOUNT_TOKEN_REGEX.findAll(line).lastOrNull()?.groupValues?.get(1)

    private fun parsePositiveMinor(token: String, currency: CurrencyCode): Long? =
        when (val result = MoneyParser.parse(token, currency, requirePositive = true)) {
            is MoneyParseResult.Success -> result.money.amountMinor
            is MoneyParseResult.Failure -> null
        }

    private fun safeLocalDate(year: Int?, month: Int?, day: Int?): LocalDate? {
        if (year == null || month == null || day == null) return null
        if (year !in 2000..2100) return null
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    private companion object {
        val STORE_SKIP_KEYWORDS = listOf(
            "OFFICIAL RECEIPT", "SALES INVOICE", "TIN", "VAT", "RECEIPT", "TEL", "PHONE", "WWW.", "HTTP",
        )
        val TOTAL_KEYWORDS = listOf("GRAND TOTAL", "TOTAL DUE", "AMOUNT DUE", "TOTAL PHP", "TOTAL", "NET TOTAL")
        val NON_TOTAL_KEYWORDS = listOf("SUBTOTAL", "SUB-TOTAL", "SUB TOTAL", "VAT", "TAX", "DISCOUNT", "CHANGE", "CASH", "TENDERED", "CARD", "POINTS", "ITEM")
        val ITEM_SKIP_KEYWORDS = listOf(
            "TOTAL", "SUBTOTAL", "SUB-TOTAL", "SUB TOTAL", "VAT", "TAX", "DISCOUNT",
            "CHANGE", "CASH", "TENDERED", "CARD", "VISA", "MASTERCARD", "GCASH", "MAYA",
            "THANK YOU", "OFFICIAL RECEIPT", "INVOICE", "TIN", "CASHIER", "POS", "OR#", "SI#",
        )

        val ISO_DATE_REGEX = Regex("\\b(20\\d{2})[-/](\\d{1,2})[-/](\\d{1,2})\\b")
        val NUMERIC_DATE_REGEX = Regex("\\b(\\d{1,2})[-/](\\d{1,2})[-/](\\d{2,4})\\b")
        val NAMED_MONTH_REGEX = Regex(
            "\\b(?:[A-Za-z]{3,9}\\s+\\d{1,2},?\\s+20\\d{2}|\\d{1,2}\\s+[A-Za-z]{3,9}\\s+20\\d{2})\\b",
        )
        val NAMED_DATE_FORMATTERS: List<DateTimeFormatter> = listOf(
            DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMM d, yyyy").toFormatter(Locale.US),
            DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMM d yyyy").toFormatter(Locale.US),
            DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMMM d, yyyy").toFormatter(Locale.US),
            DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMM yyyy").toFormatter(Locale.US),
            DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d MMMM yyyy").toFormatter(Locale.US),
        )

        val AMOUNT_TOKEN_REGEX = Regex("(?:PHP|USD|EUR|JPY|₱|\\$)?\\s*(\\d{1,3}(?:,\\d{3})*\\.\\d{2}|\\d+\\.\\d{2})(?!\\d)")
        val QTY_PREFIX_ITEM_REGEX = Regex("^(\\d+(?:\\.\\d{1,3})?)\\s*[xX*]\\s+(.+?)\\s+(?:PHP|USD|₱|\\$)?\\s*(\\d{1,3}(?:,\\d{3})*(?:\\.\\d{1,3})?|\\d+(?:\\.\\d{1,3})?)$")
        val ITEM_AT_PRICE_REGEX = Regex("^(.+?)\\s+(\\d+(?:\\.\\d{1,3})?)\\s*@\\s*(?:PHP|USD|₱|\\$)?\\s*(\\d{1,3}(?:,\\d{3})*(?:\\.\\d{1,3})?|\\d+(?:\\.\\d{1,3})?)(?:\\s+.*)?$")
        val SIMPLE_ITEM_REGEX = Regex("^(.+?)\\s+(?:PHP|USD|₱|\\$)?\\s*(\\d{1,3}(?:,\\d{3})*\\.\\d{2}|\\d+\\.\\d{2})$")
    }
}
