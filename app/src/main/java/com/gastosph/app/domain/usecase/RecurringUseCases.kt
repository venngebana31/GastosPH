package com.gastosph.app.domain.usecase

import com.gastosph.app.core.money.MoneyParseError
import com.gastosph.app.core.money.MoneyParseResult
import com.gastosph.app.core.money.MoneyParser
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.DateTimeStrategy
import com.gastosph.app.domain.model.OccurrenceStatus
import com.gastosph.app.domain.model.RecurrenceFrequency
import com.gastosph.app.domain.model.RecurrenceRule
import com.gastosph.app.domain.model.RecurrenceCalculator
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.RecurringSchedule
import com.gastosph.app.domain.model.TransactionKind
import com.gastosph.app.domain.model.toCategoryKind
import com.gastosph.app.domain.repository.CategoryRepository
import com.gastosph.app.domain.repository.RecurringRepository
import com.gastosph.app.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

class ObserveRecurringSchedulesUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
) {
    operator fun invoke(): Flow<List<RecurringSchedule>> =
        recurringRepository.observeSchedules()
}

class ObserveActionableOccurrencesUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
) {
    operator fun invoke(): Flow<List<RecurringOccurrence>> =
        recurringRepository.observeActionableOccurrences()
}

class SaveRecurringScheduleUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(
        scheduleId: Long? = null,
        name: String,
        kind: TransactionKind,
        walletId: Long?,
        categoryId: Long?,
        amountInput: String,
        frequency: RecurrenceFrequency,
        interval: Int,
        startDate: LocalDate,
        endDate: LocalDate?,
    ): DomainResult<Long> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return DomainResult.Failure("Schedule name is required.")
        }
        if (interval < 1) {
            return DomainResult.Failure("Interval must be at least 1.")
        }
        if (endDate != null && endDate.isBefore(startDate)) {
            return DomainResult.Failure("End date must be on or after the start date.")
        }
        if (walletId == null) {
            return DomainResult.Failure("Select a wallet first.")
        }
        val wallet = walletRepository.getWalletById(walletId)
            ?: return DomainResult.Failure("Selected wallet was not found.")

        if (categoryId != null) {
            val category = categoryRepository.getCategoryById(categoryId)
                ?: return DomainResult.Failure("Selected category was not found.")
            if (category.kind != kind.toCategoryKind()) {
                return DomainResult.Failure(
                    "Category \"${category.name}\" applies to ${category.kind.displayLabel} transactions only.",
                )
            }
        }

        val parsedAmount = when (
            val parsed = MoneyParser.parse(amountInput, wallet.currency, requirePositive = true)
        ) {
            is MoneyParseResult.Success -> parsed.money
            is MoneyParseResult.Failure -> return DomainResult.Failure(
                when (parsed.reason) {
                    MoneyParseError.BLANK -> "Amount is required."
                    MoneyParseError.MUST_BE_POSITIVE -> "Amount must be greater than zero."
                    MoneyParseError.TOO_MANY_DECIMALS ->
                        "At most ${wallet.currency.fractionDigits} decimal places allowed for ${wallet.currency.code}."
                    MoneyParseError.OUT_OF_RANGE -> "Amount is out of supported range."
                    MoneyParseError.INVALID_FORMAT -> "Enter a valid numeric amount."
                },
            )
        }

        val rule = RecurrenceRule(frequency = frequency, interval = interval)
        val nextDueMillis = startDate
            .atTime(9, 0)
            .atZone(clockProvider.zoneId)
            .toInstant()
            .toEpochMilli()
        val now = clockProvider.nowEpochMillis()

        return if (scheduleId == null) {
            val id = recurringRepository.createSchedule(
                name = trimmedName,
                kind = kind,
                walletId = wallet.id,
                categoryId = categoryId,
                amountMinor = parsedAmount.amountMinor,
                currency = wallet.currency,
                rule = rule,
                startDate = startDate,
                nextDueAtEpochMillis = nextDueMillis,
                endDate = endDate,
                timestampMillis = now,
            )
            DomainResult.Success(id)
        } else {
            recurringRepository.updateSchedule(
                scheduleId = scheduleId,
                name = trimmedName,
                kind = kind,
                walletId = wallet.id,
                categoryId = categoryId,
                amountMinor = parsedAmount.amountMinor,
                currency = wallet.currency,
                rule = rule,
                startDate = startDate,
                nextDueAtEpochMillis = nextDueMillis,
                endDate = endDate,
                isEnabled = true,
                timestampMillis = now,
            )
            DomainResult.Success(scheduleId)
        }
    }
}

class ToggleRecurringScheduleUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(scheduleId: Long, enabled: Boolean) {
        recurringRepository.setScheduleEnabled(scheduleId, enabled, clockProvider.nowEpochMillis())
    }
}

/**
 * Identifies due recurring occurrences locally without creating any financial transactions
 * (FR-REC-003, FR-REC-005). Returns the total number of due pending occurrences awaiting
 * explicit user confirmation.
 */
class GenerateDueRecurringOccurrencesUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(): Int {
        val now = clockProvider.nowEpochMillis()
        val today = clockProvider.today()
        val zoneId = clockProvider.zoneId
        val enabledSchedules = recurringRepository.getEnabledSchedulesSnapshot()

        for (schedule in enabledSchedules) {
            var dueDate = DateTimeStrategy.epochMillisToLocalDate(schedule.nextDueAtEpochMillis, zoneId)
            var dueMillis = schedule.nextDueAtEpochMillis
            var generatedAny = false
            var safetySteps = 0

            while (!dueDate.isAfter(today) && safetySteps < MAX_CATCHUP_OCCURRENCES) {
                if (schedule.endDate != null && dueDate.isAfter(schedule.endDate)) {
                    recurringRepository.advanceScheduleNextDue(
                        scheduleId = schedule.id,
                        nextDueAtEpochMillis = dueMillis,
                        stillEnabled = false,
                        timestampMillis = now,
                    )
                    break
                }

                recurringRepository.insertPendingOccurrenceIfMissing(
                    scheduleId = schedule.id,
                    dueAtEpochMillis = dueMillis,
                    timestampMillis = now,
                )
                generatedAny = true

                val nextDate = RecurrenceCalculator.nextDateAfter(
                    startDate = schedule.startDate,
                    rule = schedule.rule,
                    currentDueDate = dueDate,
                    endDate = schedule.endDate,
                )
                if (nextDate == null) {
                    recurringRepository.advanceScheduleNextDue(
                        scheduleId = schedule.id,
                        nextDueAtEpochMillis = dueMillis,
                        stillEnabled = false,
                        timestampMillis = now,
                    )
                    generatedAny = false
                    break
                }

                dueDate = nextDate
                dueMillis = nextDate.atTime(9, 0).atZone(zoneId).toInstant().toEpochMilli()
                safetySteps++
            }

            if (generatedAny) {
                recurringRepository.advanceScheduleNextDue(
                    scheduleId = schedule.id,
                    nextDueAtEpochMillis = dueMillis,
                    stillEnabled = true,
                    timestampMillis = now,
                )
            }
        }

        val actionable = recurringRepository.observeActionableOccurrences().first()
        return actionable.count { it.dueAtEpochMillis <= now || !DateTimeStrategy.epochMillisToLocalDate(it.dueAtEpochMillis, zoneId).isAfter(today) }
    }

    private companion object {
        const val MAX_CATCHUP_OCCURRENCES = 24
    }
}

/**
 * Explicit user confirmation: atomically creates the actual financial transaction and
 * marks the occurrence CONFIRMED (spec FR-REC-005, §23).
 */
class ConfirmRecurringOccurrenceUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(occurrenceId: Long): DomainResult<Long> {
        val occurrence = recurringRepository.getOccurrenceById(occurrenceId)
            ?: return DomainResult.Failure("Recurring occurrence not found.")
        val now = clockProvider.nowEpochMillis()
        val txnId = recurringRepository.confirmOccurrenceAtomically(
            occurrenceId = occurrence.id,
            walletId = occurrence.walletId,
            categoryId = occurrence.categoryId,
            kind = occurrence.kind,
            amountMinor = occurrence.amount.amountMinor,
            currency = occurrence.amount.currency,
            description = occurrence.scheduleName,
            occurredAtEpochMillis = now,
            confirmedAtEpochMillis = now,
        )
        return DomainResult.Success(txnId)
    }
}

/** Skips an occurrence without creating any financial transaction (FR-REC-006). */
class SkipRecurringOccurrenceUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(occurrenceId: Long) {
        recurringRepository.updateNonConfirmedStatus(
            occurrenceId = occurrenceId,
            status = OccurrenceStatus.SKIPPED,
            updatedAtEpochMillis = clockProvider.nowEpochMillis(),
        )
    }
}

/** Postpones an occurrence forward by [days] without creating any transaction (FR-REC-006). */
class PostponeRecurringOccurrenceUseCase @Inject constructor(
    private val recurringRepository: RecurringRepository,
    private val clockProvider: ClockProvider,
) {
    suspend operator fun invoke(occurrenceId: Long, days: Long = DEFAULT_POSTPONE_DAYS) {
        require(days >= 1L) { "Postpone days must be at least 1" }
        val occurrence = recurringRepository.getOccurrenceById(occurrenceId) ?: return
        val zoneId = clockProvider.zoneId
        val baseDate = maxOf(
            clockProvider.today(),
            DateTimeStrategy.epochMillisToLocalDate(occurrence.dueAtEpochMillis, zoneId),
        )
        val newDueMillis = baseDate.plusDays(days)
            .atTime(9, 0)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
        recurringRepository.postponeOccurrence(
            occurrenceId = occurrenceId,
            newDueAtEpochMillis = newDueMillis,
            updatedAtEpochMillis = clockProvider.nowEpochMillis(),
        )
    }

    companion object {
        const val DEFAULT_POSTPONE_DAYS = 3L
    }
}
