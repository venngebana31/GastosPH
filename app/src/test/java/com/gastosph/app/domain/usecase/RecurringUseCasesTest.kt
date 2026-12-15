package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.domain.model.OccurrenceStatus
import com.gastosph.app.domain.model.RecurrenceCalculator
import com.gastosph.app.domain.model.RecurrenceFrequency
import com.gastosph.app.domain.model.RecurrenceRule
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.repository.RecurringRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

class RecurringUseCasesTest {

    private val repo: RecurringRepository = mockk(relaxed = true)
    private val manila: ZoneId = ZoneId.of("Asia/Manila")
    private val today = LocalDate.of(2026, 12, 15)
    private val fixedClock = object : ClockProvider {
        override val zoneId: ZoneId = manila
        override val clock: Clock = Clock.fixed(today.atTime(10, 0).atZone(manila).toInstant(), manila)
    }

    @Test
    fun `recurrence calculator clamps month-end dates and preserves anchor day 31`() {
        val start = LocalDate.of(2026, 1, 31)
        val monthly = RecurrenceRule(RecurrenceFrequency.MONTHLY, 1)

        val feb = RecurrenceCalculator.nextDateAfter(start, monthly, LocalDate.of(2026, 1, 31))
        val mar = RecurrenceCalculator.nextDateAfter(start, monthly, feb!!)
        val apr = RecurrenceCalculator.nextDateAfter(start, monthly, mar!!)
        val may = RecurrenceCalculator.nextDateAfter(start, monthly, apr!!)

        assertEquals(LocalDate.of(2026, 2, 28), feb)
        assertEquals(LocalDate.of(2026, 3, 31), mar)
        assertEquals(LocalDate.of(2026, 4, 30), apr)
        assertEquals(LocalDate.of(2026, 5, 31), may)

        // Respects end date
        assertNull(
            RecurrenceCalculator.nextDateAfter(
                startDate = start,
                rule = monthly,
                currentDueDate = LocalDate.of(2026, 2, 28),
                endDate = LocalDate.of(2026, 3, 15),
            ),
        )
    }

    @Test
    fun `recurrence rule encodes and parses cleanly`() {
        val rule = RecurrenceRule(RecurrenceFrequency.WEEKLY, 2)
        assertEquals("WEEKLY:2", rule.encode())
        assertEquals("Every 2 weeks", rule.displayLabel())
        assertEquals(rule, RecurrenceRule.parse("WEEKLY:2"))
    }

    @Test
    fun `confirm creates transaction atomically while skip and postpone never create transactions`() = runTest {
        val occ = RecurringOccurrence(
            id = 5L,
            scheduleId = 1L,
            scheduleName = "Internet Bill",
            kind = TransactionKind.EXPENSE,
            walletId = 1L,
            walletName = "Bank",
            categoryId = 2L,
            categoryName = "Bills",
            amount = Money(150_000L, CurrencyCode.PHP),
            dueAtEpochMillis = fixedClock.nowEpochMillis(),
            status = OccurrenceStatus.PENDING,
            transactionId = null,
        )
        coEvery { repo.getOccurrenceById(5L) } returns occ
        coEvery {
            repo.confirmOccurrenceAtomically(any(), any(), any(), any(), any(), any(), any(), any(), any())
        } returns 88L

        val skipUseCase = SkipRecurringOccurrenceUseCase(repo, fixedClock)
        skipUseCase(5L)
        coVerify { repo.updateNonConfirmedStatus(5L, OccurrenceStatus.SKIPPED, any()) }
        coVerify(exactly = 0) {
            repo.confirmOccurrenceAtomically(any(), any(), any(), any(), any(), any(), any(), any(), any())
        }

        val postponeUseCase = PostponeRecurringOccurrenceUseCase(repo, fixedClock)
        postponeUseCase(5L, days = 3L)
        coVerify { repo.postponeOccurrence(5L, any(), any()) }
        coVerify(exactly = 0) {
            repo.confirmOccurrenceAtomically(any(), any(), any(), any(), any(), any(), any(), any(), any())
        }

        val confirmUseCase = ConfirmRecurringOccurrenceUseCase(repo, fixedClock)
        val result = confirmUseCase(5L)
        assertEquals(DomainResult.Success(88L), result)
        coVerify(exactly = 1) {
            repo.confirmOccurrenceAtomically(
                occurrenceId = 5L,
                walletId = 1L,
                categoryId = 2L,
                kind = TransactionKind.EXPENSE,
                amountMinor = 150_000L,
                currency = CurrencyCode.PHP,
                description = "Internet Bill",
                occurredAtEpochMillis = fixedClock.nowEpochMillis(),
                confirmedAtEpochMillis = fixedClock.nowEpochMillis(),
            )
        }
    }
}
