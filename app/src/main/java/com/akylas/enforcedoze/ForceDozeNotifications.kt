package com.akylas.enforcedoze

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat

/**
 * Notification channel setup and foreground/tip builders for [ForceDozeService].
 * Handles Android 14+ `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` and Android 12+ silent fallback.
 */
internal class ForceDozeNotifications(private val service: Service) {

    companion object {
        private const val CHANNEL_STATS = "CHANNEL_STATS"
        private const val CHANNEL_TIPS = "CHANNEL_TIPS"
        private const val CHANNEL_SILENT = "CHANNEL_SILENT"
        private const val PERSISTENT_NOTIF_ID = 1234
        private const val BATTERY_OPT_TIP_NOTIF_ID = 8765
    }

    private val appContext = service.applicationContext
    private val statsBuilder = NotificationCompat.Builder(service, CHANNEL_STATS)

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = service.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_STATS,
                service.getString(R.string.notification_channel_stats_name),
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = service.getString(R.string.notification_channel_stats_description)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TIPS,
                service.getString(R.string.notification_channel_tips_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = service.getString(R.string.notification_channel_tips_description)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SILENT,
                service.getString(R.string.notification_channel_silent_name),
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = service.getString(R.string.notification_channel_silent_description)
                setSound(null, null)
                setShowBadge(false)
            }
        )
    }

    fun updateForeground(showPersistentNotif: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ requires a foreground notification for any active foreground service.
            if (showPersistentNotif) {
                showPersistent()
            } else {
                showSilent()
            }
        } else {
            if (showPersistentNotif) {
                showPersistent()
            } else {
                service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
            }
        }
    }

    fun showPersistent() {
        val pi = createMainActivityPendingIntent()
        val n = statsBuilder
            .setStyle(NotificationCompat.BigTextStyle().bigText(service.getString(R.string.stats_no_data)))
            .setSmallIcon(R.drawable.ic_battery_health)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        startForegroundCompat(n)
    }

    fun updatePersistent(lastOff: String, timeSpentDozing: Int, batteryUsage: Int) {
        val pi = createMainActivityPendingIntent()
        val n = statsBuilder
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(service.getString(R.string.stats_long_text, lastOff, timeSpentDozing, batteryUsage))
                    .setSummaryText(service.getString(R.string.stats_summary_text, batteryUsage))
            )
            .setShowWhen(false)
            .setSmallIcon(R.drawable.ic_battery_health)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        startForegroundCompat(n)
    }

    fun showSilent() {
        val notificationIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, service.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_SILENT)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pi = PendingIntent.getActivity(
            appContext,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(service, CHANNEL_SILENT)
            .setSmallIcon(R.drawable.ic_battery_health)
            .setContentTitle(service.getString(R.string.silent_notification_title))
            .setContentText(service.getString(R.string.silent_notification_text))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .build()
        startForegroundCompat(n)
    }

    fun showBatteryOptimizationTip() {
        if (!Utils.isPostNotificationPermissionGranted(appContext)) return
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val pi = PendingIntent.getActivity(appContext, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(service, CHANNEL_TIPS)
            .setContentTitle("EnforceDoze")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Add EnforceDoze to Unrestricted battery mode so Android never delays restoring your sensors or radios when waking up."
                )
            )
            .setSmallIcon(R.drawable.ic_battery_health)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        val nm = service.getSystemService(Service.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(BATTERY_OPT_TIP_NOTIF_ID, n)
    }

    private fun createMainActivityPendingIntent(): PendingIntent {
        val notificationIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            service.startForeground(PERSISTENT_NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            service.startForeground(PERSISTENT_NOTIF_ID, notification)
        }
    }
}
