package com.gastosph.app.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Documented local-date and time-zone strategy (spec §18.3, FR-TXN-009):
 *
 * - Event timestamps (`occurred_at`, `created_at`, `updated_at`, `trashed_at`,
 *   `contributed_at`, `due_at`, `confirmed_at`) are stored as UTC epoch milliseconds (`Long`).
 * - Calendar dates (`start_date`, `end_date`, `target_date`, `purchase_date`) are stored
 *   as ISO-8601 strings (`YYYY-MM-DD`), which sort lexicographically in SQLite and map
 *   losslessly to [LocalDate].
 * - Budget and report period queries convert inclusive `[startDate, endDate]` local dates
 *   to half-open UTC epoch-millisecond bounds `[startInclusiveMillis, endExclusiveMillis)`
 *   in the user's [ZoneId], handling DST transitions accurately.
 */
object DateTimeStrategy {

    private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun formatLocalDate(date: LocalDate): String = date.format(ISO_DATE)

    fun parseLocalDate(isoDate: String): LocalDate = LocalDate.parse(isoDate, ISO_DATE)

    fun epochMillisToLocalDate(epochMillis: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    /**
     * Returns `[startInclusiveMillis, endExclusiveMillis)` covering every instant whose
     * local calendar date in [zoneId] falls in `[startDate, endDate]` inclusive.
     */
    fun localDateRangeToEpochBounds(
        startDate: LocalDate,
        endDate: LocalDate,
        zoneId: ZoneId,
    ): EpochRange {
        require(!endDate.isBefore(startDate)) {
            "End date ($endDate) must not be before start date ($startDate)"
        }
        val startInclusive = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endExclusive = endDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return EpochRange(startInclusiveMillis = startInclusive, endExclusiveMillis = endExclusive)
    }
}

/** Half-open UTC epoch-millisecond range: `[startInclusiveMillis, endExclusiveMillis)`. */
data class EpochRange(
    val startInclusiveMillis: Long,
    val endExclusiveMillis: Long,
) {
    operator fun contains(epochMillis: Long): Boolean =
        epochMillis >= startInclusiveMillis && epochMillis < endExclusiveMillis
}
