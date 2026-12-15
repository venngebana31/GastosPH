package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gastosph.app.data.local.entity.ReceiptEntity
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.relation.ReceiptWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceiptDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Update
    suspend fun updateReceipt(receipt: ReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<ReceiptItemEntity>): List<Long>

    @Query("DELETE FROM receipt_items WHERE receipt_id = :receiptId")
    suspend fun deleteItemsByReceiptId(receiptId: Long)

    @Query("DELETE FROM receipts WHERE id = :receiptId")
    suspend fun deleteReceiptById(receiptId: Long)

    @Transaction
    @Query("SELECT * FROM receipts WHERE transaction_id = :transactionId")
    suspend fun getReceiptWithItemsByTransactionId(transactionId: Long): ReceiptWithItems?

    @Transaction
    @Query("SELECT * FROM receipts WHERE transaction_id = :transactionId")
    fun observeReceiptWithItemsByTransactionId(transactionId: Long): Flow<ReceiptWithItems?>

    /** Atomically replaces a receipt's metadata and line items after user edits. */
    @Transaction
    suspend fun updateReceiptAndItems(
        receipt: ReceiptEntity,
        items: List<ReceiptItemEntity>,
    ) {
        updateReceipt(receipt)
        deleteItemsByReceiptId(receipt.id)
        if (items.isNotEmpty()) {
            insertItems(items.map { it.copy(receiptId = receipt.id) })
        }
    }
}
