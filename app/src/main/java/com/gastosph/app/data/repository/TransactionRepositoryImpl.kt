package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.files.ReceiptImageStorage
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.data.local.dao.CategoryDao
import com.gastosph.app.data.local.dao.ReceiptDao
import com.gastosph.app.data.local.dao.TransactionDao
import com.gastosph.app.data.local.dao.WalletDao
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.mapper.toDomain
import com.gastosph.app.data.mapper.toEntity
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.repository.TransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao,
    private val receiptDao: ReceiptDao,
    private val walletDao: WalletDao,
    private val categoryDao: CategoryDao,
    private val receiptImageStorage: ReceiptImageStorage,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : TransactionRepository {

    override fun observeActiveTransactions(): Flow<List<Transaction>> =
        combineTransactions(transactionDao.observeActiveTransactions())

    override fun observeTrashedTransactions(): Flow<List<Transaction>> =
        combineTransactions(transactionDao.observeTrashedTransactions())

    override fun observeTransactionById(transactionId: Long): Flow<Transaction?> =
        combine(
            transactionDao.observeWithReceiptById(transactionId),
            walletDao.observeAllWallets(),
            categoryDao.observeAll(),
        ) { withReceipt, wallets, categories ->
            val entity = withReceipt?.transaction ?: return@combine null
            val walletName = wallets.firstOrNull { it.id == entity.walletId }?.name ?: "Wallet"
            val categoryName = entity.categoryId?.let { id ->
                categories.firstOrNull { it.id == id }?.name
            }
            entity.toDomain(
                walletName = walletName,
                categoryName = categoryName,
                hasReceipt = withReceipt.receiptWithItems != null,
            )
        }.flowOn(ioDispatcher)

    override suspend fun getTransactionById(transactionId: Long): Transaction? =
        withContext(ioDispatcher) {
            val withReceipt = transactionDao.getWithReceiptById(transactionId) ?: return@withContext null
            val entity = withReceipt.transaction
            val walletName = walletDao.getById(entity.walletId)?.name ?: "Wallet"
            val categoryName = entity.categoryId?.let { categoryDao.getById(it)?.name }
            entity.toDomain(
                walletName = walletName,
                categoryName = categoryName,
                hasReceipt = withReceipt.receiptWithItems != null,
            )
        }

    override suspend fun createTransaction(
        walletId: Long,
        categoryId: Long?,
        kind: TransactionKind,
        amountMinor: Long,
        currency: CurrencyCode,
        description: String?,
        occurredAtEpochMillis: Long,
        timestampMillis: Long,
    ): Long = withContext(ioDispatcher) {
        transactionDao.insert(
            TransactionEntity(
                walletId = walletId,
                categoryId = categoryId,
                type = kind.toEntity(),
                amountMinor = amountMinor,
                currencyCode = currency.code,
                description = description,
                occurredAt = occurredAtEpochMillis,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
                isTrashed = false,
                trashedAt = null,
            ),
        )
    }

    override suspend fun updateTransaction(
        transactionId: Long,
        walletId: Long,
        categoryId: Long?,
        kind: TransactionKind,
        amountMinor: Long,
        currency: CurrencyCode,
        description: String?,
        occurredAtEpochMillis: Long,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        val existing = transactionDao.getById(transactionId)
            ?: throw IllegalArgumentException("Transaction $transactionId not found")
        transactionDao.update(
            existing.copy(
                walletId = walletId,
                categoryId = categoryId,
                type = kind.toEntity(),
                amountMinor = amountMinor,
                currencyCode = currency.code,
                description = description,
                occurredAt = occurredAtEpochMillis,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun moveToTrash(
        transactionId: Long,
        trashedAtEpochMillis: Long,
    ): Boolean = withContext(ioDispatcher) {
        transactionDao.moveToTrash(transactionId, trashedAtEpochMillis) > 0
    }

    override suspend fun restoreFromTrash(
        transactionId: Long,
        restoredAtEpochMillis: Long,
    ): Boolean = withContext(ioDispatcher) {
        transactionDao.restoreFromTrash(transactionId, restoredAtEpochMillis) > 0
    }

    override suspend fun deletePermanently(transactionId: Long): Boolean =
        withContext(ioDispatcher) {
            // OD-012: Delete associated private receipt image ONLY on permanent deletion.
            val imagePath = receiptDao.getReceiptWithItemsByTransactionId(transactionId)
                ?.receipt
                ?.imageRelativePath
            val deleted = transactionDao.deletePermanently(transactionId) > 0
            if (deleted) {
                receiptImageStorage.deletePermanentImage(imagePath)
            }
            deleted
        }

    private fun combineTransactions(
        source: Flow<List<TransactionEntity>>,
    ): Flow<List<Transaction>> = combine(
        source,
        walletDao.observeAllWallets(),
        categoryDao.observeAll(),
        transactionDao.observeReceiptTransactionIds(),
    ) { entities, wallets, categories, receiptTxnIds ->
        val walletNames = wallets.associate { it.id to it.name }
        val categoryNames = categories.associate { it.id to it.name }
        val receiptSet = receiptTxnIds.toHashSet()
        entities.map { entity ->
            entity.toDomain(
                walletName = walletNames[entity.walletId] ?: "Wallet",
                categoryName = entity.categoryId?.let(categoryNames::get),
                hasReceipt = entity.id in receiptSet,
            )
        }
    }.flowOn(ioDispatcher)
}
