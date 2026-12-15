package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Budget
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.domain.repository.BudgetRepository
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class BudgetUseCasesTest {

    private val budgetRepo: BudgetRepository = mockk(relaxed = true)
    private val txnRepo: TransactionRepository = mockk(relaxed = true)
    private val walletRepo: WalletRepository = mockk(relaxed = true)
    private val categoryRepo: CategoryRepository = mockk(relaxed = true)
    private val manila: ZoneId = ZoneId.of("Asia/Manila")
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = manila
        override val clock: Clock = Clock.fixed(Instant.ofEpochMilli(1_765_800_000_000L), manila)
    }

    @Test
    fun `saveBudget rejects invalid date range, income category, and derives currency from scoped wallet`() = runTest {
        coEvery { categoryRepo.getCategoryById(9L) } returns Category(
            id = 9L,
            name = "Salary",
            kind = CategoryKind.INCOME,
            iconKey = null,
            colorKey = null,
            isDefault = true,
            isArchived = false,
        )
        coEvery { walletRepo.getWalletById(2L) } returns Wallet(
            id = 2L,
            name = "USD Card",
            kind = WalletKind.BANK,
            currency = CurrencyCode.of("USD"),
            openingBalance = Money.zero(CurrencyCode.of("USD")),
            currentBalance = Money.zero(CurrencyCode.of("USD")),
            description = null,
            isArchived = false,
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
        )
        coEvery { budgetRepo.createBudget(any(), any(), any(), any(), any(), any(), any(), any()) } returns 11L

        val useCase = SaveBudgetUseCase(budgetRepo, walletRepo, categoryRepo, fixedClock)

        val badDates = useCase(
            name = "Invalid period",
            categoryId = null,
            walletId = null,
            limitInput = "5000",
            currencyCodeRaw = "PHP",
            startDate = LocalDate.of(2026, 12, 20),
            endDate = LocalDate.of(2026, 12, 10),
        )
        assertTrue(badDates is DomainResult.Failure)

        val incomeCat = useCase(
            name = "Income cat",
            categoryId = 9L,
            walletId = null,
            limitInput = "5000",
            currencyCodeRaw = "PHP",
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 31),
        )
        assertTrue(incomeCat is DomainResult.Failure)

        // Wallet-scoped budget must strictly adopt the wallet's USD currency (FR-BUD-007)
        val walletScoped = useCase(
            name = "US Trip",
            categoryId = null,
            walletId = 2L,
            limitInput = "500.00",
            currencyCodeRaw = "PHP", // ignored because walletId=2 is USD
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 31),
        )
        assertEquals(DomainResult.Success(11L), walletScoped)
        coVerify {
            budgetRepo.createBudget(
                name = "US Trip",
                categoryId = null,
                walletId = 2L,
                amountLimitMinor = 50_000L,
                currency = CurrencyCode.of("USD"),
                startDate = LocalDate.of(2026, 12, 1),
                endDate = LocalDate.of(2026, 12, 31),
                timestampMillis = 1_765_800_000_000L,
            )
        }
    }

    @Test
    fun `budget progress evaluates overlapping budgets independently with exact currency and date bounds`() {
        val useCase = ObserveBudgetsWithProgressUseCase(budgetRepo, txnRepo, fixedClock)
        val php = CurrencyCode.PHP
        val usd = CurrencyCode.of("USD")

        val dec1 = ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, manila).toInstant().toEpochMilli()
        val dec15 = ZonedDateTime.of(2026, 12, 15, 18, 0, 0, 0, manila).toInstant().toEpochMilli()
        val dec31End = ZonedDateTime.of(2026, 12, 31, 23, 59, 0, 0, manila).toInstant().toEpochMilli()
        val jan1 = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, manila).toInstant().toEpochMilli()

        val transactions = listOf(
            // Eligible PHP Food on Dec 1
            Transaction(1L, 1L, "Cash", 1L, "Food", TransactionKind.EXPENSE, Money(40_000L, php), null, dec1, false, null, false),
            // Eligible PHP Food on Dec 31
            Transaction(2L, 1L, "Cash", 1L, "Food", TransactionKind.EXPENSE, Money(45_000L, php), null, dec31End, false, null, false),
            // Eligible PHP Transport on Dec 15
            Transaction(3L, 1L, "Cash", 2L, "Transport", TransactionKind.EXPENSE, Money(30_000L, php), null, dec15, false, null, false),
            // Income -> excluded
            Transaction(4L, 1L, "Cash", 5L, "Salary", TransactionKind.INCOME, Money(500_000L, php), null, dec15, false, null, false),
            // Out of period (Jan 1) -> excluded
            Transaction(5L, 1L, "Cash", 1L, "Food", TransactionKind.EXPENSE, Money(10_000L, php), null, jan1, false, null, false),
            // USD expense -> excluded from PHP budget
            Transaction(6L, 2L, "USD", 1L, "Food", TransactionKind.EXPENSE, Money(50_000L, usd), null, dec15, false, null, false),
            // Trashed PHP Food -> excluded
            Transaction(7L, 1L, "Cash", 1L, "Food", TransactionKind.EXPENSE, Money(20_000L, php), null, dec15, true, dec15, false),
        )

        val overallBudget = Budget(
            id = 1L,
            name = "Dec Overall",
            categoryId = null,
            categoryName = null,
            walletId = null,
            walletName = null,
            limit = Money(100_000L, php),
            startDate = LocalDate.of(2026, 12, 1),
            endDate = LocalDate.of(2026, 12, 31),
            isArchived = false,
        )
        val foodBudget = overallBudget.copy(
            id = 2L,
            name = "Dec Food",
            categoryId = 1L,
            categoryName = "Food",
            limit = Money(100_000L, php),
        )

        // Overall budget includes Food (850) + Transport (300) = 1,150 -> 115% (Over budget)
        val overallProgress = useCase.computeProgress(overallBudget, transactions, warningThresholdPercent = 80)
        assertEquals(Money(115_000L, php), overallProgress.spent)
        assertEquals(Money(-15_000L, php), overallProgress.remaining)
        assertEquals(115, overallProgress.percentWhole)
        assertTrue(overallProgress.isOverBudget)
        assertFalse(overallProgress.isWarning)

        // Overlapping Food budget includes only Food (850) -> 85% (Warning >= 80%)
        val foodProgress = useCase.computeProgress(foodBudget, transactions, warningThresholdPercent = 80)
        assertEquals(Money(85_000L, php), foodProgress.spent)
        assertEquals(Money(15_000L, php), foodProgress.remaining)
        assertEquals(85, foodProgress.percentWhole)
        assertFalse(foodProgress.isOverBudget)
        assertTrue(foodProgress.isWarning)
    }
}
