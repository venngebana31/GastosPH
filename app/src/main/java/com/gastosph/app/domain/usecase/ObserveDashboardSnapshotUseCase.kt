package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.BudgetProgress
import com.gastosph.app.domain.model.DashboardCurrencySummary
import com.gastosph.app.domain.model.DashboardSnapshot
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.repository.SavingsGoalRepository
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * Computes the local Dashboard overview from Room-backed repositories (FR-DASH-001..007).
 *
 * Strictly groups balances, period income, and period expenses **per currency** so unlike
 * currencies are never combined into one total (FR-DASH-007, §19.2). Also surfaces active
 * budget progress and savings goal progress where data exists (FR-DASH-005).
 */
class ObserveDashboardSnapshotUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val observeBudgetsWithProgress: ObserveBudgetsWithProgressUseCase,
    private val savingsGoalRepository: SavingsGoalRepository,
    private val clockProvider: ClockProvider,
) {
    operator fun invoke(recentLimit: Int = DEFAULT_RECENT_LIMIT): Flow<DashboardSnapshot> =
        combine(
            walletRepository.observeWallets(includeArchived = false),
            transactionRepository.observeActiveTransactions(),
            transactionRepository.observeTrashedTransactions(),
            observeBudgetsWithProgress(includeArchived = false),
            savingsGoalRepository.observeGoals(includeArchived = false),
        ) { wallets, activeTransactions, trashedTransactions, budgetProgresses, savingsGoals ->
            buildSnapshot(
                wallets = wallets,
                activeTransactions = activeTransactions,
                trashedCount = trashedTransactions.size,
                activeBudgetProgresses = budgetProgresses,
                activeSavingsGoals = savingsGoals,
                recentLimit = recentLimit,
            )
        }

    internal fun buildSnapshot(
        wallets: List<Wallet>,
        activeTransactions: List<Transaction>,
        trashedCount: Int,
        activeBudgetProgresses: List<BudgetProgress> = emptyList(),
        activeSavingsGoals: List<SavingsGoal> = emptyList(),
        recentLimit: Int = DEFAULT_RECENT_LIMIT,
    ): DashboardSnapshot {
        val today = clockProvider.today()
        val yearMonth = YearMonth.from(today)
        val periodLabel = yearMonth.format(MONTH_YEAR_FORMATTER)
        val bounds = DateTimeStrategy.localDateRangeToEpochBounds(
            startDate = yearMonth.atDay(1),
            endDate = yearMonth.atEndOfMonth(),
            zoneId = clockProvider.zoneId,
        )

        val monthTransactions = activeTransactions.filter { it.occurredAtEpochMillis in bounds }

        // Group strictly by currency; PHP appears first when present, then alphabetical.
        val currencies = wallets.map { it.currency }.distinct()
            .sortedWith(compareBy<CurrencyCode> { it.code != "PHP" }.thenBy { it.code })

        val summaries = currencies.map { currency ->
            val currencyWallets = wallets.filter { it.currency == currency }
            val totalBalance = Money.sum(currency, currencyWallets.map { it.currentBalance })

            val currencyMonthTxns = monthTransactions.filter { it.amount.currency == currency }
            val periodIncome = Money.sum(
                currency,
                currencyMonthTxns.filter { it.kind == TransactionKind.INCOME }.map { it.amount },
            )
            val periodExpense = Money.sum(
                currency,
                currencyMonthTxns.filter { it.kind == TransactionKind.EXPENSE }.map { it.amount },
            )

            DashboardCurrencySummary(
                currency = currency,
                periodLabel = periodLabel,
                totalBalance = totalBalance,
                periodIncome = periodIncome,
                periodExpense = periodExpense,
                walletCount = currencyWallets.size,
            )
        }

        val recent = activeTransactions
            .sortedWith(compareByDescending<Transaction> { it.occurredAtEpochMillis }.thenByDescending { it.id })
            .take(recentLimit)

        return DashboardSnapshot(
            periodLabel = periodLabel,
            currencySummaries = summaries,
            activeWallets = wallets,
            recentTransactions = recent,
            activeBudgetProgresses = activeBudgetProgresses.take(PREVIEW_LIMIT),
            activeSavingsGoals = activeSavingsGoals.take(PREVIEW_LIMIT),
            trashedCount = trashedCount,
        )
    }

    companion object {
        const val DEFAULT_RECENT_LIMIT = 5
        const val PREVIEW_LIMIT = 3
        private val MONTH_YEAR_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
    }
}
