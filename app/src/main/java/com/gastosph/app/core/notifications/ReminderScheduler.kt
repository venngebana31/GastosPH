package com.gastosph.app.core.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules durable, offline-only WorkManager periodic reminders (spec §14).
 *
 * Uses [Constraints.NONE] (no network requirement) and avoids exact alarm APIs (§3.10).
 */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun ensurePeriodicRemindersScheduled(backupIntervalDays: Long = DEFAULT_BACKUP_DAYS) {
        val workManager = WorkManager.getInstance(context)

        val recurringRequest = PeriodicWorkRequestBuilder<RecurringReminderWorker>(
            repeatInterval = 12L,
            repeatIntervalTimeUnit = TimeUnit.HOURS,
        )
            .setConstraints(Constraints.NONE)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_RECURRING_REMINDERS,
            ExistingPeriodicWorkPolicy.KEEP,
            recurringRequest,
        )

        val safeBackupDays = backupIntervalDays.coerceAtLeast(1L)
        val backupRequest = PeriodicWorkRequestBuilder<BackupReminderWorker>(
            repeatInterval = safeBackupDays,
            repeatIntervalTimeUnit = TimeUnit.DAYS,
        )
            .setConstraints(Constraints.NONE)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_BACKUP_REMINDERS,
            ExistingPeriodicWorkPolicy.KEEP,
            backupRequest,
        )
    }

    fun updateBackupReminderSchedule(enabled: Boolean, intervalDays: Long) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_BACKUP_REMINDERS)
            return
        }
        val request = PeriodicWorkRequestBuilder<BackupReminderWorker>(
            repeatInterval = intervalDays.coerceAtLeast(1L),
            repeatIntervalTimeUnit = TimeUnit.DAYS,
        )
            .setConstraints(Constraints.NONE)
            .build()
        workManager.enqueueUniquePeriodicWork(
            WORK_BACKUP_REMINDERS,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    private companion object {
        const val WORK_RECURRING_REMINDERS = "gastosph_recurring_reminders_periodic"
        const val WORK_BACKUP_REMINDERS = "gastosph_backup_reminders_periodic"
        const val DEFAULT_BACKUP_DAYS = 14L
    }
}
