package com.akylas.enforcedoze

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Dynamic screen, lock, power, and idle-mode broadcast receiver registered by [ForceDozeService].
 * Uses explicit `RECEIVER_EXPORTED` flags on Android 14+ and delegates state transitions via [Callbacks].
 */
internal class ForceDozeReceiver(private val callbacks: Callbacks) : BroadcastReceiver() {

    interface Callbacks {
        fun onUserPresent(context: Context)
        fun onScreenOn(context: Context)
        fun onScreenOff(context: Context, lockTimeoutMs: Int)
        fun onPowerConnected(context: Context)
        fun onDeviceIdleModeChanged(context: Context)
    }

    companion object {
        fun buildIntentFilter(): IntentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                addAction("android.os.action.LIGHT_DEVICE_IDLE_MODE_CHANGED")
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val lockTimeoutMs = Settings.Secure.getInt(
            context.contentResolver,
            "lock_screen_lock_after_timeout",
            5000,
        ).let { if (it <= 0) 1000 else it }

        when (action) {
            Intent.ACTION_USER_PRESENT -> callbacks.onUserPresent(context)
            Intent.ACTION_SCREEN_ON -> callbacks.onScreenOn(context)
            Intent.ACTION_SCREEN_OFF -> callbacks.onScreenOff(context, lockTimeoutMs)
            Intent.ACTION_POWER_CONNECTED -> callbacks.onPowerConnected(context)
            PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED -> callbacks.onDeviceIdleModeChanged(context)
        }
    }
}
