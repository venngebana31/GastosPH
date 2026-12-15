package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.NewReceiptItemInput
import com.gastosph.app.domain.repository.ReceiptRepository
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

class SaveReviewedReceiptUseCaseTest {

    private val receiptRepo: ReceiptRepository = mockk(relaxed = true)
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
    fun `rejects income category, blank item names, and invalid item quantities`() = runTest {
        coEvery { walletRepo.getWalletById(1L) } returns phpWallet
        coEvery { categoryRepo.getCategoryById(9L) } returns Category(
            id = 9L,
            name = "Salary",
            kind = CategoryKind.INCOME,
            iconKey = null,
            colorKey = null,
            isDefault = true,
            isArchived = false,
        )

        val useCase = SaveReviewedReceiptUseCase(receiptRepo, walletRepo, categoryRepo, fixedClock)

        val wrongCat = useCase(
            walletId = 1L,
            categoryId = 9L,
            storeName = "Store",
            purchaseDate = LocalDate.of(2026, 12, 15),
            totalAmountInput = "100.00",
            description = null,
            items = emptyList(),
            stagingImageFile = null,
        )
        assertTrue(wrongCat is DomainResult.Failure)

        val badQty = useCase(
            walletId = 1L,
            categoryId = null,
            storeName = "Store",
            purchaseDate = LocalDate.of(2026, 12, 15),
            totalAmountInput = "100.00",
            description = null,
            items = listOf(ReviewedReceiptItemInput("Milk", "1.2345", "50.00")),
            stagingImageFile = null,
        )
        assertTrue(badQty is DomainResult.Failure)

        val blankName = useCase(
            walletId = 1L,
            categoryId = null,
            storeName = "Store",
            purchaseDate = LocalDate.of(2026, 12, 15),
            totalAmountInput = "100.00",
            description = null,
            items = listOf(ReviewedReceiptItemInput("  ", "1", "50.00")),
            stagingImageFile = null,
        )
        assertTrue(blankName is DomainResult.Failure)
    }

    @Test
    fun `commits exactly one expense transaction with receipt and validated items`() = runTest {
        coEvery { walletRepo.getWalletById(1L) } returns phpWallet
        coEvery {
            receiptRepo.saveExpenseWithReceiptAtomically(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(),
            )
        } returns 77L

        val useCase = SaveReviewedReceiptUseCase(receiptRepo, walletRepo, categoryRepo, fixedClock)
        val result = useCase(
            walletId = 1L,
            categoryId = null,
            storeName = "Local Market",
            purchaseDate = LocalDate.of(2026, 12, 15),
            totalAmountInput = "250.00",
            description = "",
            items = listOf(
                ReviewedReceiptItemInput("Rice", "2", "100.00"),
                ReviewedReceiptItemInput("Eggs", "1", "50.00"),
            ),
            stagingImageFile = null,
        )

        assertEquals(DomainResult.Success(77L), result)
        coVerify(exactly = 1) {
            receiptRepo.saveExpenseWithReceiptAtomically(
                walletId = 1L,
                categoryId = null,
                totalAmountMinor = 25_000L,
                currency = CurrencyCode.PHP,
                description = "Local Market",
                occurredAtEpochMillis = any(),
                storeName = "Local Market",
                purchaseDate = LocalDate.of(2026, 12, 15),
                stagingImageFile = null,
                items = match<List<NewReceiptItemInput>> { list ->
                    list.size == 2 &&
                        list[0].itemName == "Rice" &&
                        list[0].quantity.storageText == "2" &&
                        list[0].unitPriceMinor == 10_000L &&
                        list[1].itemName == "Eggs"
                },
                timestampMillis = 1_765_800_000_000L,
            )
        }
    }
}
