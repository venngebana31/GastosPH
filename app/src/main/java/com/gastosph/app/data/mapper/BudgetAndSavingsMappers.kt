package com.gastosph.app.data.mapper

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.data.local.entity.BudgetEntity
import com.gastosph.app.data.local.entity.SavingsContributionEntity
import com.gastosph.app.data.local.relation.SavingsGoalWithTotal
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.model.SavingsContribution
import com.gastosph.app.domain.model.SavingsGoal

fun BudgetEntity.toDomain(
    categoryName: String?,
    walletName: String?,
): Budget {
    val currency = CurrencyCode.of(currencyCode)
    return Budget(
        id = id,
        name = name,
        categoryId = categoryId,
        categoryName = categoryName,
        walletId = walletId,
        walletName = walletName,
        limit = Money(amountLimitMinor, currency),
        startDate = startDate,
        endDate = endDate,
        isArchived = isArchived,
    )
}

fun SavingsGoalWithTotal.toDomain(): SavingsGoal {
    val currency = CurrencyCode.of(goal.currencyCode)
    return SavingsGoal(
        id = goal.id,
        name = goal.name,
        description = goal.description,
        target = Money(goal.targetAmountMinor, currency),
        saved = Money(savedAmountMinor, currency),
        targetDate = goal.targetDate,
        isArchived = goal.isArchived,
    )
}

fun SavingsContributionEntity.toDomain(): SavingsContribution {
    val currency = CurrencyCode.of(currencyCode)
    return SavingsContribution(
        id = id,
        goalId = goalId,
        amount = Money(amountMinor, currency),
        contributedAtEpochMillis = contributedAt,
        note = note,
    )
}
