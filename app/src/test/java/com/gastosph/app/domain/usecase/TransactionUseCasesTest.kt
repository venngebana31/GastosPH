package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Transaction
import com.gastosph.app.domain.model.TransactionFilter
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.TransactionSortOrder
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.TransactionRepository
import com.gastosph.app.domain.repository.WalletRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class TransactionUseCasesTest {

    private val txnRepo: TransactionRepository = mockk(relaxed = true)
    private val walletRepo: WalletRepository = mockk(relaxed = true)
    private val categoryRepo: CategoryRepository = mockk(relaxed = true)
    private val manila: ZoneId = ZoneId.of("Asia/Manila")
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = manila
        override val clock: Clock = Clock.fixed(Instant.ofEpochMilli(1_765_800_000_000L), manila)
    }

    private val phpWallet = Wallet(
        id = 1L,
        name = "Cash",
        kind = WalletKind.CASH,
        currency = CurrencyCode.PHP,
        openingBalance = Money.zero(CurrencyCode.PHP),
        currentBalance = Money(100_000L, CurrencyCode.PHP),
        description = null,
        isArchived = false,
        createdAtEpochMillis = 0L,
        updatedAtEpochMillis = 0L,
    )

    @Test
    fun `saveTransaction rejects zero or negative amounts and mismatched category kinds`() = runTest {
        coEvery { walletRepo.getWalletById(1L) } returns phpWallet
        coEvery { categoryRepo.getCategoryById(10L) } returns Category(
            id = 10L,
            name = "Salary",
            kind = CategoryKind.INCOME,
            iconKey = null,
            colorKey = null,
            isDefault = true,
            isArchived = false,
        )

        val useCase = SaveTransactionUseCase(txnRepo, walletRepo, categoryRepo, fixedClock)

        val zeroResult = useCase(
            walletId = 1L,
            categoryId = null,
            kind = TransactionKind.EXPENSE,
            amountInput = "0",
            description = null,
            occurredAtEpochMillis = 1_000L,
        )
        assertTrue(zeroResult is DomainResult.Failure)

        val mismatchResult = useCase(
            walletId = 1L,
            categoryId = 10L, // INCOME category on an EXPENSE transaction
            kind = TransactionKind.EXPENSE,
            amountInput = "150.00",
            description = "Lunch",
            occurredAtEpochMillis = 1_000L,
        )
        assertTrue(mismatchResult is DomainResult.Failure)
        coVerify(exactly = 0) { txnRepo.createTransaction(any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `saveTransaction derives currency strictly from wallet`() = runTest {
        val jpyWallet = phpWallet.copy(
            id = 2L,
            name = "Tokyo Cash",
            currency = CurrencyCode.of("JPY"),
            openingBalance = Money.zero(CurrencyCode.of("JPY")),
            currentBalance = Money.zero(CurrencyCode.of("JPY")),
        )
        coEvery { walletRepo.getWalletById(2L) } returns jpyWallet
        coEvery { txnRepo.createTransaction(any(), any(), any(), any(), any(), any(), any(), any()) } returns 99L

        val useCase = SaveTransactionUseCase(txnRepo, walletRepo, categoryRepo, fixedClock)
        val result = useCase(
            walletId = 2L,
            categoryId = null,
            kind = TransactionKind.EXPENSE,
            amountInput = "1200",
            description = "Ramen",
            occurredAtEpochMillis = 5_000L,
        )

        assertEquals(DomainResult.Success(99L), result)
        coVerify {
            txnRepo.createTransaction(
                walletId = 2L,
                categoryId = null,
                kind = TransactionKind.EXPENSE,
                amountMinor = 1200L,
                currency = CurrencyCode.of("JPY"),
                description = "Ramen",
                occurredAtEpochMillis = 5_000L,
                timestampMillis = 1_765_800_000_000L,
            )
        }
    }

    @Test
    fun `filtered transactions applies search, kind, wallet, date range, and sort order`() {
        val useCase = ObserveFilteredTransactionsUseCase(txnRepo, fixedClock)
        val dec1 = ZonedDateTime.of(2026, 12, 1, 10, 0, 0, 0, manila).toInstant().toEpochMilli()
        val dec15 = ZonedDateTime.of(2026, 12, 15, 10, 0, 0, 0, manila).toInstant().toEpochMilli()

        val items = listOf(
            Transaction(1L, 1L, "Cash", 1L, "Food", TransactionKind.EXPENSE, Money(20_000L, CurrencyCode.PHP), "Lunch", dec1, false, null, false),
            Transaction(2L, 1L, "Cash", 2L, "Salary", TransactionKind.INCOME, Money(500_000L, CurrencyCode.PHP), "December pay", dec15, false, null, false),
            Transaction(3L, 2L, "BPI", 1L, "Food", TransactionKind.EXPENSE, Money(45_000L, CurrencyCode.PHP), "Dinner with team", dec15, false, null, true),
        )

        val foodExpensesHighFirst = useCase.applyFilter(
            items,
            TransactionFilter(
                kind = TransactionKind.EXPENSE,
                categoryId = 1L,
                sortOrder = TransactionSortOrder.AMOUNT_HIGH_TO_LOW,
            ),
        )
        assertEquals(listOf(3L, 1L), foodExpensesHighFirst.map { it.id })

        val searchByWallet = useCase.applyFilter(items, TransactionFilter(searchQuery = "bpi"))
        assertEquals(listOf(3L), searchByWallet.map { it.id })

        val dateWindow = useCase.applyFilter(
            items,
            TransactionFilter(
                startDate = LocalDate.of(2026, 12, 10),
                endDate = LocalDate.of(2026, 12, 20),
                sortOrder = TransactionSortOrder.OLDEST_FIRST,
            ),
        )
        assertEquals(listOf(2L, 3L), dateWindow.map { it.id })
    }
}
