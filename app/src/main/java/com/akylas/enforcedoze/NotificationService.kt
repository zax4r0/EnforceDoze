package com.akylas.enforcedoze

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import java.lang.ref.WeakReference

class NotificationService : NotificationListenerService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return Service.START_STICKY
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = WeakReference(this)
    }

    private fun getNotifications(): List<StatusBarNotification> {
        return try {
            activeNotifications.sortedBy { it.postTime }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    fun getPlayingPackageName(callback: (String?) -> Unit) {
        try {
            val notifications = getNotifications().filter {
                it.notification.category == Notification.CATEGORY_TRANSPORT ||
                    it.notification.category == Notification.CATEGORY_SERVICE
            }
            val playing = notifications.lastOrNull { sbn ->
                val token = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    sbn.notification.extras.getParcelable(
                        NotificationCompat.EXTRA_MEDIA_SESSION,
                        MediaSession.Token::class.java,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    sbn.notification.extras.getParcelable(NotificationCompat.EXTRA_MEDIA_SESSION)
                } ?: return@lastOrNull false

                val controller = MediaController(this, token)
                controller.playbackState?.state == PlaybackState.STATE_PLAYING
            }
            callback(playing?.packageName)
        } catch (_: SecurityException) {
            callback(null)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        instance = null
    }

    companion object {
        private var instance: WeakReference<NotificationService>? = null

        @JvmStatic
        fun getInstance(): NotificationService? = instance?.get()
    }
}
