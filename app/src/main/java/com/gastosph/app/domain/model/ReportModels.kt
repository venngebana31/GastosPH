package com.gastosph.app.domain.model

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import java.time.LocalDate

/** All five required offline reporting periods (spec FR-REP-001..005). */
enum class ReportPeriodType(val displayLabel: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM("Custom"),
}

data class CategoryExpenseSlice(
    val categoryId: Long?,
    val categoryName: String,
    val amount: Money,
    val sharePercent: Int,
    val transactionCount: Int,
)

data class ReportTimeBucket(
    val label: String,
    val income: Money,
    val expense: Money,
)

/**
 * Single-currency offline financial report with explicit period and currency identity
 * (spec FR-REP-006..009). Unlike currencies are never combined.
 */
data class FinancialReport(
    val currency: CurrencyCode,
    val availableCurrencies: List<CurrencyCode>,
    val periodType: ReportPeriodType,
    val periodLabel: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalIncome: Money,
    val totalExpense: Money,
    val netCashFlow: Money,
    val transactionCount: Int,
    val expenseBreakdown: List<CategoryExpenseSlice>,
    val buckets: List<ReportTimeBucket>,
)
