package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gastosph.app.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(budget: BudgetEntity): Long

    @Update
    suspend fun update(budget: BudgetEntity)

    @Delete
    suspend fun delete(budget: BudgetEntity)

    @Query("SELECT * FROM budgets WHERE id = :budgetId")
    suspend fun getById(budgetId: Long): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE is_archived = 0 ORDER BY end_date DESC, name ASC")
    fun observeActiveBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY is_archived ASC, end_date DESC, name ASC")
    fun observeAllBudgets(): Flow<List<BudgetEntity>>

    @Query("UPDATE budgets SET is_archived = :isArchived, updated_at = :updatedAt WHERE id = :budgetId")
    suspend fun setArchived(budgetId: Long, isArchived: Boolean, updatedAt: Long)

    /**
     * Calculates budget spending from eligible expense transactions (spec §24.2, FR-BUD-004,
     * FR-BUD-007):
     * - Active (`is_trashed = 0`) `EXPENSE` transactions only.
     * - Strictly matching [currencyCode] (never mixes incompatible currencies).
     * - Within `[startInclusiveMillis, endExclusiveMillis)` derived from the budget's
     *   inclusive local start/end dates.
     * - Optionally filtered by [categoryId] and/or [walletId].
     */
    @Query(
        """
        SELECT COALESCE(SUM(amount_minor), 0)
        FROM transactions
        WHERE is_trashed = 0
          AND type = 'EXPENSE'
          AND currency_code = :currencyCode
          AND occurred_at >= :startInclusiveMillis
          AND occurred_at < :endExclusiveMillis
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:walletId IS NULL OR wallet_id = :walletId)
        """,
    )
    suspend fun getSpentMinor(
        currencyCode: String,
        startInclusiveMillis: Long,
        endExclusiveMillis: Long,
        categoryId: Long?,
        walletId: Long?,
    ): Long

    @Query(
        """
        SELECT COALESCE(SUM(amount_minor), 0)
        FROM transactions
        WHERE is_trashed = 0
          AND type = 'EXPENSE'
          AND currency_code = :currencyCode
          AND occurred_at >= :startInclusiveMillis
          AND occurred_at < :endExclusiveMillis
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:walletId IS NULL OR wallet_id = :walletId)
        """,
    )
    fun observeSpentMinor(
        currencyCode: String,
        startInclusiveMillis: Long,
        endExclusiveMillis: Long,
        categoryId: Long?,
        walletId: Long?,
    ): Flow<Long>
}
