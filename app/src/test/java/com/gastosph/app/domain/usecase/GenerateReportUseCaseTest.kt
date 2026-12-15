package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.ReportPeriodType
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class GenerateReportUseCaseTest {

    private val txnRepo: TransactionRepository = mockk()
    private val walletRepo: WalletRepository = mockk()
    private val manila: ZoneId = ZoneId.of("Asia/Manila")
    private val anchor = LocalDate.of(2026, 12, 15) // Tuesday
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = manila
        override val clock: Clock = Clock.fixed(anchor.atTime(12, 0).atZone(manila).toInstant(), manila)
    }

    private fun epoch(date: LocalDate): Long =
        date.atTime(10, 0).atZone(manila).toInstant().toEpochMilli()

    @Test
    fun `resolves all five period types accurately`() {
        val useCase = GenerateReportUseCase(txnRepo, walletRepo, fixedClock)

        val daily = useCase.resolvePeriod(ReportPeriodType.DAILY, anchor, anchor, anchor)
        assertEquals(LocalDate.of(2026, 12, 15), daily.first)
        assertEquals(LocalDate.of(2026, 12, 15), daily.second)

        val weekly = useCase.resolvePeriod(ReportPeriodType.WEEKLY, anchor, anchor, anchor)
        assertEquals(LocalDate.of(2026, 12, 14), weekly.first) // Monday
        assertEquals(LocalDate.of(2026, 12, 20), weekly.second) // Sunday

        val monthly = useCase.resolvePeriod(ReportPeriodType.MONTHLY, anchor, anchor, anchor)
        assertEquals(LocalDate.of(2026, 12, 1), monthly.first)
        assertEquals(LocalDate.of(2026, 12, 31), monthly.second)

        val yearly = useCase.resolvePeriod(ReportPeriodType.YEARLY, anchor, anchor, anchor)
        assertEquals(LocalDate.of(2026, 1, 1), yearly.first)
        assertEquals(LocalDate.of(2026, 12, 31), yearly.second)

        val custom = useCase.resolvePeriod(
            ReportPeriodType.CUSTOM,
            anchor,
            LocalDate.of(2026, 11, 10),
            LocalDate.of(2026, 12, 10),
        )
        assertEquals(LocalDate.of(2026, 11, 10), custom.first)
        assertEquals(LocalDate.of(2026, 12, 10), custom.second)
    }

    @Test
    fun `computes single-currency report summary and category breakdown without mixing currencies`() {
        val useCase = GenerateReportUseCase(txnRepo, walletRepo, fixedClock)
        val php = CurrencyCode.PHP
        val usd = CurrencyCode.of("USD")

        val transactions = listOf(
            Transaction(1L, 1L, "Cash", 10L, "Salary", TransactionKind.INCOME, Money(500_000L, php), null, epoch(LocalDate.of(2026, 12, 5)), false, null, false),
            Transaction(2L, 1L, "Cash", 1L, "Food", TransactionKind.EXPENSE, Money(150_000L, php), null, epoch(LocalDate.of(2026, 12, 10)), false, null, false),
            Transaction(3L, 1L, "Cash", 2L, "Bills", TransactionKind.EXPENSE, Money(50_000L, php), null, epoch(LocalDate.of(2026, 12, 15)), false, null, false),
            // Trashed PHP -> excluded
            Transaction(4L, 1L, "Cash", 1L, "Food", TransactionKind.EXPENSE, Money(99_000L, php), null, epoch(LocalDate.of(2026, 12, 12)), true, epoch(LocalDate.of(2026, 12, 12)), false),
            // USD expense -> excluded from PHP report
            Transaction(5L, 2L, "USD", 1L, "Food", TransactionKind.EXPENSE, Money(80_000L, usd), null, epoch(LocalDate.of(2026, 12, 15)), false, null, false),
        )

        val report = useCase.buildReport(
            activeTransactions = transactions,
            currency = php,
            availableCurrencies = listOf(php, usd),
            periodType = ReportPeriodType.MONTHLY,
            anchorDate = anchor,
        )

        assertEquals(Money(500_000L, php), report.totalIncome)
        assertEquals(Money(200_000L, php), report.totalExpense)
        assertEquals(Money(300_000L, php), report.netCashFlow)
        assertEquals(3, report.transactionCount)
        assertEquals(4, report.buckets.size)

        assertEquals(2, report.expenseBreakdown.size)
        assertEquals("Food", report.expenseBreakdown[0].categoryName)
        assertEquals(75, report.expenseBreakdown[0].sharePercent)
        assertEquals("Bills", report.expenseBreakdown[1].categoryName)
        assertEquals(25, report.expenseBreakdown[1].sharePercent)
    }
}
