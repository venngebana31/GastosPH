package com.gastosph.app.domain.model

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * The six and ONLY six approved receipt data types (spec FR-RCP-003).
 * No unapproved fields (tax, subtotal, discount, card, cashier, address) are extracted.
 */
enum class ReceiptField {
    STORE_NAME,
    PURCHASE_DATE,
    ITEM_NAME,
    QUANTITY,
    UNIT_PRICE,
    TOTAL_AMOUNT,
}

/**
 * Exact decimal quantity up to 3 fractional digits backed by [BigDecimal] (OD-013, §21.10).
 * Never uses binary floating-point types.
 */
@JvmInline
value class ReceiptQuantity private constructor(
    val value: BigDecimal,
) {
    /** Canonical plain string stored in Room (e.g. "1", "2.5", "0.75"). */
    val storageText: String
        get() = value.stripTrailingZeros().toPlainString()

    /**
     * Computes the descriptive line total (`quantity * unitPrice`) using `HALF_EVEN`
     * rounding to the currency's minor units (OD-013).
     *
     * Note: Descriptive aid only — receipt items never impact wallet balances (FR-RCP-011).
     */
    fun computeLineTotal(unitPrice: Money): Money {
        val exactMinor = BigDecimal.valueOf(unitPrice.amountMinor)
            .multiply(value)
            .setScale(0, RoundingMode.HALF_EVEN)
        val minorLong = exactMinor.longValueExact()
        return Money(minorLong, unitPrice.currency)
    }

    companion object {
        const val MAX_DECIMAL_PLACES = 3
        val ONE: ReceiptQuantity = ReceiptQuantity(BigDecimal.ONE)
        private val QUANTITY_REGEX = Regex("^\\d+(\\.\\d{1,$MAX_DECIMAL_PLACES})?$")

        fun parseOrNull(raw: String): ReceiptQuantity? {
            val cleaned = raw.trim()
            if (!QUANTITY_REGEX.matches(cleaned)) return null
            val decimal = runCatching { BigDecimal(cleaned) }.getOrNull() ?: return null
            if (decimal <= BigDecimal.ZERO) return null
            return ReceiptQuantity(decimal.stripTrailingZeros())
        }
    }
}

/** Descriptive line item attached to a [Receipt] (never an independent wallet transaction). */
data class ReceiptItem(
    val id: Long,
    val receiptId: Long,
    val itemName: String,
    val quantity: ReceiptQuantity,
    val unitPrice: Money,
) {
    val lineTotal: Money
        get() = quantity.computeLineTotal(unitPrice)
}

/** Receipt metadata linked 1-to-1 with a single expense [Transaction] (FR-RCP-009..012). */
data class Receipt(
    val id: Long,
    val transactionId: Long,
    val storeName: String?,
    val purchaseDate: LocalDate?,
    val totalAmount: Money,
    val imageRelativePath: String?,
    val items: List<ReceiptItem>,
) {
    /** Validation-aid sum of descriptive item line totals (§24.4). */
    fun itemsTotal(currency: CurrencyCode = totalAmount.currency): Money =
        Money.sum(currency, items.map { it.lineTotal })
}

/** Editable line-item draft produced by OCR semantic parsing before user confirmation. */
data class ParsedReceiptItemDraft(
    val itemName: String,
    val quantityText: String,
    val unitPriceText: String,
    val isUncertain: Boolean = false,
)

/**
 * Editable receipt draft containing ONLY the 6 approved fields plus explicit uncertainty
 * signals so uncertain OCR output is never treated as verified (FR-RCP-003, FR-RCP-014).
 */
data class ParsedReceiptDraft(
    val storeName: String = "",
    val purchaseDate: LocalDate? = null,
    val totalAmountText: String = "",
    val items: List<ParsedReceiptItemDraft> = emptyList(),
    val uncertainFields: Set<ReceiptField> = emptySet(),
    val warnings: List<String> = emptyList(),
)
