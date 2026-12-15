package com.gastosph.app.domain.repository

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.domain.model.Receipt
import com.gastosph.app.domain.model.ReceiptQuantity
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.LocalDate

data class NewReceiptItemInput(
    val itemName: String,
    val quantity: ReceiptQuantity,
    val unitPriceMinor: Long,
)

interface ReceiptRepository {
    fun observeReceiptForTransaction(transactionId: Long): Flow<Receipt?>
    suspend fun getReceiptForTransaction(transactionId: Long): Receipt?

    /**
     * Promotes [stagingImageFile] (if present) into private permanent storage and
     * atomically persists one expense transaction, one receipt record, and its
     * descriptive receipt items (spec §11.3, §23, FR-RCP-009..012).
     *
     * Cleans up any promoted image file if the database transaction fails.
     */
    suspend fun saveExpenseWithReceiptAtomically(
        walletId: Long,
        categoryId: Long?,
        totalAmountMinor: Long,
        currency: CurrencyCode,
        description: String?,
        occurredAtEpochMillis: Long,
        storeName: String?,
        purchaseDate: LocalDate?,
        stagingImageFile: File?,
        items: List<NewReceiptItemInput>,
        timestampMillis: Long,
    ): Long
}
