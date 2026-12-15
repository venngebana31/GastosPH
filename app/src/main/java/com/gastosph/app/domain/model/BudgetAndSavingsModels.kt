package com.gastosph.app.domain.model

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/**
 * Custom-period spending limit, optionally scoped to an expense category and/or wallet
 * (spec FR-BUD-001..007, OD-008). Overlapping budgets are allowed and evaluated independently.
 */
data class Budget(
    val id: Long,
    val name: String,
    val categoryId: Long?,
    val categoryName: String?,
    val walletId: Long?,
    val walletName: String?,
    val limit: Money,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val isArchived: Boolean,
)

/** Computed budget progress using exact integer [Money] arithmetic (§24.2). */
data class BudgetProgress(
    val budget: Budget,
    val spent: Money,
    val remaining: Money,
    val percentWhole: Int,
    val warningThresholdPercent: Int,
) {
    val isOverBudget: Boolean get() = spent.amountMinor > budget.limit.amountMinor
    val isWarning: Boolean get() = !isOverBudget && percentWhole >= warningThresholdPercent
}

/**
 * Savings goal whose saved total and completion status are derived from contributions
 * (spec FR-SAV-001..006, §24.3, OD-009).
 */
data class SavingsGoal(
    val id: Long,
    val name: String,
    val description: String?,
    val target: Money,
    val saved: Money,
    val targetDate: LocalDate?,
    val isArchived: Boolean,
) {
    val remaining: Money
        get() = Money((target.amountMinor - saved.amountMinor).coerceAtLeast(0L), target.currency)

    val isCompleted: Boolean
        get() = saved.amountMinor >= target.amountMinor && target.amountMinor > 0L

    val percentWhole: Int
        get() {
            if (target.amountMinor <= 0L) return 0
            return BigDecimal.valueOf(saved.amountMinor.coerceAtLeast(0L))
                .divide(BigDecimal.valueOf(target.amountMinor), 4, RoundingMode.HALF_EVEN)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_EVEN)
                .toInt()
                .coerceAtLeast(0)
        }
}

/**
 * Manual tracking contribution toward a [SavingsGoal] (FR-SAV-003, FR-SAV-004, FR-SAV-006).
 * Tracking-only per OD-009: never deducts or duplicates wallet expenses.
 */
data class SavingsContribution(
    val id: Long,
    val goalId: Long,
    val amount: Money,
    val contributedAtEpochMillis: Long,
    val note: String?,
)
