package com.gastosph.app.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gastosph.app.MainActivity
import com.gastosph.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-only notification channels and helpers (spec FR-REC-007, FR-BUD-006, FR-BKP-012,
 * NFR-SEC-005).
 *
 * Notifications intentionally omit sensitive monetary figures so lock-screen previews
 * never expose personal financial totals.
 */
@Singleton
class LocalNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun ensureChannelsCreated() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_RECURRING,
                "Recurring reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Local reminders for upcoming recurring income and expenses"
            },
            NotificationChannel(
                CHANNEL_BUDGETS,
                "Budget warnings",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Local alerts when spending approaches a budget limit"
            },
            NotificationChannel(
                CHANNEL_BACKUP,
                "Backup reminders",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Periodic reminders to export an encrypted local backup"
            },
        )
        channels.forEach(manager::createNotificationChannel)
    }

    fun hasNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun showRecurringReminder(dueCount: Int) {
        if (dueCount <= 0 || !hasNotificationPermission()) return
        ensureChannelsCreated()

        val title = if (dueCount == 1) {
            "1 recurring item is due"
        } else {
            "$dueCount recurring items are due"
        }
        val body = "Open GastosPH to confirm, skip, or postpone before any transaction is recorded."
        postNotification(
            channelId = CHANNEL_RECURRING,
            notificationId = NOTIFICATION_ID_RECURRING,
            title = title,
            body = body,
        )
    }

    fun showBackupReminder() {
        if (!hasNotificationPermission()) return
        ensureChannelsCreated()
        postNotification(
            channelId = CHANNEL_BACKUP,
            notificationId = NOTIFICATION_ID_BACKUP,
            title = "Time for a local backup",
            body = "Export an encrypted backup from Settings to keep your offline records safe.",
        )
    }

    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and notify; fail silently.
        }
    }

    companion object {
        const val CHANNEL_RECURRING = "gastosph_recurring_reminders"
        const val CHANNEL_BUDGETS = "gastosph_budget_warnings"
        const val CHANNEL_BACKUP = "gastosph_backup_reminders"
        private const val NOTIFICATION_ID_RECURRING = 1001
        private const val NOTIFICATION_ID_BACKUP = 1003
    }
}
