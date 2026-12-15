package com.gastosph.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.gastosph.app.data.local.entity.BudgetEntity
import com.gastosph.app.data.local.entity.CategoryEntity
import com.gastosph.app.data.local.entity.ReceiptEntity
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceEntity
import com.gastosph.app.data.local.entity.RecurringScheduleEntity
import com.gastosph.app.data.local.entity.SavingsContributionEntity
import com.gastosph.app.data.local.entity.SavingsGoalEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.WalletEntity

/** Complete snapshot of all 10 Room tables captured inside a single transaction. */
data class RawDatabaseSnapshot(
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val receipts: List<ReceiptEntity>,
    val receiptItems: List<ReceiptItemEntity>,
    val budgets: List<BudgetEntity>,
    val savingsGoals: List<SavingsGoalEntity>,
    val savingsContributions: List<SavingsContributionEntity>,
    val recurringSchedules: List<RecurringScheduleEntity>,
    val recurringOccurrences: List<RecurringOccurrenceEntity>,
)

/**
 * Atomic snapshot export and atomic full-replace restore DAO (spec FR-BKP-005, FR-BKP-009,
 * §11.5, §23, NFR-REL-002).
 */
@Dao
interface BackupDao {

    @Query("SELECT * FROM wallets ORDER BY id ASC")
    suspend fun getAllWallets(): List<WalletEntity>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query("SELECT * FROM transactions ORDER BY id ASC")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM receipts ORDER BY id ASC")
    suspend fun getAllReceipts(): List<ReceiptEntity>

    @Query("SELECT * FROM receipt_items ORDER BY id ASC")
    suspend fun getAllReceiptItems(): List<ReceiptItemEntity>

    @Query("SELECT * FROM budgets ORDER BY id ASC")
    suspend fun getAllBudgets(): List<BudgetEntity>

    @Query("SELECT * FROM savings_goals ORDER BY id ASC")
    suspend fun getAllSavingsGoals(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_contributions ORDER BY id ASC")
    suspend fun getAllSavingsContributions(): List<SavingsContributionEntity>

    @Query("SELECT * FROM recurring_schedules ORDER BY id ASC")
    suspend fun getAllRecurringSchedules(): List<RecurringScheduleEntity>

    @Query("SELECT * FROM recurring_occurrences ORDER BY id ASC")
    suspend fun getAllRecurringOccurrences(): List<RecurringOccurrenceEntity>

    @Transaction
    suspend fun readFullSnapshot(): RawDatabaseSnapshot = RawDatabaseSnapshot(
        wallets = getAllWallets(),
        categories = getAllCategories(),
        transactions = getAllTransactions(),
        receipts = getAllReceipts(),
        receiptItems = getAllReceiptItems(),
        budgets = getAllBudgets(),
        savingsGoals = getAllSavingsGoals(),
        savingsContributions = getAllSavingsContributions(),
        recurringSchedules = getAllRecurringSchedules(),
        recurringOccurrences = getAllRecurringOccurrences(),
    )

    @Query("DELETE FROM recurring_occurrences")
    suspend fun deleteAllRecurringOccurrences()

    @Query("DELETE FROM recurring_schedules")
    suspend fun deleteAllRecurringSchedules()

    @Query("DELETE FROM savings_contributions")
    suspend fun deleteAllSavingsContributions()

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllSavingsGoals()

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()

    @Query("DELETE FROM receipt_items")
    suspend fun deleteAllReceiptItems()

    @Query("DELETE FROM receipts")
    suspend fun deleteAllReceipts()

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Query("DELETE FROM wallets")
    suspend fun deleteAllWallets()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWallets(items: List<WalletEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactions(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReceipts(items: List<ReceiptEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReceiptItems(items: List<ReceiptItemEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBudgets(items: List<BudgetEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSavingsGoals(items: List<SavingsGoalEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSavingsContributions(items: List<SavingsContributionEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecurringSchedules(items: List<RecurringScheduleEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecurringOccurrences(items: List<RecurringOccurrenceEntity>)

    /**
     * Atomically replaces every table inside a single SQLite transaction.
     * Any constraint or I/O failure rolls back the entire database to its prior state.
     */
    @Transaction
    suspend fun replaceAllTablesAtomically(snapshot: RawDatabaseSnapshot) {
        // Delete child tables first to satisfy all RESTRICT foreign keys.
        deleteAllRecurringOccurrences()
        deleteAllRecurringSchedules()
        deleteAllSavingsContributions()
        deleteAllSavingsGoals()
        deleteAllBudgets()
        deleteAllReceiptItems()
        deleteAllReceipts()
        deleteAllTransactions()
        deleteAllCategories()
        deleteAllWallets()

        // Insert parent tables first to satisfy all foreign keys.
        insertWallets(snapshot.wallets)
        insertCategories(snapshot.categories)
        insertTransactions(snapshot.transactions)
        insertReceipts(snapshot.receipts)
        insertReceiptItems(snapshot.receiptItems)
        insertBudgets(snapshot.budgets)
        insertSavingsGoals(snapshot.savingsGoals)
        insertSavingsContributions(snapshot.savingsContributions)
        insertRecurringSchedules(snapshot.recurringSchedules)
        insertRecurringOccurrences(snapshot.recurringOccurrences)
    }
}
