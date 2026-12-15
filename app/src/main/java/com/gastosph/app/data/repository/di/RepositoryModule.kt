package com.gastosph.app.data.repository.di

import com.gastosph.app.data.backup.BackupRepositoryImpl
import com.gastosph.app.data.repository.BudgetRepositoryImpl
import com.gastosph.app.data.repository.CategoryRepositoryImpl
import com.gastosph.app.data.repository.ReceiptRepositoryImpl
import com.gastosph.app.data.repository.RecurringRepositoryImpl
import com.gastosph.app.data.repository.SavingsGoalRepositoryImpl
import com.gastosph.app.data.repository.SecurityAuthRepositoryImpl
import com.gastosph.app.data.repository.TransactionRepositoryImpl
import com.gastosph.app.data.repository.WalletRepositoryImpl
import com.gastosph.app.domain.repository.BackupRepository
import com.gastosph.app.domain.repository.BudgetRepository
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.ReceiptRepository
import com.gastosph.app.domain.repository.RecurringRepository
import com.gastosph.app.domain.repository.SavingsGoalRepository
import com.gastosph.app.domain.repository.SecurityAuthRepository
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindWalletRepository(impl: WalletRepositoryImpl): WalletRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindBudgetRepository(impl: BudgetRepositoryImpl): BudgetRepository

    @Binds
    @Singleton
    abstract fun bindSavingsGoalRepository(impl: SavingsGoalRepositoryImpl): SavingsGoalRepository

    @Binds
    @Singleton
    abstract fun bindReceiptRepository(impl: ReceiptRepositoryImpl): ReceiptRepository

    @Binds
    @Singleton
    abstract fun bindRecurringRepository(impl: RecurringRepositoryImpl): RecurringRepository

    @Binds
    @Singleton
    abstract fun bindSecurityAuthRepository(impl: SecurityAuthRepositoryImpl): SecurityAuthRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository
}
