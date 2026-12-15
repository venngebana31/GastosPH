package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gastosph.app.data.local.entity.ReceiptEntity
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.TransactionType
import com.gastosph.app.data.local.relation.TransactionWithReceipt
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :transactionId")
    suspend fun getById(transactionId: Long): TransactionEntity?

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :transactionId")
    suspend fun getWithReceiptById(transactionId: Long): TransactionWithReceipt?

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :transactionId")
    fun observeWithReceiptById(transactionId: Long): Flow<TransactionWithReceipt?>

    @Query("SELECT * FROM transactions WHERE is_trashed = 0 ORDER BY occurred_at DESC, id DESC")
    fun observeActiveTransactions(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE is_trashed = 0 AND wallet_id = :walletId
        ORDER BY occurred_at DESC, id DESC
        """,
    )
    fun observeActiveByWallet(walletId: Long): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE is_trashed = 0
          AND occurred_at >= :startInclusiveMillis
          AND occurred_at < :endExclusiveMillis
        ORDER BY occurred_at DESC, id DESC
        """,
    )
    fun observeActiveInRange(
        startInclusiveMillis: Long,
        endExclusiveMillis: Long,
    ): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE is_trashed = 1 ORDER BY trashed_at DESC, id DESC")
    fun observeTrashedTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT transaction_id FROM receipts")
    fun observeReceiptTransactionIds(): Flow<List<Long>>

    /** Soft-delete: keeps transaction, receipt, and receipt items intact (FR-TRASH-001, FR-TRASH-004). */
    @Query(
        """
        UPDATE transactions
        SET is_trashed = 1, trashed_at = :trashedAt, updated_at = :trashedAt
        WHERE id = :transactionId AND is_trashed = 0
        """,
    )
    suspend fun moveToTrash(transactionId: Long, trashedAt: Long): Int

    /** Restore soft-deleted transaction and its linked receipt state (FR-TRASH-002, FR-TRASH-004). */
    @Query(
        """
        UPDATE transactions
        SET is_trashed = 0, trashed_at = NULL, updated_at = :restoredAt
        WHERE id = :transactionId AND is_trashed = 1
        """,
    )
    suspend fun restoreFromTrash(transactionId: Long, restoredAt: Long): Int

    /** Explicit permanent deletion (FR-TRASH-005). Cascades to receipt and receipt items. */
    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deletePermanently(transactionId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReceiptItems(items: List<ReceiptItemEntity>): List<Long>

    /**
     * Atomically saves one expense transaction together with its 1-to-1 receipt and
     * descriptive receipt items (spec §23, FR-RCP-009, FR-RCP-010, FR-RCP-011).
     *
     * Validates that the transaction is an [TransactionType.EXPENSE] with positive amount
     * and matching currency.
     */
    @Transaction
    suspend fun insertExpenseWithReceiptAndItems(
        expense: TransactionEntity,
        receipt: ReceiptEntity,
        items: List<ReceiptItemEntity>,
    ): Long {
        require(expense.type == TransactionType.EXPENSE) {
            "A receipt can only be associated with an EXPENSE transaction (FR-RCP-009)"
        }
        require(expense.amountMinor > 0L) { "Expense amount must be positive" }
        require(receipt.currencyCode == expense.currencyCode) {
            "Receipt currency (${receipt.currencyCode}) must match expense currency (${expense.currencyCode})"
        }
        val transactionId = insert(expense)
        val receiptId = insertReceipt(receipt.copy(transactionId = transactionId))
        if (items.isNotEmpty()) {
            insertReceiptItems(items.map { it.copy(receiptId = receiptId) })
        }
        return transactionId
    }

    /**
     * Sums active transactions of [type] in a single [currencyCode] over a half-open
     * epoch range `[startInclusiveMillis, endExclusiveMillis)` (spec §19.2, FR-REP-008).
     */
    @Query(
        """
        SELECT COALESCE(SUM(amount_minor), 0)
        FROM transactions
        WHERE is_trashed = 0
          AND type = :type
          AND currency_code = :currencyCode
          AND occurred_at >= :startInclusiveMillis
          AND occurred_at < :endExclusiveMillis
        """,
    )
    suspend fun sumActiveMinorByTypeAndCurrency(
        type: TransactionType,
        currencyCode: String,
        startInclusiveMillis: Long,
        endExclusiveMillis: Long,
    ): Long
}
