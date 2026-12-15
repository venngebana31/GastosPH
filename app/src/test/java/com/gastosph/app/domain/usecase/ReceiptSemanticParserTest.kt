package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.domain.model.ReceiptField
import com.gastosph.app.domain.model.ReceiptQuantity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReceiptSemanticParserTest {

    private val parser = ReceiptSemanticParser()

    @Test
    fun `parses store name, date, items, and grand total while skipping non-item footer lines`() {
        val ocrLines = listOf(
            "OFFICIAL RECEIPT",
            "MANILA COFFEE ROASTERS",
            "TIN: 123-456-789-000",
            "Date: 2026-12-15",
            "2 x Iced Latte 300.00",
            "Croissant 125.50",
            "SUBTOTAL 425.50",
            "VAT 12% 45.59",
            "GRAND TOTAL PHP 425.50",
            "CASH 500.00",
            "CHANGE 74.50",
            "THANK YOU",
        )

        val draft = parser.parse(ocrLines, CurrencyCode.PHP)

        assertEquals("MANILA COFFEE ROASTERS", draft.storeName)
        assertEquals(LocalDate.of(2026, 12, 15), draft.purchaseDate)
        assertEquals("425.50", draft.totalAmountText)
        assertEquals(2, draft.items.size)

        assertEquals("Iced Latte", draft.items[0].itemName)
        assertEquals("2", draft.items[0].quantityText)
        assertEquals("150.00", draft.items[0].unitPriceText)

        assertEquals("Croissant", draft.items[1].itemName)
        assertEquals("1", draft.items[1].quantityText)
        assertEquals("125.50", draft.items[1].unitPriceText)

        assertFalse(ReceiptField.STORE_NAME in draft.uncertainFields)
        assertFalse(ReceiptField.PURCHASE_DATE in draft.uncertainFields)
        assertFalse(ReceiptField.TOTAL_AMOUNT in draft.uncertainFields)
    }

    @Test
    fun `flags uncertain fields and warnings on empty or ambiguous OCR output`() {
        val emptyDraft = parser.parse(emptyList(), CurrencyCode.PHP)
        assertTrue(ReceiptField.STORE_NAME in emptyDraft.uncertainFields)
        assertTrue(ReceiptField.PURCHASE_DATE in emptyDraft.uncertainFields)
        assertTrue(ReceiptField.TOTAL_AMOUNT in emptyDraft.uncertainFields)
        assertTrue(emptyDraft.warnings.isNotEmpty())

        val ambiguousDateDraft = parser.parse(
            listOf("Corner Bakery", "05/06/2026", "Bread 80.00", "TOTAL 80.00"),
            CurrencyCode.PHP,
        )
        assertTrue(ReceiptField.PURCHASE_DATE in ambiguousDateDraft.uncertainFields)
        assertEquals("80.00", ambiguousDateDraft.totalAmountText)
    }

    @Test
    fun `receipt quantity validates up to 3 decimals and uses HALF_EVEN rounding for line totals`() {
        assertNull(ReceiptQuantity.parseOrNull("0"))
        assertNull(ReceiptQuantity.parseOrNull("-1"))
        assertNull(ReceiptQuantity.parseOrNull("1.2345"))

        val qty = ReceiptQuantity.parseOrNull("1.500")!!
        assertEquals("1.5", qty.storageText)
        // 1.5 * PHP 0.03 (3 minor) = 4.5 minor -> HALF_EVEN rounds to 4 minor
        assertEquals(
            Money(4L, CurrencyCode.PHP),
            qty.computeLineTotal(Money(3L, CurrencyCode.PHP)),
        )
        // 1.5 * PHP 0.05 (5 minor) = 7.5 minor -> HALF_EVEN rounds to 8 minor
        assertEquals(
            Money(8L, CurrencyCode.PHP),
            qty.computeLineTotal(Money(5L, CurrencyCode.PHP)),
        )
    }
}
