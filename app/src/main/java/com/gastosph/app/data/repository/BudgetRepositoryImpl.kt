package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.data.local.dao.BudgetDao
import com.gastosph.app.data.local.dao.CategoryDao
import com.gastosph.app.data.local.dao.WalletDao
import com.gastosph.app.data.local.entity.BudgetEntity
import com.gastosph.app.data.mapper.toDomain
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.repository.BudgetRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepositoryImpl @Inject constructor(
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val walletDao: WalletDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BudgetRepository {

    override fun observeBudgets(includeArchived: Boolean): Flow<List<Budget>> = combine(
        if (includeArchived) budgetDao.observeAllBudgets() else budgetDao.observeActiveBudgets(),
        categoryDao.observeAll(),
        walletDao.observeAllWallets(),
    ) { entities, categories, wallets ->
        val categoryNames = categories.associate { it.id to it.name }
        val walletNames = wallets.associate { it.id to it.name }
        entities.map { entity ->
            entity.toDomain(
                categoryName = entity.categoryId?.let(categoryNames::get),
                walletName = entity.walletId?.let(walletNames::get),
            )
        }
    }.flowOn(ioDispatcher)

    override suspend fun getBudgetById(budgetId: Long): Budget? = withContext(ioDispatcher) {
        val entity = budgetDao.getById(budgetId) ?: return@withContext null
        val categoryName = entity.categoryId?.let { categoryDao.getById(it)?.name }
        val walletName = entity.walletId?.let { walletDao.getById(it)?.name }
        entity.toDomain(categoryName = categoryName, walletName = walletName)
    }

    override suspend fun createBudget(
        name: String,
        categoryId: Long?,
        walletId: Long?,
        amountLimitMinor: Long,
        currency: CurrencyCode,
        startDate: LocalDate,
        endDate: LocalDate,
        timestampMillis: Long,
    ): Long = withContext(ioDispatcher) {
        budgetDao.insert(
            BudgetEntity(
                name = name,
                categoryId = categoryId,
                walletId = walletId,
                amountLimitMinor = amountLimitMinor,
                currencyCode = currency.code,
                startDate = startDate,
                endDate = endDate,
                isArchived = false,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun updateBudget(
        budgetId: Long,
        name: String,
        categoryId: Long?,
        walletId: Long?,
        amountLimitMinor: Long,
        currency: CurrencyCode,
        startDate: LocalDate,
        endDate: LocalDate,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        val existing = budgetDao.getById(budgetId)
            ?: throw IllegalArgumentException("Budget $budgetId not found")
        budgetDao.update(
            existing.copy(
                name = name,
                categoryId = categoryId,
                walletId = walletId,
                amountLimitMinor = amountLimitMinor,
                currencyCode = currency.code,
                startDate = startDate,
                endDate = endDate,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun setArchived(
        budgetId: Long,
        isArchived: Boolean,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        budgetDao.setArchived(budgetId, isArchived, timestampMillis)
    }

    override suspend fun deleteBudget(budgetId: Long) = withContext(ioDispatcher) {
        val existing = budgetDao.getById(budgetId) ?: return@withContext
        budgetDao.delete(existing)
    }
}
