package com.gastosph.app.data.repository

import com.gastosph.app.core.common.IoDispatcher
import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.data.local.dao.SavingsGoalDao
import com.gastosph.app.data.local.entity.SavingsContributionEntity
import com.gastosph.app.data.local.entity.SavingsGoalEntity
import com.gastosph.app.data.mapper.toDomain
import com.gastosph.app.domain.model.SavingsContribution
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.domain.repository.SavingsGoalRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SavingsGoalRepositoryImpl @Inject constructor(
    private val savingsGoalDao: SavingsGoalDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : SavingsGoalRepository {

    override fun observeGoals(includeArchived: Boolean): Flow<List<SavingsGoal>> =
        savingsGoalDao.observeGoalsWithTotal(includeArchived = includeArchived)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun observeGoalById(goalId: Long): Flow<SavingsGoal?> =
        savingsGoalDao.observeGoalWithTotalById(goalId)
            .map { it?.toDomain() }
            .flowOn(ioDispatcher)

    override suspend fun getGoalById(goalId: Long): SavingsGoal? = withContext(ioDispatcher) {
        savingsGoalDao.getGoalWithTotalById(goalId)?.toDomain()
    }

    override fun observeContributions(goalId: Long): Flow<List<SavingsContribution>> =
        savingsGoalDao.observeContributionsForGoal(goalId)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override suspend fun countContributions(goalId: Long): Int = withContext(ioDispatcher) {
        savingsGoalDao.countContributionsForGoal(goalId)
    }

    override suspend fun createGoal(
        name: String,
        description: String?,
        targetAmountMinor: Long,
        currency: CurrencyCode,
        targetDate: LocalDate?,
        timestampMillis: Long,
    ): Long = withContext(ioDispatcher) {
        savingsGoalDao.insertGoal(
            SavingsGoalEntity(
                name = name,
                description = description,
                targetAmountMinor = targetAmountMinor,
                currencyCode = currency.code,
                targetDate = targetDate,
                isArchived = false,
                createdAt = timestampMillis,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun updateGoal(
        goalId: Long,
        name: String,
        description: String?,
        targetAmountMinor: Long,
        currency: CurrencyCode,
        targetDate: LocalDate?,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        val existing = savingsGoalDao.getGoalById(goalId)
            ?: throw IllegalArgumentException("SavingsGoal $goalId not found")
        savingsGoalDao.updateGoal(
            existing.copy(
                name = name,
                description = description,
                targetAmountMinor = targetAmountMinor,
                currencyCode = currency.code,
                targetDate = targetDate,
                updatedAt = timestampMillis,
            ),
        )
    }

    override suspend fun setArchived(
        goalId: Long,
        isArchived: Boolean,
        timestampMillis: Long,
    ) = withContext(ioDispatcher) {
        savingsGoalDao.setArchived(goalId, isArchived, timestampMillis)
    }

    override suspend fun deleteGoal(goalId: Long) = withContext(ioDispatcher) {
        val existing = savingsGoalDao.getGoalById(goalId) ?: return@withContext
        savingsGoalDao.deleteGoal(existing)
    }

    override suspend fun addContribution(
        goalId: Long,
        amountMinor: Long,
        currency: CurrencyCode,
        contributedAtEpochMillis: Long,
        note: String?,
        timestampMillis: Long,
    ): Long = withContext(ioDispatcher) {
        savingsGoalDao.insertContribution(
            SavingsContributionEntity(
                goalId = goalId,
                sourceWalletId = null, // Tracking-only per OD-009 / FR-SAV-006
                amountMinor = amountMinor,
                currencyCode = currency.code,
                contributedAt = contributedAtEpochMillis,
                note = note,
                createdAt = timestampMillis,
            ),
        )
    }

    override suspend fun deleteContribution(contributionId: Long) = withContext(ioDispatcher) {
        savingsGoalDao.deleteContributionById(contributionId)
    }
}
