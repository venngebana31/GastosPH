package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.Wallet
import com.gastosph.app.domain.model.WalletKind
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
import java.time.ZoneId

class WalletUseCasesTest {

    private val repo: WalletRepository = mockk(relaxed = true)
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Manila")
        override val clock: Clock = Clock.fixed(Instant.ofEpochMilli(1_765_800_000_000L), zoneId)
    }

    @Test
    fun `saveWallet validates blank name, invalid currency, and bad opening balance`() = runTest {
        val useCase = SaveWalletUseCase(repo, fixedClock)

        assertTrue(useCase(name = "  ", kind = WalletKind.CASH, currencyCodeRaw = "PHP", openingBalanceInput = "0", description = null) is DomainResult.Failure)
        assertTrue(useCase(name = "Cash", kind = WalletKind.CASH, currencyCodeRaw = "ZZZ", openingBalanceInput = "0", description = null) is DomainResult.Failure)
        assertTrue(useCase(name = "Cash", kind = WalletKind.CASH, currencyCodeRaw = "PHP", openingBalanceInput = "12.345", description = null) is DomainResult.Failure)
    }

    @Test
    fun `saveWallet creates valid wallet with exact minor units`() = runTest {
        coEvery { repo.createWallet(any(), any(), any(), any(), any(), any()) } returns 42L
        val useCase = SaveWalletUseCase(repo, fixedClock)

        val result = useCase(
            name = "  GCash  ",
            kind = WalletKind.EWALLET,
            currencyCodeRaw = "php",
            openingBalanceInput = "1,250.50",
            description = "Main e-wallet",
        )

        assertEquals(DomainResult.Success(42L), result)
        coVerify {
            repo.createWallet(
                name = "GCash",
                kind = WalletKind.EWALLET,
                currency = CurrencyCode.PHP,
                openingBalanceMinor = 125_050L,
                description = "Main e-wallet",
                timestampMillis = 1_765_800_000_000L,
            )
        }
    }

    @Test
    fun `saveWallet blocks changing currency when wallet already has transactions`() = runTest {
        val existing = Wallet(
            id = 1L,
            name = "BPI",
            kind = WalletKind.BANK,
            currency = CurrencyCode.PHP,
            openingBalance = Money.zero(CurrencyCode.PHP),
            currentBalance = Money(10_000L, CurrencyCode.PHP),
            description = null,
            isArchived = false,
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
        )
        coEvery { repo.getWalletById(1L) } returns existing
        coEvery { repo.countTransactions(1L) } returns 3

        val useCase = SaveWalletUseCase(repo, fixedClock)
        val result = useCase(
            walletId = 1L,
            name = "BPI",
            kind = WalletKind.BANK,
            currencyCodeRaw = "USD",
            openingBalanceInput = "0",
            description = null,
        )

        assertTrue(result is DomainResult.Failure)
        coVerify(exactly = 0) { repo.updateWallet(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `deleteWallet blocks deletion when transactions exist`() = runTest {
        coEvery { repo.countTransactions(5L) } returns 2
        val useCase = DeleteWalletUseCase(repo)

        val result = useCase(5L)
        assertTrue(result is DomainResult.Failure)
        coVerify(exactly = 0) { repo.deleteWallet(any()) }
    }
}
