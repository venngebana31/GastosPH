package com.gastosph.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.gastosph.app.core.notifications.LocalNotificationHelper
import com.gastosph.app.core.notifications.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point hosting the Hilt graph and offline WorkManager configuration.
 *
 * No network, analytics, crash-reporting, or cloud SDK is initialized here:
 * the application is fully offline (see specification "Critical scope baseline").
 */
@HiltAndroidApp
class GastosPhApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notificationHelper: LocalNotificationHelper

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        notificationHelper.ensureChannelsCreated()
        reminderScheduler.ensurePeriodicRemindersScheduled()
    }
}
