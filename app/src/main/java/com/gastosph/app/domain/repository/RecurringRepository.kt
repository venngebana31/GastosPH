package com.gastosph.app.domain.repository

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.domain.model.OccurrenceStatus
import com.gastosph.app.domain.model.RecurrenceRule
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.RecurringSchedule
import com.gastosph.app.domain.model.TransactionKind
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface RecurringRepository {
    fun observeSchedules(): Flow<List<RecurringSchedule>>
    fun observeActionableOccurrences(): Flow<List<RecurringOccurrence>>
    suspend fun getEnabledSchedulesSnapshot(): List<RecurringSchedule>
    suspend fun getOccurrenceById(occurrenceId: Long): RecurringOccurrence?

    suspend fun createSchedule(
        name: String,
        kind: TransactionKind,
        walletId: Long,
        categoryId: Long?,
        amountMinor: Long,
        currency: CurrencyCode,
        rule: RecurrenceRule,
        startDate: LocalDate,
        nextDueAtEpochMillis: Long,
        endDate: LocalDate?,
        timestampMillis: Long,
    ): Long

    suspend fun updateSchedule(
        scheduleId: Long,
        name: String,
        kind: TransactionKind,
        walletId: Long,
        categoryId: Long?,
        amountMinor: Long,
        currency: CurrencyCode,
        rule: RecurrenceRule,
        startDate: LocalDate,
        nextDueAtEpochMillis: Long,
        endDate: LocalDate?,
        isEnabled: Boolean,
        timestampMillis: Long,
    )

    suspend fun setScheduleEnabled(scheduleId: Long, isEnabled: Boolean, timestampMillis: Long)
    suspend fun advanceScheduleNextDue(
        scheduleId: Long,
        nextDueAtEpochMillis: Long,
        stillEnabled: Boolean,
        timestampMillis: Long,
    )

    suspend fun insertPendingOccurrenceIfMissing(
        scheduleId: Long,
        dueAtEpochMillis: Long,
        timestampMillis: Long,
    ): Boolean

    suspend fun confirmOccurrenceAtomically(
        occurrenceId: Long,
        walletId: Long,
        categoryId: Long?,
        kind: TransactionKind,
        amountMinor: Long,
        currency: CurrencyCode,
        description: String,
        occurredAtEpochMillis: Long,
        confirmedAtEpochMillis: Long,
    ): Long

    suspend fun updateNonConfirmedStatus(
        occurrenceId: Long,
        status: OccurrenceStatus,
        updatedAtEpochMillis: Long,
    )

    suspend fun postponeOccurrence(
        occurrenceId: Long,
        newDueAtEpochMillis: Long,
        updatedAtEpochMillis: Long,
    )
}
