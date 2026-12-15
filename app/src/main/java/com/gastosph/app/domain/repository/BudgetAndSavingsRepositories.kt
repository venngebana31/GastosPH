package com.gastosph.app.domain.repository

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.model.SavingsContribution
import com.gastosph.app.domain.model.SavingsGoal
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface BudgetRepository {
    fun observeBudgets(includeArchived: Boolean = false): Flow<List<Budget>>
    suspend fun getBudgetById(budgetId: Long): Budget?

    suspend fun createBudget(
        name: String,
        categoryId: Long?,
        walletId: Long?,
        amountLimitMinor: Long,
        currency: CurrencyCode,
        startDate: LocalDate,
        endDate: LocalDate,
        timestampMillis: Long,
    ): Long

    suspend fun updateBudget(
        budgetId: Long,
        name: String,
        categoryId: Long?,
        walletId: Long?,
        amountLimitMinor: Long,
        currency: CurrencyCode,
        startDate: LocalDate,
        endDate: LocalDate,
        timestampMillis: Long,
    )

    suspend fun setArchived(budgetId: Long, isArchived: Boolean, timestampMillis: Long)
    suspend fun deleteBudget(budgetId: Long)
}

interface SavingsGoalRepository {
    fun observeGoals(includeArchived: Boolean = false): Flow<List<SavingsGoal>>
    fun observeGoalById(goalId: Long): Flow<SavingsGoal?>
    suspend fun getGoalById(goalId: Long): SavingsGoal?
    fun observeContributions(goalId: Long): Flow<List<SavingsContribution>>
    suspend fun countContributions(goalId: Long): Int

    suspend fun createGoal(
        name: String,
        description: String?,
        targetAmountMinor: Long,
        currency: CurrencyCode,
        targetDate: LocalDate?,
        timestampMillis: Long,
    ): Long

    suspend fun updateGoal(
        goalId: Long,
        name: String,
        description: String?,
        targetAmountMinor: Long,
        currency: CurrencyCode,
        targetDate: LocalDate?,
        timestampMillis: Long,
    )

    suspend fun setArchived(goalId: Long, isArchived: Boolean, timestampMillis: Long)
    suspend fun deleteGoal(goalId: Long)

    suspend fun addContribution(
        goalId: Long,
        amountMinor: Long,
        currency: CurrencyCode,
        contributedAtEpochMillis: Long,
        note: String?,
        timestampMillis: Long,
    ): Long

    suspend fun deleteContribution(contributionId: Long)
}
