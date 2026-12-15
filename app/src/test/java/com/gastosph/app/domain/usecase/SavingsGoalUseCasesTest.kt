package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.SavingsGoal
import com.gastosph.app.domain.repository.SavingsGoalRepository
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
import java.time.ZoneId

class SavingsGoalUseCasesTest {

    private val repo: SavingsGoalRepository = mockk(relaxed = true)
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = ZoneId.of("Asia/Manila")
        override val clock: Clock = Clock.fixed(Instant.ofEpochMilli(2_000_000L), zoneId)
    }

    @Test
    fun `saveSavingsGoal blocks currency change once contributions exist`() = runTest {
        val existing = SavingsGoal(
            id = 4L,
            name = "Emergency Fund",
            description = null,
            target = Money(1_000_000L, CurrencyCode.PHP),
            saved = Money(250_000L, CurrencyCode.PHP),
            targetDate = null,
            isArchived = false,
        )
        coEvery { repo.getGoalById(4L) } returns existing
        coEvery { repo.countContributions(4L) } returns 2

        val useCase = SaveSavingsGoalUseCase(repo, fixedClock)
        val result = useCase(
            goalId = 4L,
            name = "Emergency Fund",
            description = null,
            targetInput = "10000",
            currencyCodeRaw = "USD",
            targetDate = null,
        )

        assertTrue(result is DomainResult.Failure)
        coVerify(exactly = 0) { repo.updateGoal(any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `addSavingsContribution uses goal currency and rejects non-positive amounts`() = runTest {
        val goal = SavingsGoal(
            id = 7L,
            name = "Japan Trip",
            description = null,
            target = Money(200_000L, CurrencyCode.of("JPY")),
            saved = Money(50_000L, CurrencyCode.of("JPY")),
            targetDate = null,
            isArchived = false,
        )
        coEvery { repo.getGoalById(7L) } returns goal
        coEvery { repo.addContribution(any(), any(), any(), any(), any(), any()) } returns 12L

        val useCase = AddSavingsContributionUseCase(repo, fixedClock)

        assertTrue(useCase(goalId = 7L, amountInput = "0", note = null) is DomainResult.Failure)
        assertTrue(useCase(goalId = 7L, amountInput = "100.5", note = null) is DomainResult.Failure) // JPY has 0 decimals

        val ok = useCase(goalId = 7L, amountInput = "15000", note = "  Bonus  ")
        assertEquals(DomainResult.Success(12L), ok)
        coVerify {
            repo.addContribution(
                goalId = 7L,
                amountMinor = 15_000L,
                currency = CurrencyCode.of("JPY"),
                contributedAtEpochMillis = 2_000_000L,
                note = "Bonus",
                timestampMillis = 2_000_000L,
            )
        }
    }

    @Test
    fun `savings goal derives completion and remaining amount accurately`() {
        val inProgress = SavingsGoal(
            id = 1L,
            name = "Laptop",
            description = null,
            target = Money(500_000L, CurrencyCode.PHP),
            saved = Money(200_000L, CurrencyCode.PHP),
            targetDate = null,
            isArchived = false,
        )
        assertFalse(inProgress.isCompleted)
        assertEquals(40, inProgress.percentWhole)
        assertEquals(Money(300_000L, CurrencyCode.PHP), inProgress.remaining)

        val completed = inProgress.copy(saved = Money(550_000L, CurrencyCode.PHP))
        assertTrue(completed.isCompleted)
        assertEquals(110, completed.percentWhole)
        assertEquals(Money.zero(CurrencyCode.PHP), completed.remaining)
    }
}
