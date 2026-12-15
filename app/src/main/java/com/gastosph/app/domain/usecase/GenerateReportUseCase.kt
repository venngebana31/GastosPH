package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.CategoryExpenseSlice
import com.gastosph.app.domain.model.FinancialReport
import com.gastosph.app.domain.model.ReportPeriodType
import com.gastosph.app.domain.model.ReportTimeBucket
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import javax.inject.Inject

/**
 * Generates offline single-currency financial reports for Daily, Weekly, Monthly,
 * Yearly, and Custom date ranges (spec FR-REP-001..009).
 */
class GenerateReportUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository,
    private val clockProvider: ClockProvider,
) {
    operator fun invoke(
        periodType: ReportPeriodType,
        anchorDate: LocalDate,
        customStart: LocalDate,
        customEnd: LocalDate,
        selectedCurrency: CurrencyCode?,
    ): Flow<FinancialReport> = combine(
        transactionRepository.observeActiveTransactions(),
        walletRepository.observeWallets(includeArchived = true),
    ) { activeTransactions, wallets ->
        val availableCurrencies = (wallets.map { it.currency } + activeTransactions.map { it.amount.currency })
            .distinct()
            .ifEmpty { listOf(CurrencyCode.PHP) }
            .sortedWith(compareBy<CurrencyCode> { it.code != "PHP" }.thenBy { it.code })

        val currency = selectedCurrency
            ?.takeIf { it in availableCurrencies }
            ?: availableCurrencies.first()

        buildReport(
            activeTransactions = activeTransactions,
            currency = currency,
            availableCurrencies = availableCurrencies,
            periodType = periodType,
            anchorDate = anchorDate,
            customStart = customStart,
            customEnd = customEnd,
        )
    }

    internal fun buildReport(
        activeTransactions: List<Transaction>,
        currency: CurrencyCode,
        availableCurrencies: List<CurrencyCode>,
        periodType: ReportPeriodType,
        anchorDate: LocalDate,
        customStart: LocalDate = anchorDate,
        customEnd: LocalDate = anchorDate,
    ): FinancialReport {
        val (startDate, endDate, periodLabel) = resolvePeriod(
            periodType = periodType,
            anchorDate = anchorDate,
            customStart = customStart,
            customEnd = customEnd,
        )
        val zoneId = clockProvider.zoneId
        val bounds = DateTimeStrategy.localDateRangeToEpochBounds(startDate, endDate, zoneId)

        val scopedTxns = activeTransactions.filter { txn ->
            !txn.isTrashed &&
                txn.amount.currency == currency &&
                txn.occurredAtEpochMillis in bounds
        }

        val totalIncome = Money.sum(
            currency,
            scopedTxns.filter { it.kind == TransactionKind.INCOME }.map { it.amount },
        )
        val expenses = scopedTxns.filter { it.kind == TransactionKind.EXPENSE }
        val totalExpense = Money.sum(currency, expenses.map { it.amount })
        val netCashFlow = totalIncome - totalExpense

        val breakdown = buildCategoryBreakdown(expenses, totalExpense, currency)
        val buckets = buildBuckets(scopedTxns, periodType, startDate, endDate, currency)

        return FinancialReport(
            currency = currency,
            availableCurrencies = availableCurrencies,
            periodType = periodType,
            periodLabel = periodLabel,
            startDate = startDate,
            endDate = endDate,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netCashFlow = netCashFlow,
            transactionCount = scopedTxns.size,
            expenseBreakdown = breakdown,
            buckets = buckets,
        )
    }

    internal fun resolvePeriod(
        periodType: ReportPeriodType,
        anchorDate: LocalDate,
        customStart: LocalDate,
        customEnd: LocalDate,
    ): Triple<LocalDate, LocalDate, String> = when (periodType) {
        ReportPeriodType.DAILY -> Triple(
            anchorDate,
            anchorDate,
            anchorDate.format(FULL_DAY_FORMAT),
        )
        ReportPeriodType.WEEKLY -> {
            val monday = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val sunday = monday.plusDays(6)
            val label = "${monday.format(SHORT_DATE_FORMAT)} – ${sunday.format(SHORT_DATE_YEAR_FORMAT)}"
            Triple(monday, sunday, label)
        }
        ReportPeriodType.MONTHLY -> {
            val ym = YearMonth.from(anchorDate)
            Triple(ym.atDay(1), ym.atEndOfMonth(), ym.format(MONTH_YEAR_FORMAT))
        }
        ReportPeriodType.YEARLY -> {
            val start = LocalDate.of(anchorDate.year, 1, 1)
            val end = LocalDate.of(anchorDate.year, 12, 31)
            Triple(start, end, anchorDate.year.toString())
        }
        ReportPeriodType.CUSTOM -> {
            val safeStart = if (customEnd.isBefore(customStart)) customEnd else customStart
            val safeEnd = if (customEnd.isBefore(customStart)) customStart else customEnd
            val label = "${safeStart.format(SHORT_DATE_FORMAT)} – ${safeEnd.format(SHORT_DATE_YEAR_FORMAT)}"
            Triple(safeStart, safeEnd, label)
        }
    }

    private fun buildCategoryBreakdown(
        expenses: List<Transaction>,
        totalExpense: Money,
        currency: CurrencyCode,
    ): List<CategoryExpenseSlice> {
        if (expenses.isEmpty()) return emptyList()
        return expenses
            .groupBy { it.categoryId to (it.categoryName ?: "Uncategorized") }
            .map { (key, txns) ->
                val sum = Money.sum(currency, txns.map { it.amount })
                val sharePercent = if (totalExpense.amountMinor <= 0L) {
                    0
                } else {
                    BigDecimal.valueOf(sum.amountMinor)
                        .divide(BigDecimal.valueOf(totalExpense.amountMinor), 4, RoundingMode.HALF_EVEN)
                        .movePointRight(2)
                        .setScale(0, RoundingMode.HALF_EVEN)
                        .toInt()
                        .coerceIn(0, 100)
                }
                CategoryExpenseSlice(
                    categoryId = key.first,
                    categoryName = key.second,
                    amount = sum,
                    sharePercent = sharePercent,
                    transactionCount = txns.size,
                )
            }
            .sortedByDescending { it.amount.amountMinor }
    }

    private fun buildBuckets(
        transactions: List<Transaction>,
        periodType: ReportPeriodType,
        startDate: LocalDate,
        endDate: LocalDate,
        currency: CurrencyCode,
    ): List<ReportTimeBucket> {
        val zoneId = clockProvider.zoneId
        val byDate = transactions.groupBy {
            DateTimeStrategy.epochMillisToLocalDate(it.occurredAtEpochMillis, zoneId)
        }

        fun bucketFor(label: String, txns: List<Transaction>): ReportTimeBucket = ReportTimeBucket(
            label = label,
            income = Money.sum(currency, txns.filter { it.kind == TransactionKind.INCOME }.map { it.amount }),
            expense = Money.sum(currency, txns.filter { it.kind == TransactionKind.EXPENSE }.map { it.amount }),
        )

        return when (periodType) {
            ReportPeriodType.DAILY -> listOf(
                bucketFor(startDate.format(SHORT_DATE_FORMAT), transactions),
            )
            ReportPeriodType.WEEKLY -> (0L..6L).map { offset ->
                val d = startDate.plusDays(offset)
                bucketFor(d.format(DAY_OF_WEEK_FORMAT), byDate[d].orEmpty())
            }
            ReportPeriodType.MONTHLY -> {
                // Split calendar month into 4 clean week bands (1-7, 8-14, 15-21, 22-end).
                val ranges = listOf(
                    "W1" to (1..7),
                    "W2" to (8..14),
                    "W3" to (15..21),
                    "W4" to (22..endDate.dayOfMonth),
                )
                ranges.map { (label, days) ->
                    val slice = byDate.filterKeys { it.dayOfMonth in days }.values.flatten()
                    bucketFor(label, slice)
                }
            }
            ReportPeriodType.YEARLY -> (1..12).map { month ->
                val ym = YearMonth.of(startDate.year, month)
                val slice = byDate.filterKeys { it.monthValue == month }.values.flatten()
                bucketFor(ym.format(SHORT_MONTH_FORMAT), slice)
            }
            ReportPeriodType.CUSTOM -> {
                val totalDays = ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1
                if (totalDays <= 7) {
                    (0 until totalDays).map { offset ->
                        val d = startDate.plusDays(offset.toLong())
                        bucketFor(d.format(SHORT_DATE_FORMAT), byDate[d].orEmpty())
                    }
                } else {
                    // Divide longer custom windows into up to 6 even bands.
                    val bucketCount = 6
                    val span = ((totalDays + bucketCount - 1) / bucketCount).coerceAtLeast(1)
                    (0 until bucketCount).mapNotNull { idx ->
                        val bStart = startDate.plusDays((idx * span).toLong())
                        if (bStart.isAfter(endDate)) return@mapNotNull null
                        val bEnd = minOf(bStart.plusDays((span - 1).toLong()), endDate)
                        val slice = byDate.filterKeys { !it.isBefore(bStart) && !it.isAfter(bEnd) }.values.flatten()
                        bucketFor(bStart.format(SHORT_DATE_FORMAT), slice)
                    }
                }
            }
        }
    }

    private companion object {
        val FULL_DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)
        val SHORT_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
        val SHORT_DATE_YEAR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
        val MONTH_YEAR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
        val DAY_OF_WEEK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.US)
        val SHORT_MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", Locale.US)
    }
}
