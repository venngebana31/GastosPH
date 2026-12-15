package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.domain.repository.BudgetRepository
import com.gastosph.app.domain.repository.SavingsGoalRepository
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.ZoneId
import java.time.ZonedDateTime

class ObserveDashboardSnapshotUseCaseTest {

    private val walletRepo: WalletRepository = mockk()
    private val txnRepo: TransactionRepository = mockk()
    private val budgetRepo: BudgetRepository = mockk()
    private val savingsRepo: SavingsGoalRepository = mockk()
    private val manila: ZoneId = ZoneId.of("Asia/Manila")
    private val dec15Instant = ZonedDateTime.of(2026, 12, 15, 14, 0, 0, 0, manila).toInstant()
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = manila
        override val clock: Clock = Clock.fixed(dec15Instant, manila)
    }

    @Test
    fun `dashboard groups totals strictly per currency and never combines unlike currencies`() {
        val useCase = ObserveDashboardSnapshotUseCase(
            walletRepository = walletRepo,
            transactionRepository = txnRepo,
            observeBudgetsWithProgress = ObserveBudgetsWithProgressUseCase(budgetRepo, txnRepo, fixedClock),
            savingsGoalRepository = savingsRepo,
            clockProvider = fixedClock,
        )

        val php = CurrencyCode.PHP
        val usd = CurrencyCode.of("USD")

        val wallets = listOf(
            Wallet(1L, "Cash", WalletKind.CASH, php, Money(100_000L, php), Money(120_000L, php), null, false, 0L, 0L),
            Wallet(2L, "GCash", WalletKind.EWALLET, php, Money(50_000L, php), Money(80_000L, php), null, false, 0L, 0L),
            Wallet(3L, "USD Bank", WalletKind.BANK, usd, Money(100_000L, usd), Money(95_000L, usd), null, false, 0L, 0L),
        )

        val dec10 = ZonedDateTime.of(2026, 12, 10, 9, 0, 0, 0, manila).toInstant().toEpochMilli()
        val nov25 = ZonedDateTime.of(2026, 11, 25, 9, 0, 0, 0, manila).toInstant().toEpochMilli()

        val txns = listOf(
            // Current month PHP income & expense
            Transaction(1L, 1L, "Cash", null, "Salary", TransactionKind.INCOME, Money(60_000L, php), null, dec10, false, null, false),
            Transaction(2L, 2L, "GCash", null, "Food", TransactionKind.EXPENSE, Money(10_000L, php), null, dec10, false, null, false),
            // Previous month PHP expense -> excluded from December period totals
            Transaction(3L, 1L, "Cash", null, "Bills", TransactionKind.EXPENSE, Money(99_000L, php), null, nov25, false, null, false),
            // Current month USD expense -> kept strictly in USD summary
            Transaction(4L, 3L, "USD Bank", null, "Travel", TransactionKind.EXPENSE, Money(5_000L, usd), null, dec10, false, null, false),
        )

        val snapshot = useCase.buildSnapshot(wallets = wallets, activeTransactions = txns, trashedCount = 2)

        assertEquals("December 2026", snapshot.periodLabel)
        assertEquals(2, snapshot.currencySummaries.size)
        assertEquals(2, snapshot.trashedCount)

        // PHP summary first
        val phpSummary = snapshot.currencySummaries[0]
        assertEquals(php, phpSummary.currency)
        assertEquals(2, phpSummary.walletCount)
        assertEquals(Money(200_000L, php), phpSummary.totalBalance)
        assertEquals(Money(60_000L, php), phpSummary.periodIncome)
        assertEquals(Money(10_000L, php), phpSummary.periodExpense)

        // USD summary completely separate
        val usdSummary = snapshot.currencySummaries[1]
        assertEquals(usd, usdSummary.currency)
        assertEquals(1, usdSummary.walletCount)
        assertEquals(Money(95_000L, usd), usdSummary.totalBalance)
        assertEquals(Money.zero(usd), usdSummary.periodIncome)
        assertEquals(Money(5_000L, usd), usdSummary.periodExpense)
    }
}
