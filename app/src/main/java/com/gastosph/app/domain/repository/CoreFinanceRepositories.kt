package com.gastosph.app.domain.repository

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import kotlinx.coroutines.flow.Flow

interface WalletRepository {
    fun observeWallets(includeArchived: Boolean = false): Flow<List<Wallet>>
    suspend fun getWalletById(walletId: Long): Wallet?
    suspend fun countTransactions(walletId: Long): Int
    suspend fun createWallet(
        name: String,
        kind: WalletKind,
        currency: CurrencyCode,
        openingBalanceMinor: Long,
        description: String?,
        timestampMillis: Long,
    ): Long

    suspend fun updateWallet(
        walletId: Long,
        name: String,
        kind: WalletKind,
        currency: CurrencyCode,
        openingBalanceMinor: Long,
        description: String?,
        timestampMillis: Long,
    )

    suspend fun setArchived(walletId: Long, isArchived: Boolean, timestampMillis: Long)
    suspend fun deleteWallet(walletId: Long)
}

interface CategoryRepository {
    fun observeCategories(includeArchived: Boolean = false): Flow<List<Category>>
    fun observeActiveCategoriesByKind(kind: CategoryKind): Flow<List<Category>>
    suspend fun getCategoryById(categoryId: Long): Category?
    suspend fun countTransactions(categoryId: Long): Int
    suspend fun createCategory(
        name: String,
        kind: CategoryKind,
        iconKey: String?,
        colorKey: String?,
        timestampMillis: Long,
    ): Long

    suspend fun updateCategory(
        categoryId: Long,
        name: String,
        iconKey: String?,
        colorKey: String?,
        timestampMillis: Long,
    )

    suspend fun setArchived(categoryId: Long, isArchived: Boolean, timestampMillis: Long)
    suspend fun deleteCategory(categoryId: Long)
}

interface TransactionRepository {
    fun observeActiveTransactions(): Flow<List<Transaction>>
    fun observeTrashedTransactions(): Flow<List<Transaction>>
    fun observeTransactionById(transactionId: Long): Flow<Transaction?>
    suspend fun getTransactionById(transactionId: Long): Transaction?

    suspend fun createTransaction(
        walletId: Long,
        categoryId: Long?,
        kind: TransactionKind,
        amountMinor: Long,
        currency: CurrencyCode,
        description: String?,
        occurredAtEpochMillis: Long,
        timestampMillis: Long,
    ): Long

    suspend fun updateTransaction(
        transactionId: Long,
        walletId: Long,
        categoryId: Long?,
        kind: TransactionKind,
        amountMinor: Long,
        currency: CurrencyCode,
        description: String?,
        occurredAtEpochMillis: Long,
        timestampMillis: Long,
    )

    suspend fun moveToTrash(transactionId: Long, trashedAtEpochMillis: Long): Boolean
    suspend fun restoreFromTrash(transactionId: Long, restoredAtEpochMillis: Long): Boolean
    suspend fun deletePermanently(transactionId: Long): Boolean
}
