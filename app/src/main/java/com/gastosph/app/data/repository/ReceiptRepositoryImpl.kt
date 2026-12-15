package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.files.ReceiptImageStorage
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.data.local.dao.ReceiptDao
import com.gastosph.app.data.local.dao.TransactionDao
import com.gastosph.app.data.local.entity.ReceiptEntity
import com.gastosph.app.data.local.entity.ReceiptItemEntity
import com.gastosph.app.data.local.entity.TransactionEntity
import com.gastosph.app.data.local.entity.TransactionType
import com.gastosph.app.data.mapper.toDomain
import com.gastosph.app.domain.model.Receipt
import com.gastosph.app.domain.repository.NewReceiptItemInput
import com.gastosph.app.domain.repository.ReceiptRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReceiptRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao,
    private val receiptDao: ReceiptDao,
    private val receiptImageStorage: ReceiptImageStorage,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ReceiptRepository {

    override fun observeReceiptForTransaction(transactionId: Long): Flow<Receipt?> =
        receiptDao.observeReceiptWithItemsByTransactionId(transactionId)
            .map { it?.toDomain() }
            .flowOn(ioDispatcher)

    override suspend fun getReceiptForTransaction(transactionId: Long): Receipt? =
        withContext(ioDispatcher) {
            receiptDao.getReceiptWithItemsByTransactionId(transactionId)?.toDomain()
        }

    override suspend fun saveExpenseWithReceiptAtomically(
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
    ): Long = withContext(ioDispatcher) {
        val promotedRelativePath = stagingImageFile?.takeIf { it.exists() }?.let {
            receiptImageStorage.promoteStagingToPermanent(it)
        }

        val expenseEntity = TransactionEntity(
            walletId = walletId,
            categoryId = categoryId,
            type = TransactionType.EXPENSE,
            amountMinor = totalAmountMinor,
            currencyCode = currency.code,
            description = description,
            occurredAt = occurredAtEpochMillis,
            createdAt = timestampMillis,
            updatedAt = timestampMillis,
            isTrashed = false,
            trashedAt = null,
        )
        val receiptEntity = ReceiptEntity(
            transactionId = 0L, // Populated inside Room @Transaction
            storeName = storeName,
            purchaseDate = purchaseDate,
            totalAmountMinor = totalAmountMinor,
            currencyCode = currency.code,
            imageRelativePath = promotedRelativePath,
            createdAt = timestampMillis,
            updatedAt = timestampMillis,
        )
        val itemEntities = items.map { item ->
            ReceiptItemEntity(
                receiptId = 0L, // Populated inside Room @Transaction
                itemName = item.itemName,
                quantity = item.quantity.storageText,
                unitPriceMinor = item.unitPriceMinor,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
            )
        }

        try {
            transactionDao.insertExpenseWithReceiptAndItems(
                expense = expenseEntity,
                receipt = receiptEntity,
                items = itemEntities,
            )
        } catch (t: Throwable) {
            // Roll back promoted image file if the database transaction fails (NFR-REL-001).
            receiptImageStorage.deletePermanentImage(promotedRelativePath)
            throw t
        }
    }
}
