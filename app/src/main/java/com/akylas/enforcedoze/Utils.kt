package com.akylas.enforcedoze

import android.app.ForegroundServiceStartNotAllowedException
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Resources
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.preference.PreferenceManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Public utility facade shared across Java receivers, tile services, and Kotlin UI code.
 * Scheduling logic lives in [CustomDozeScheduleUtils] and permission/radio probes live in
 * [SystemStateUtils]; all `@JvmStatic` entrypoints stay here for binary compatibility.
 */
object Utils {
    const val ACTION_CUSTOM_DOZE_PERIOD_BOUNDARY = "com.akylas.enforcedoze.ACTION_CUSTOM_DOZE_PERIOD_BOUNDARY"

    @Volatile
    private var disableLogcat: Boolean = false

    @JvmStatic
    fun reloadLogcatSetting(context: Context) {
        disableLogcat = PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean("disableLogcat", false)
    }

    @JvmStatic
    fun logToLogcat(tag: String, message: String) {
        if (!disableLogcat) {
            Log.i(tag, message)
        }
    }

    @JvmStatic
    fun isMyServiceRunning(serviceClass: Class<*>, context: Context): Boolean =
        serviceClass == ForceDozeService::class.java && ForceDozeService.isRunning

    @JvmStatic
    fun startForceDozeService(context: Context) {
        if (ForceDozeService.isRunning) {
            logToLogcat("EnforceDoze", "ForceDozeService already running")
            return
        }
        val appContext = context.applicationContext
        val serviceIntent = Intent(appContext, ForceDozeService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(appContext, serviceIntent)
            } else {
                appContext.startService(serviceIntent)
            }
        } catch (e: Exception) {
            // Android 12–18 background FGS start restriction (e.g. from restricted background trigger).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                Log.w("EnforceDoze", "Foreground service start deferred by OS: ${e.message}")
                showDisabledNotification(appContext)
            } else {
                Log.e("EnforceDoze", "Failed to start ForceDozeService: ${e.message}")
            }
        }
        hideDisabledNotification(appContext)
        updateTileState(appContext)
        AppEventBus.emit(AppEventBus.Event.ServiceStateChanged(true))
    }

    @JvmStatic
    fun stopForceDozeService(context: Context) {
        val appContext = context.applicationContext
        if (ForceDozeService.isRunning) {
            appContext.stopService(Intent(appContext, ForceDozeService::class.java))
        }
        showDisabledNotification(appContext)
        updateTileState(appContext)
        AppEventBus.emit(AppEventBus.Event.ServiceStateChanged(false))
    }

    // --- Custom Doze schedule forwarding ---

    @JvmStatic
    fun applyForceDozeSchedule(context: Context) = CustomDozeScheduleUtils.applyForceDozeSchedule(context)

    @JvmStatic
    fun scheduleNextCustomDozePeriodBoundary(context: Context) =
        CustomDozeScheduleUtils.scheduleNextCustomDozePeriodBoundary(context)

    @JvmStatic
    fun cancelCustomDozePeriodAlarm(context: Context) = CustomDozeScheduleUtils.cancelCustomDozePeriodAlarm(context)

    @JvmStatic
    fun hasCustomDozePeriods(context: Context): Boolean = CustomDozeScheduleUtils.hasCustomDozePeriods(context)

    @JvmStatic
    fun isInsideCustomDozePeriod(context: Context): Boolean = CustomDozeScheduleUtils.isInsideCustomDozePeriod(context)

    fun parseCustomDozePeriod(period: String?): IntArray? = CustomDozeScheduleUtils.parseCustomDozePeriod(period)

    // --- Permission & system state forwarding ---

    @JvmStatic
    fun isWriteSettingsPermissionGranted(context: Context): Boolean =
        SystemStateUtils.isWriteSettingsPermissionGranted(context)

    @JvmStatic
    fun isDumpPermissionGranted(context: Context): Boolean = SystemStateUtils.isDumpPermissionGranted(context)

    @JvmStatic
    fun isPostNotificationPermissionGranted(context: Context): Boolean =
        SystemStateUtils.isPostNotificationPermissionGranted(context)

    @JvmStatic
    fun isReadPhoneStatePermissionGranted(context: Context): Boolean =
        SystemStateUtils.isReadPhoneStatePermissionGranted(context)

    @JvmStatic
    fun isUsageStatsPermissionGranted(context: Context): Boolean =
        SystemStateUtils.isUsageStatsPermissionGranted(context)

    @JvmStatic
    fun isReadLogsPermissionGranted(context: Context): Boolean = SystemStateUtils.isReadLogsPermissionGranted(context)

    @JvmStatic
    fun isSecureSettingsPermissionGranted(context: Context): Boolean =
        SystemStateUtils.isSecureSettingsPermissionGranted(context)

    @JvmStatic
    fun setAutoRotateEnabled(context: Context, enabled: Boolean) =
        SystemStateUtils.setAutoRotateEnabled(context, enabled)

    @JvmStatic
    fun isAutoRotateEnabled(context: Context): Boolean = SystemStateUtils.isAutoRotateEnabled(context)

    @JvmStatic
    fun isAutoBrightnessEnabled(context: Context): Boolean = SystemStateUtils.isAutoBrightnessEnabled(context)

    @JvmStatic
    fun setAutoBrightnessEnabled(context: Context, enabled: Boolean) =
        SystemStateUtils.setAutoBrightnessEnabled(context, enabled)

    @JvmStatic
    fun isUserInCommunicationCall(context: Context): Boolean = SystemStateUtils.isUserInCommunicationCall(context)

    @JvmStatic
    fun isUserInCall(context: Context): Boolean = SystemStateUtils.isUserInCall(context)

    @JvmStatic
    fun isMobileDataEnabled(context: Context): Boolean = SystemStateUtils.isMobileDataEnabled(context)

    @JvmStatic
    fun isWiFiEnabled(context: Context): Boolean = SystemStateUtils.isWiFiEnabled(context)

    @JvmStatic
    fun isWiFiConnectedWithInternet(context: Context): Boolean = SystemStateUtils.isWiFiConnectedWithInternet(context)

    @JvmStatic
    fun isBatterSaverEnabled(contentResolver: ContentResolver): Boolean =
        SystemStateUtils.isBatterSaverEnabled(contentResolver)

    @JvmStatic
    fun isAirplaneEnabled(contentResolver: ContentResolver): Boolean =
        SystemStateUtils.isAirplaneEnabled(contentResolver)

    @JvmStatic
    fun isBluetoothEnabled(contentResolver: ContentResolver): Boolean =
        SystemStateUtils.isBluetoothEnabled(contentResolver)

    @JvmStatic
    fun isLocationEnabled(contentResolver: ContentResolver): Boolean =
        SystemStateUtils.isLocationEnabled(contentResolver)

    @JvmStatic
    fun isHotspotEnabled(context: Context): Boolean = SystemStateUtils.isHotspotEnabled(context)

    @JvmStatic
    fun isLockscreenTimeoutValueTooHigh(contentResolver: ContentResolver): Boolean =
        SystemStateUtils.isLockscreenTimeoutValueTooHigh(contentResolver)

    @JvmStatic
    fun getLockscreenTimeoutValue(contentResolver: ContentResolver): Float =
        SystemStateUtils.getLockscreenTimeoutValue(contentResolver)

    @JvmStatic
    fun isScreenOn(context: Context): Boolean = SystemStateUtils.isScreenOn(context)

    @JvmStatic
    fun isDeviceLocked(context: Context): Boolean = SystemStateUtils.isDeviceLocked(context)

    // --- Battery, date & OEM checks ---

    @JvmStatic
    fun isConnectedToCharger(context: Context): Boolean {
        val intent = ContextCompat.registerReceiver(
            context,
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        ) ?: return false
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        return plugged == BatteryManager.BATTERY_PLUGGED_AC ||
            plugged == BatteryManager.BATTERY_PLUGGED_USB ||
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && plugged == BatteryManager.BATTERY_PLUGGED_DOCK)
    }

    @JvmStatic
    fun getDateCurrentTimeZone(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val fmt = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.getDefault())
        return fmt.format(cal.time)
    }

    @JvmStatic
    fun getBatteryLevel(context: Context): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    @JvmStatic
    fun checkForAutoPowerModesFlag(): Boolean = runCatching {
        val id = Resources.getSystem().getIdentifier("config_enableAutoPowerModes", "bool", "android")
        if (id != 0) Resources.getSystem().getBoolean(id) else true
    }.getOrDefault(true)

    @JvmStatic
    fun isDeviceRunningOnN(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N

    @JvmStatic
    fun diffInMins(start: Long, end: Long): Int = ((end - start) / 1000L / 60L).toInt().coerceAtLeast(0)

    // --- Broadcast/Tasker settings helpers ---

    @JvmStatic
    fun doesSettingExist(settingName: String): Boolean {
        val updatableSettings = setOf(
            "ignoreIfHotspot",
            "turnOffDataInDoze",
            "turnOffWiFiInDoze",
            "ignoreLockscreenTimeout",
            "dozeEnterDelay",
            "useAutoRotateAndBrightnessFix",
            "autoRotateAndBrightnessFix",
            "disableMotionSensors",
            "useQuickDoze",
            "disableWhenCharging",
            "showPersistentNotif",
            "waitForUnlock",
            "turnOffBluetoothInDoze",
            "turnOffGPSInDoze",
            "turnOnAirplaneInDoze",
            "turnOnBatterySaverInDoze",
        )
        return settingName in updatableSettings
    }

    @JvmStatic
    fun updateSettingBool(context: Context, settingName: String, settingValue: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean(settingName, settingValue)
            .apply()
    }

    @JvmStatic
    fun updateSettingInt(context: Context, settingName: String, settingValue: Int) {
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putInt(settingName, settingValue)
            .apply()
    }

    @JvmStatic
    fun isSettingBool(settingName: String): Boolean = settingName != "dozeEnterDelay"

    // --- Disabled notification, QS tile & sharing ---

    @JvmStatic
    fun showDisabledNotification(context: Context) = ServiceAlertUtils.showDisabledNotification(context)

    @JvmStatic
    fun hideDisabledNotification(context: Context) = ServiceAlertUtils.hideDisabledNotification(context)

    @JvmStatic
    fun updateTileState(context: Context) = ServiceAlertUtils.updateTileState(context)

    /**
     * Android 18 compliant file sharing using [FileProvider], explicit read URI grant flags,
     * and [ClipData] to avoid `FileUriExposedException` and implicit URI grant violations.
     */
    fun shareTextFile(context: Context, fileName: String, content: String, chooserTitle: String) {
        val dir = File(context.cacheDir, "logs").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content)
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun openUrl(context: Context, url: String) {
        runCatching {
            CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
                .launchUrl(context, Uri.parse(url))
        }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
