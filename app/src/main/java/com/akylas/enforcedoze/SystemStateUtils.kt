package com.akylas.enforcedoze

import android.Manifest
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * Permission inspection and read/write helpers for system, radio, call, and display state.
 * Extracted from [Utils] to keep core service orchestration and platform probes separate.
 */
internal object SystemStateUtils {

    fun isWriteSettingsPermissionGranted(context: Context): Boolean =
        Settings.System.canWrite(context)

    fun isDumpPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.DUMP) == PackageManager.PERMISSION_GRANTED

    fun isPostNotificationPermissionGranted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun isReadPhoneStatePermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    fun isUsageStatsPermissionGranted(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        } else {
            // checkOpNoThrow is required on API < 29 before unsafeCheckOpNoThrow existed.
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    fun isReadLogsPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED

    fun isSecureSettingsPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun setAutoRotateEnabled(context: Context, enabled: Boolean) {
        Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (enabled) 1 else 0)
    }

    fun isAutoRotateEnabled(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1

    fun isAutoBrightnessEnabled(context: Context): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }.getOrDefault(false)

    fun setAutoBrightnessEnabled(context: Context, enabled: Boolean) {
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            if (enabled) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
    }

    fun isUserInCommunicationCall(context: Context): Boolean {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return manager.mode == AudioManager.MODE_IN_CALL || manager.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    fun isUserInCall(context: Context): Boolean {
        if (!isReadPhoneStatePermissionGranted(context)) return false
        val manager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        // TelephonyCallback requires an executor registration; legacy callState suffices for one-shot check.
        @Suppress("DEPRECATION")
        val state = manager.callState
        return state == TelephonyManager.CALL_STATE_OFFHOOK || state == TelephonyManager.CALL_STATE_RINGING
    }

    fun isMobileDataEnabled(context: Context): Boolean {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        if (tm.simState != TelephonyManager.SIM_STATE_READY) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isReadPhoneStatePermissionGranted(context)) {
                tm.isDataEnabled
            } else {
                tm.dataState != TelephonyManager.DATA_DISCONNECTED
            }
        }.getOrDefault(false)
    }

    fun isWiFiEnabled(context: Context): Boolean {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return wifi.isWifiEnabled
    }

    fun isWiFiConnectedWithInternet(context: Context): Boolean {
        val conMgr = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val active = conMgr.activeNetwork
        val activeCaps = if (active != null) conMgr.getNetworkCapabilities(active) else null
        return activeCaps != null &&
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isBatterSaverEnabled(contentResolver: ContentResolver): Boolean =
        Settings.Global.getInt(contentResolver, "low_power", 0) >= 1

    fun isAirplaneEnabled(contentResolver: ContentResolver): Boolean =
        Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0

    fun isBluetoothEnabled(contentResolver: ContentResolver): Boolean =
        Settings.Global.getInt(contentResolver, "bluetooth_on", 0) != 0

    fun isLocationEnabled(contentResolver: ContentResolver): Boolean {
        // Mirrors LOCATION_MODE value written by ForceDozeRadios for consistent snapshot/restore.
        @Suppress("DEPRECATION")
        return Settings.Secure.getInt(contentResolver, Settings.Secure.LOCATION_MODE, Settings.Secure.LOCATION_MODE_OFF) !=
            Settings.Secure.LOCATION_MODE_OFF
    }

    fun isHotspotEnabled(context: Context): Boolean {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return runCatching {
            // Hidden API probe: 12 = WIFI_AP_STATE_ENABLING, 13 = WIFI_AP_STATE_ENABLED.
            val method = wifi.javaClass.getDeclaredMethod("getWifiApState")
            method.isAccessible = true
            val actualState = method.invoke(wifi) as Int
            actualState == 12 || actualState == 13
        }.getOrDefault(false)
    }

    fun isLockscreenTimeoutValueTooHigh(contentResolver: ContentResolver): Boolean =
        Settings.Secure.getInt(contentResolver, "lock_screen_lock_after_timeout", 5000) >= 5000

    fun getLockscreenTimeoutValue(contentResolver: ContentResolver): Float =
        (Settings.Secure.getInt(contentResolver, "lock_screen_lock_after_timeout", 5000) / 1000f) / 60f

    fun isScreenOn(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return pm != null && pm.isInteractive
    }

    fun isDeviceLocked(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return km.isKeyguardLocked
    }
}
