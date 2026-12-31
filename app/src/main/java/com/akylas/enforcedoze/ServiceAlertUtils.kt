package com.akylas.enforcedoze

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.preference.PreferenceManager

/**
 * Service-disabled notification and Quick Settings tile refresh helpers.
 * Extracted from [Utils] to keep the utility facade focused and under size limits.
 */
internal object ServiceAlertUtils {
    private const val DISABLED_NOTIFICATION_ID = 9876
    private const val CHANNEL_DISABLED = "CHANNEL_DISABLED"

    fun showDisabledNotification(context: Context) {
        val enabled = PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean("showDisabledNotification", false)
        if (!enabled || !Utils.isPostNotificationPermissionGranted(context)) return

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && notificationManager.getNotificationChannel(CHANNEL_DISABLED) == null) {
            val channel = NotificationChannel(
                CHANNEL_DISABLED,
                context.getString(R.string.notification_channel_disabled_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notification_channel_disabled_description)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val enableIntent = Intent(context, EnableForceDozeService::class.java).apply {
            action = "com.akylas.enforcedoze.ENABLE_FORCEDOZE"
            setPackage(context.packageName)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            enableIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DISABLED)
            .setSmallIcon(R.drawable.ic_battery_health)
            .setContentTitle(context.getString(R.string.enforcedoze_disabled_notif_title))
            .setContentText(context.getString(R.string.enforcedoze_disabled_notif_text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOngoing(false)
            .build()
        notificationManager.notify(DISABLED_NOTIFICATION_ID, notification)
    }

    fun hideDisabledNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(DISABLED_NOTIFICATION_ID)
    }

    fun updateTileState(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(context, ComponentName(context, ForceDozeTileService::class.java))
            }.onFailure { e ->
                Log.e("Utils", "Failed to update tile state: ${e.message}")
            }
        }
    }
}
