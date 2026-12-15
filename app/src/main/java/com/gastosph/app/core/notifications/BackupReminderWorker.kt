package com.gastosph.app.core.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gastosph.app.data.datastore.ProfilePreferencesDataSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Periodic local backup reminder worker (spec FR-BKP-012, §14). Offline only.
 */
@HiltWorker
class BackupReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val profilePreferences: ProfilePreferencesDataSource,
    private val notificationHelper: LocalNotificationHelper,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = runCatching {
        val prefs = profilePreferences.profileFlow.first()
        if (prefs.isSetupCompleted && prefs.isBackupReminderEnabled) {
            notificationHelper.showBackupReminder()
        }
        Result.success()
    }.getOrElse {
        Result.retry()
    }
}
