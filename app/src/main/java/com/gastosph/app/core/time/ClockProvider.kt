package com.gastosph.app.core.time

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Abstraction over system clock and local time zone so date/time logic (lock timer,
 * budget boundaries, recurring schedules, reports) is deterministic in unit tests
 * (spec FR-TXN-009).
 */
interface ClockProvider {
    val clock: Clock
    val zoneId: ZoneId

    fun nowEpochMillis(): Long = clock.millis()
    fun nowInstant(): Instant = clock.instant()
    fun today(): LocalDate = LocalDate.now(clock)
}

@Singleton
class SystemClockProvider @Inject constructor() : ClockProvider {
    override val clock: Clock
        get() = Clock.systemDefaultZone()

    override val zoneId: ZoneId
        get() = ZoneId.systemDefault()
}
