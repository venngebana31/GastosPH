package com.gastosph.app.core.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gastosph.app.data.datastore.ProfilePreferencesDataSource
import com.gastosph.app.domain.usecase.GenerateDueRecurringOccurrencesUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Periodic local WorkManager worker that identifies due recurring occurrences and
 * posts a local reminder (spec §14, FR-REC-003, FR-REC-004, FR-REC-007).
 *
 * Never creates financial transactions automatically — explicit user confirmation
 * is always required (FR-REC-005). Requires no network connectivity.
 */
@HiltWorker
class RecurringReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val generateDueOccurrences: GenerateDueRecurringOccurrencesUseCase,
    private val profilePreferences: ProfilePreferencesDataSource,
    private val notificationHelper: LocalNotificationHelper,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = runCatching {
        val dueCount = generateDueOccurrences()
        val prefs = profilePreferences.profileFlow.first()
        if (prefs.isRecurringRemindersEnabled && dueCount > 0) {
            notificationHelper.showRecurringReminder(dueCount)
        }
        Result.success()
    }.getOrElse {
        Result.retry()
    }
}
