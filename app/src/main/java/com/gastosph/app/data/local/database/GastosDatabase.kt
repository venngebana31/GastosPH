package com.gastosph.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.gastosph.app.data.local.converter.GastosTypeConverters
import com.gastosph.app.data.local.dao.BackupDao
import com.gastosph.app.data.local.dao.BudgetDao
import com.gastosph.app.data.local.dao.CategoryDao
import com.gastosph.app.data.local.dao.ReceiptDao
import com.gastosph.app.data.local.dao.RecurringDao
import com.gastosph.app.data.local.dao.SavingsGoalDao
import com.gastosph.app.data.local.dao.TransactionDao
import com.gastosph.app.data.local.dao.WalletDao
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

/**
 * Local Room database — the single source of truth for all financial records (spec §18.2).
 *
 * Encrypted at rest via SQLCipher in production ([DatabaseModule]). Schema JSON files are
 * exported to `app/schemas/` and tracked in Git for tested, non-destructive migrations (§26).
 */
@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        ReceiptEntity::class,
        ReceiptItemEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        SavingsContributionEntity::class,
        RecurringScheduleEntity::class,
        RecurringOccurrenceEntity::class,
    ],
    version = GastosDatabase.SCHEMA_VERSION,
    exportSchema = true,
)
@TypeConverters(GastosTypeConverters::class)
abstract class GastosDatabase : RoomDatabase() {

    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun recurringDao(): RecurringDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val DATABASE_NAME = "gastosph.db"
        const val SCHEMA_VERSION = 1
    }
}
