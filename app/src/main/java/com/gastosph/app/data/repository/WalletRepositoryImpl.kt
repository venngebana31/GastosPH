package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.data.local.dao.WalletDao
import com.gastosph.app.data.local.entity.WalletEntity
import com.gastosph.app.data.mapper.toDomain
import com.gastosph.app.data.mapper.toEntity
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletRepositoryImpl @Inject constructor(
    private val walletDao: WalletDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : WalletRepository {

    override fun observeWallets(includeArchived: Boolean): Flow<List<Wallet>> =
        walletDao.observeWalletsWithBalance(includeArchived = includeArchived)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override suspend fun getWalletById(walletId: Long): Wallet? = withContext(ioDispatcher) {
        walletDao.getWalletWithBalance(walletId)?.toDomain()
    }

    override suspend fun countTransactions(walletId: Long): Int = withContext(ioDispatcher) {
        walletDao.countTransactionsForWallet(walletId)
    }

    override suspend fun createWallet(
        name: String,
        kind: WalletKind,
        currency: CurrencyCode,
        openingBalanceMinor: Long,
        description: String?,
        timestampMillis: Long,
    ): Long = withContext(ioDispatcher) {
        walletDao.insert(
            WalletEntity(
                name = name,
                type = kind.toEntity(),
                currencyCode = currency.code,
                openingBalanceMinor = openingBalanceMinor,
                description = description,
                isArchived = false,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun updateWallet(
        walletId: Long,
        name: String,
        kind: WalletKind,
        currency: CurrencyCode,
        openingBalanceMinor: Long,
        description: String?,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        val existing = walletDao.getById(walletId)
            ?: throw IllegalArgumentException("Wallet $walletId not found")
        walletDao.update(
            existing.copy(
                name = name,
                type = kind.toEntity(),
                currencyCode = currency.code,
                openingBalanceMinor = openingBalanceMinor,
                description = description,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun setArchived(
        walletId: Long,
        isArchived: Boolean,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        walletDao.setArchived(walletId, isArchived, timestampMillis)
    }

    override suspend fun deleteWallet(walletId: Long) = withContext(ioDispatcher) {
        val existing = walletDao.getById(walletId) ?: return@withContext
        walletDao.delete(existing)
    }
}
