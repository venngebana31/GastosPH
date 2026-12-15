package com.gastosph.app.data.local.database

import android.content.Context
import androidx.room.Room
import com.gastosph.app.core.security.DatabaseKeyManager
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.data.local.dao.BackupDao
import com.gastosph.app.data.local.dao.BudgetDao
import com.gastosph.app.data.local.dao.CategoryDao
import com.gastosph.app.data.local.dao.ReceiptDao
import com.gastosph.app.data.local.dao.RecurringDao
import com.gastosph.app.data.local.dao.SavingsGoalDao
import com.gastosph.app.data.local.dao.TransactionDao
import com.gastosph.app.data.local.dao.WalletDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

/**
 * Provides the SQLCipher-encrypted [GastosDatabase] and its DAOs (spec §12.4, §18.1, OD-015).
 *
 * The database is encrypted from first creation using a random 256-bit key wrapped by
 * Android Keystore ([DatabaseKeyManager]). Destructive migrations are never enabled.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideGastosDatabase(
        @ApplicationContext context: Context,
        databaseKeyManager: DatabaseKeyManager,
        clockProvider: ClockProvider,
    ): GastosDatabase {
        System.loadLibrary("sqlcipher")
        val passphraseBytes = databaseKeyManager.getOrCreatePassphraseBytes()
        val openHelperFactory = SupportOpenHelperFactory(passphraseBytes)
        return Room.databaseBuilder(
            context,
            GastosDatabase::class.java,
            GastosDatabase.DATABASE_NAME,
        )
            .openHelperFactory(openHelperFactory)
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(DefaultCategorySeederCallback(clockProvider::nowEpochMillis))
            .build()
    }

    @Provides
    fun provideWalletDao(db: GastosDatabase): WalletDao = db.walletDao()

    @Provides
    fun provideCategoryDao(db: GastosDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTransactionDao(db: GastosDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideReceiptDao(db: GastosDatabase): ReceiptDao = db.receiptDao()

    @Provides
    fun provideBudgetDao(db: GastosDatabase): BudgetDao = db.budgetDao()

    @Provides
    fun provideSavingsGoalDao(db: GastosDatabase): SavingsGoalDao = db.savingsGoalDao()

    @Provides
    fun provideRecurringDao(db: GastosDatabase): RecurringDao = db.recurringDao()

    @Provides
    fun provideBackupDao(db: GastosDatabase): BackupDao = db.backupDao()
}
