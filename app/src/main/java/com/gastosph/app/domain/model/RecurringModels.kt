package com.gastosph.app.domain.model

import com.gastosph.app.core.money.Money
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Structured recurrence frequencies (spec OD-010). */
enum class RecurrenceFrequency(val singularLabel: String, val pluralLabel: String) {
    DAILY("day", "days"),
    WEEKLY("week", "weeks"),
    MONTHLY("month", "months"),
    YEARLY("year", "years"),
}

/**
 * Structured recurrence rule (`<FREQUENCY>:<INTERVAL>`, e.g. `"MONTHLY:1"`, `"WEEKLY:2"`).
 */
data class RecurrenceRule(
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
) {
    init {
        require(interval >= 1) { "Recurrence interval must be at least 1" }
    }

    fun encode(): String = "${frequency.name}:$interval"

    fun displayLabel(): String = when (interval) {
        1 -> when (frequency) {
            RecurrenceFrequency.DAILY -> "Daily"
            RecurrenceFrequency.WEEKLY -> "Weekly"
            RecurrenceFrequency.MONTHLY -> "Monthly"
            RecurrenceFrequency.YEARLY -> "Yearly"
        }
        else -> "Every $interval ${frequency.pluralLabel}"
    }

    companion object {
        fun parse(encoded: String): RecurrenceRule {
            val parts = encoded.trim().split(":")
            require(parts.size == 2) { "Invalid recurrence rule: '$encoded'" }
            val frequency = RecurrenceFrequency.valueOf(parts[0].uppercase())
            val interval = parts[1].toInt()
            return RecurrenceRule(frequency = frequency, interval = interval)
        }
    }
}

/**
 * Anchor-preserving recurrence date calculator (OD-010):
 * Clamps month-end dates to the last valid day of shorter months (e.g., Jan 31 -> Feb 28/29)
 * while preserving the original anchor day on subsequent months (Mar 31, Apr 30, May 31).
 */
object RecurrenceCalculator {

    fun dateForStep(startDate: LocalDate, rule: RecurrenceRule, stepIndex: Long): LocalDate {
        require(stepIndex >= 0L) { "Step index must be non-negative" }
        val delta = stepIndex * rule.interval.toLong()
        return when (rule.frequency) {
            RecurrenceFrequency.DAILY -> startDate.plusDays(delta)
            RecurrenceFrequency.WEEKLY -> startDate.plusWeeks(delta)
            RecurrenceFrequency.MONTHLY -> startDate.plusMonths(delta)
            RecurrenceFrequency.YEARLY -> startDate.plusYears(delta)
        }
    }

    /**
     * Returns the next scheduled occurrence date strictly after [currentDueDate],
     * anchored on [startDate]. Returns `null` if [endDate] is set and exceeded.
     */
    fun nextDateAfter(
        startDate: LocalDate,
        rule: RecurrenceRule,
        currentDueDate: LocalDate,
        endDate: LocalDate? = null,
    ): LocalDate? {
        if (currentDueDate.isBefore(startDate)) {
            return startDate.takeIf { endDate == null || !it.isAfter(endDate) }
        }
        val estimatedStep = when (rule.frequency) {
            RecurrenceFrequency.DAILY -> ChronoUnit.DAYS.between(startDate, currentDueDate) / rule.interval
            RecurrenceFrequency.WEEKLY -> ChronoUnit.WEEKS.between(startDate, currentDueDate) / rule.interval
            RecurrenceFrequency.MONTHLY -> ChronoUnit.MONTHS.between(startDate, currentDueDate) / rule.interval
            RecurrenceFrequency.YEARLY -> ChronoUnit.YEARS.between(startDate, currentDueDate) / rule.interval
        }.coerceAtLeast(0L)

        var step = estimatedStep
        var candidate = dateForStep(startDate, rule, step)
        while (!candidate.isAfter(currentDueDate)) {
            step++
            candidate = dateForStep(startDate, rule, step)
        }
        return if (endDate != null && candidate.isAfter(endDate)) null else candidate
    }
}

enum class OccurrenceStatus {
    PENDING,
    CONFIRMED,
    SKIPPED,
    POSTPONED,
}

data class RecurringSchedule(
    val id: Long,
    val name: String,
    val kind: TransactionKind,
    val walletId: Long,
    val walletName: String,
    val categoryId: Long?,
    val categoryName: String?,
    val amount: Money,
    val rule: RecurrenceRule,
    val startDate: LocalDate,
    val nextDueAtEpochMillis: Long,
    val endDate: LocalDate?,
    val isEnabled: Boolean,
)

data class RecurringOccurrence(
    val id: Long,
    val scheduleId: Long,
    val scheduleName: String,
    val kind: TransactionKind,
    val walletId: Long,
    val walletName: String,
    val categoryId: Long?,
    val categoryName: String?,
    val amount: Money,
    val dueAtEpochMillis: Long,
    val status: OccurrenceStatus,
    val transactionId: Long?,
)
