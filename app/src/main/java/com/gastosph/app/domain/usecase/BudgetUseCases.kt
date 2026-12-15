package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.money.MoneyParseError
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.model.BudgetProgress
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.repository.BudgetRepository
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import javax.inject.Inject

/**
 * Observes budgets paired with their exact spending progress (spec FR-BUD-004, FR-BUD-005,
 * FR-BUD-007, §24.2, OD-008):
 * - Overlapping budgets are evaluated independently.
 * - Counts only active (`!isTrashed`), `EXPENSE` transactions whose local date falls within
 *   `[startDate, endDate]` inclusive, whose currency matches `budget.limit.currency`, and that
 *   match the optional category/wallet scope.
 */
class ObserveBudgetsWithProgressUseCase @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val transactionRepository: TransactionRepository,
    private val clockProvider: ClockProvider,
) {
    operator fun invoke(
        includeArchived: Boolean = false,
        warningThresholdPercent: Int = DEFAULT_WARNING_THRESHOLD_PERCENT,
    ): Flow<List<BudgetProgress>> = combine(
        budgetRepository.observeBudgets(includeArchived = includeArchived),
        transactionRepository.observeActiveTransactions(),
    ) { budgets, activeTransactions ->
        budgets.map { budget ->
            computeProgress(
                budget = budget,
                activeTransactions = activeTransactions,
                warningThresholdPercent = warningThresholdPercent,
            )
        }
    }

    internal fun computeProgress(
        budget: Budget,
        activeTransactions: List<Transaction>,
        warningThresholdPercent: Int = DEFAULT_WARNING_THRESHOLD_PERCENT,
    ): BudgetProgress {
        val bounds = DateTimeStrategy.localDateRangeToEpochBounds(
            startDate = budget.startDate,
            endDate = budget.endDate,
            zoneId = clockProvider.zoneId,
        )
        val eligibleExpenses = activeTransactions.filter { txn ->
            !txn.isTrashed &&
                txn.kind == TransactionKind.EXPENSE &&
                txn.amount.currency == budget.limit.currency &&
                txn.occurredAtEpochMillis in bounds &&
                (budget.categoryId == null || txn.categoryId == budget.categoryId) &&
                (budget.walletId == null || txn.walletId == budget.walletId)
        }
        val spent = Money.sum(budget.limit.currency, eligibleExpenses.map { it.amount })
        val remaining = budget.limit - spent
        val percentWhole = if (budget.limit.amountMinor <= 0L) {
            if (spent.amountMinor > 0L) 100 else 0
        } else {
            BigDecimal.valueOf(spent.amountMinor.coerceAtLeast(0L))
                .divide(BigDecimal.valueOf(budget.limit.amountMinor), 4, RoundingMode.HALF_EVEN)
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_EVEN)
                .toInt()
                .coerceAtLeast(0)
        }

        return BudgetProgress(
            budget = budget,
            spent = spent,
            remaining = remaining,
            percentWhole = percentWhole,
            warningThresholdPercent = warningThresholdPercent,
        )
    }

    companion object {
        const val DEFAULT_WARNING_THRESHOLD_PERCENT = 80
    }
}

/**
 * Creates or updates a custom-period budget while validating dates, positive exact limit,
 * expense-only category scope, and wallet currency consistency (FR-BUD-001..007).
 */
class SaveBudgetUseCase @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        budgetId: Long? = null,
        name: String,
        categoryId: Long?,
        walletId: Long?,
        limitInput: String,
        currencyCodeRaw: String,
        startDate: LocalDate,
        endDate: LocalDate,
    ): DomainResult<Long> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return DomainResult.Failure("Budget name is required.")
        }
        if (endDate.isBefore(startDate)) {
            return DomainResult.Failure("End date must be on or after the start date.")
        }

        // If scoped to a wallet, strictly derive currency from that wallet (FR-BUD-007).
        val resolvedCurrency = if (walletId != null) {
            val wallet = walletRepository.getWalletById(walletId)
                ?: return DomainResult.Failure("Selected wallet was not found.")
            wallet.currency
        } else {
            CurrencyCode.ofOrNull(currencyCodeRaw)
                ?: return DomainResult.Failure("Select a valid 3-letter ISO currency code.")
        }

        if (categoryId != null) {
            val category = categoryRepository.getCategoryById(categoryId)
                ?: return DomainResult.Failure("Selected category was not found.")
            if (category.kind != CategoryKind.EXPENSE) {
                return DomainResult.Failure("Budgets can only be scoped to Expense categories.")
            }
        }

        val parsedLimit = when (
            val parsed = MoneyParser.parse(limitInput, resolvedCurrency, requirePositive = true)
        ) {
            is MoneyParseResult.Success -> parsed.money
            is MoneyParseResult.Failure -> return DomainResult.Failure(
                when (parsed.reason) {
                    MoneyParseError.BLANK -> "Budget limit is required."
                    MoneyParseError.MUST_BE_POSITIVE -> "Budget limit must be greater than zero."
                    MoneyParseError.TOO_MANY_DECIMALS ->
                        "At most ${resolvedCurrency.fractionDigits} decimal places allowed for ${resolvedCurrency.code}."
                    MoneyParseError.OUT_OF_RANGE -> "Budget limit is out of supported range."
                    MoneyParseError.INVALID_FORMAT -> "Enter a valid numeric budget limit."
                },
            )
        }

        val now = clockProvider.nowEpochMillis()
        return if (budgetId == null) {
            val id = budgetRepository.createBudget(
                name = trimmedName,
                categoryId = categoryId,
                walletId = walletId,
                amountLimitMinor = parsedLimit.amountMinor,
                currency = resolvedCurrency,
                startDate = startDate,
                endDate = endDate,
                timestampMillis = now,
            )
            DomainResult.Success(id)
        } else {
            budgetRepository.updateBudget(
                budgetId = budgetId,
                name = trimmedName,
                categoryId = categoryId,
                walletId = walletId,
                amountLimitMinor = parsedLimit.amountMinor,
                currency = resolvedCurrency,
                startDate = startDate,
                endDate = endDate,
                timestampMillis = now,
            )
            DomainResult.Success(budgetId)
        }
    }
}

class SetBudgetArchivedUseCase @Inject constructor(
    private val budgetRepository: BudgetRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(budgetId: Long, isArchived: Boolean) {
        budgetRepository.setArchived(budgetId, isArchived, clockProvider.nowEpochMillis())
    }
}

class DeleteBudgetUseCase @Inject constructor(
    private val budgetRepository: BudgetRepository,
) {
    suspend operator fun invoke(budgetId: Long) {
        budgetRepository.deleteBudget(budgetId)
    }
}
