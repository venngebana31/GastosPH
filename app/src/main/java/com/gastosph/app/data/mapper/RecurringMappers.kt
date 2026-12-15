package com.gastosph.app.data.mapper

import com.gastosph.app.core.money.CurrencyCode
import com.gastosph.app.core.money.Money
import com.gastosph.app.data.local.entity.RecurringOccurrenceEntity
import com.gastosph.app.data.local.entity.RecurringOccurrenceStatus
import com.gastosph.app.data.local.entity.RecurringScheduleEntity
import com.gastosph.app.domain.model.OccurrenceStatus
import com.gastosph.app.domain.model.RecurrenceRule
import com.gastosph.app.domain.model.RecurringOccurrence
import com.gastosph.app.domain.model.RecurringSchedule

fun RecurringOccurrenceStatus.toDomain(): OccurrenceStatus = when (this) {
    RecurringOccurrenceStatus.PENDING -> OccurrenceStatus.PENDING
    RecurringOccurrenceStatus.CONFIRMED -> OccurrenceStatus.CONFIRMED
    RecurringOccurrenceStatus.SKIPPED -> OccurrenceStatus.SKIPPED
    RecurringOccurrenceStatus.POSTPONED -> OccurrenceStatus.POSTPONED
}

fun OccurrenceStatus.toEntity(): RecurringOccurrenceStatus = when (this) {
    OccurrenceStatus.PENDING -> RecurringOccurrenceStatus.PENDING
    OccurrenceStatus.CONFIRMED -> RecurringOccurrenceStatus.CONFIRMED
    OccurrenceStatus.SKIPPED -> RecurringOccurrenceStatus.SKIPPED
    OccurrenceStatus.POSTPONED -> RecurringOccurrenceStatus.POSTPONED
}

fun RecurringScheduleEntity.toDomain(
    walletName: String,
    categoryName: String?,
): RecurringSchedule {
    val currency = CurrencyCode.of(currencyCode)
    return RecurringSchedule(
        id = id,
        name = name,
        kind = type.toDomain(),
        walletId = walletId,
        walletName = walletName,
        categoryId = categoryId,
        categoryName = categoryName,
        amount = Money(amountMinor, currency),
        rule = RecurrenceRule.parse(recurrenceRule),
        startDate = startDate,
        nextDueAtEpochMillis = nextDueAt,
        endDate = endDate,
        isEnabled = isEnabled,
    )
}

fun RecurringOccurrenceEntity.toDomain(
    schedule: RecurringSchedule,
): RecurringOccurrence = RecurringOccurrence(
    id = id,
    scheduleId = scheduleId,
    scheduleName = schedule.name,
    kind = schedule.kind,
    walletId = schedule.walletId,
    walletName = schedule.walletName,
    categoryId = schedule.categoryId,
    categoryName = schedule.categoryName,
    amount = schedule.amount,
    dueAtEpochMillis = dueAt,
    status = status.toDomain(),
    transactionId = transactionId,
)
