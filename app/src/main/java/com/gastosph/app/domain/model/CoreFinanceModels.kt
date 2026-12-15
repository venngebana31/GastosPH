package com.gastosph.app.domain.model

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import java.time.LocalDate

enum class WalletKind(val displayLabel: String) {
    CASH("Cash"),
    BANK("Bank"),
    EWALLET("E-Wallet"),
    OTHER("Other"),
}

enum class TransactionKind(val displayLabel: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
}

enum class CategoryKind(val displayLabel: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
}

fun TransactionKind.toCategoryKind(): CategoryKind = when (this) {
    TransactionKind.INCOME -> CategoryKind.INCOME
    TransactionKind.EXPENSE -> CategoryKind.EXPENSE
}

data class Wallet(
    val id: Long,
    val name: String,
    val kind: WalletKind,
    val currency: CurrencyCode,
    val openingBalance: Money,
    val currentBalance: Money,
    val description: String?,
    val isArchived: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class Category(
    val id: Long,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String?,
    val colorKey: String?,
    val isDefault: Boolean,
    val isArchived: Boolean,
)

data class Transaction(
    val id: Long,
    val walletId: Long,
    val walletName: String,
    val categoryId: Long?,
    val categoryName: String?,
    val kind: TransactionKind,
    val amount: Money,
    val description: String?,
    val occurredAtEpochMillis: Long,
    val isTrashed: Boolean,
    val trashedAtEpochMillis: Long?,
    val hasReceipt: Boolean,
)

enum class TransactionSortOrder(val displayLabel: String) {
    NEWEST_FIRST("Newest"),
    OLDEST_FIRST("Oldest"),
    AMOUNT_HIGH_TO_LOW("Highest amount"),
    AMOUNT_LOW_TO_HIGH("Lowest amount"),
}

data class TransactionFilter(
    val searchQuery: String = "",
    val kind: TransactionKind? = null,
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val sortOrder: TransactionSortOrder = TransactionSortOrder.NEWEST_FIRST,
)

/**
 * Single-currency financial overview for a clearly identified reporting period
 * (spec FR-DASH-002, FR-DASH-007, FR-REP-008). Unlike currencies are never combined.
 */
data class DashboardCurrencySummary(
    val currency: CurrencyCode,
    val periodLabel: String,
    val totalBalance: Money,
    val periodIncome: Money,
    val periodExpense: Money,
    val walletCount: Int,
)

data class DashboardSnapshot(
    val periodLabel: String,
    val currencySummaries: List<DashboardCurrencySummary>,
    val activeWallets: List<Wallet>,
    val recentTransactions: List<Transaction>,
    val activeBudgetProgresses: List<BudgetProgress> = emptyList(),
    val activeSavingsGoals: List<SavingsGoal> = emptyList(),
    val trashedCount: Int,
)
