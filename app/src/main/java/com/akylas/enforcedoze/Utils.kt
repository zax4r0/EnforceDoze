package com.akylas.enforcedoze

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.ForegroundServiceStartNotAllowedException
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Resources
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.quicksettings.TileService
import android.telephony.TelephonyManager
import android.util.Log
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.preference.PreferenceManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.LinkedHashSet
import java.util.Locale

object Utils {
    private const val DISABLED_NOTIFICATION_ID = 9876
    private const val CHANNEL_DISABLED = "CHANNEL_DISABLED"
    const val ACTION_CUSTOM_DOZE_PERIOD_BOUNDARY = "com.akylas.enforcedoze.ACTION_CUSTOM_DOZE_PERIOD_BOUNDARY"
    private const val CUSTOM_DOZE_PERIOD_REQUEST_CODE = 9012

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
    fun isMyServiceRunning(serviceClass: Class<*>, context: Context): Boolean {
        if (serviceClass == ForceDozeService::class.java) {
            return ForceDozeService.isRunning
        }
        return false
    }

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
            // Android 12–18 background FGS start restriction (e.g. from restricted background trigger)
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

    @JvmStatic
    fun applyForceDozeSchedule(context: Context) {
        scheduleNextCustomDozePeriodBoundary(context)
        val shouldRunService = isInsideCustomDozePeriod(context)
        if (shouldRunService) {
            updateSettingBool(context, "serviceEnabled", true)
            startForceDozeService(context)
        } else {
            updateSettingBool(context, "serviceEnabled", false)
            stopForceDozeService(context)
        }
    }

    @JvmStatic
    fun scheduleNextCustomDozePeriodBoundary(context: Context) {
        cancelCustomDozePeriodAlarm(context)
        if (!hasCustomDozePeriods(context)) return

        val delay = getMillisUntilNextCustomDozePeriodBoundary(context)
        if (delay < 0) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = getCustomDozePeriodPendingIntent(context)
        val triggerAtMillis = System.currentTimeMillis() + delay
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            logToLogcat("EnforceDoze", "Exact custom period alarm not allowed, using inexact alarm")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    @JvmStatic
    fun cancelCustomDozePeriodAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(getCustomDozePeriodPendingIntent(context))
    }

    @JvmStatic
    fun hasCustomDozePeriods(context: Context): Boolean = getCustomDozePeriods(context).isNotEmpty()

    @JvmStatic
    fun isInsideCustomDozePeriod(context: Context): Boolean {
        val customDozePeriods = getCustomDozePeriods(context)
        if (customDozePeriods.isEmpty()) return true
        val now = getCurrentMinuteOfDay()
        for (period in customDozePeriods) {
            val parsed = parseCustomDozePeriod(period) ?: continue
            val start = parsed[0]
            val end = parsed[1]
            if (start < end && now >= start && now < end) return true
            if (start > end && (now >= start || now < end)) return true
        }
        return false
    }

    private fun getCustomDozePeriodPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, CustomDozePeriodReceiver::class.java).apply {
            action = ACTION_CUSTOM_DOZE_PERIOD_BOUNDARY
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context,
            CUSTOM_DOZE_PERIOD_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun getCustomDozePeriods(context: Context): Set<String> =
        PreferenceManager.getDefaultSharedPreferences(context)
            .getStringSet("customDozePeriods", LinkedHashSet()) ?: emptySet()

    private fun getMillisUntilNextCustomDozePeriodBoundary(context: Context): Long {
        val now = Calendar.getInstance()
        val nowMillis = now.timeInMillis
        var nextBoundaryMillis = Long.MAX_VALUE
        for (period in getCustomDozePeriods(context)) {
            val parsed = parseCustomDozePeriod(period) ?: continue
            nextBoundaryMillis = minOf(nextBoundaryMillis, getNextBoundaryMillis(now, parsed[0]))
            nextBoundaryMillis = minOf(nextBoundaryMillis, getNextBoundaryMillis(now, parsed[1]))
        }
        if (nextBoundaryMillis == Long.MAX_VALUE) return -1L
        return maxOf(1000L, nextBoundaryMillis - nowMillis)
    }

    private fun getNextBoundaryMillis(now: Calendar, minuteOfDay: Int): Long {
        val boundary = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return boundary.timeInMillis
    }

    private fun getCurrentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun parseCustomDozePeriod(period: String?): IntArray? {
        if (period == null) return null
        val parts = period.split("-")
        if (parts.size != 2) return null
        val start = parseCustomDozeTime(parts[0])
        val end = parseCustomDozeTime(parts[1])
        if (start < 0 || end < 0 || start == end) return null
        return intArrayOf(start, end)
    }

    private fun parseCustomDozeTime(time: String): Int {
        val parts = time.split(":")
        if (parts.size != 2) return -1
        val hour = parts[0].toIntOrNull() ?: return -1
        val minute = parts[1].toIntOrNull() ?: return -1
        if (hour !in 0..23 || minute !in 0..59) return -1
        return hour * 60 + minute
    }

    @JvmStatic
    fun isWriteSettingsPermissionGranted(context: Context): Boolean =
        Settings.System.canWrite(context)

    @JvmStatic
    fun isDumpPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.DUMP) == PackageManager.PERMISSION_GRANTED

    @JvmStatic
    fun isPostNotificationPermissionGranted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    @JvmStatic
    fun isReadPhoneStatePermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    @JvmStatic
    fun isUsageStatsPermissionGranted(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        }
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else {
            mode == AppOpsManager.MODE_ALLOWED
        }
    }

    @JvmStatic
    fun isReadLogsPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_LOGS) == PackageManager.PERMISSION_GRANTED

    @JvmStatic
    fun isSecureSettingsPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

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

    @JvmStatic
    fun setAutoRotateEnabled(context: Context, enabled: Boolean) {
        Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (enabled) 1 else 0)
    }

    @JvmStatic
    fun isAutoRotateEnabled(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1

    @JvmStatic
    fun isAutoBrightnessEnabled(context: Context): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }.getOrDefault(false)

    @JvmStatic
    fun setAutoBrightnessEnabled(context: Context, enabled: Boolean) {
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            if (enabled) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
        )
    }

    @JvmStatic
    fun isUserInCommunicationCall(context: Context): Boolean {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return manager.mode == AudioManager.MODE_IN_CALL || manager.mode == AudioManager.MODE_IN_COMMUNICATION
    }

    @JvmStatic
    fun isUserInCall(context: Context): Boolean {
        if (!isReadPhoneStatePermissionGranted(context)) return false
        val manager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        @Suppress("DEPRECATION")
        val state = manager.callState
        return state == TelephonyManager.CALL_STATE_OFFHOOK || state == TelephonyManager.CALL_STATE_RINGING
    }

    @JvmStatic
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

    @JvmStatic
    fun isWiFiEnabled(context: Context): Boolean {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return wifi.isWifiEnabled
    }

    @JvmStatic
    fun isWiFiConnectedWithInternet(context: Context): Boolean {
        val conMgr = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val active = conMgr.activeNetwork
        val activeCaps = if (active != null) conMgr.getNetworkCapabilities(active) else null
        return activeCaps != null &&
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    @JvmStatic
    fun isBatterSaverEnabled(contentResolver: ContentResolver): Boolean =
        Settings.Global.getInt(contentResolver, "low_power", 0) >= 1

    @JvmStatic
    fun isAirplaneEnabled(contentResolver: ContentResolver): Boolean =
        Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0

    @JvmStatic
    fun isBluetoothEnabled(contentResolver: ContentResolver): Boolean =
        Settings.Global.getInt(contentResolver, "bluetooth_on", 0) != 0

    @JvmStatic
    fun isLocationEnabled(contentResolver: ContentResolver): Boolean {
        @Suppress("DEPRECATION")
        return Settings.Secure.getInt(contentResolver, Settings.Secure.LOCATION_MODE, Settings.Secure.LOCATION_MODE_OFF) !=
            Settings.Secure.LOCATION_MODE_OFF
    }

    @JvmStatic
    fun isHotspotEnabled(context: Context): Boolean {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        return runCatching {
            val method = wifi.javaClass.getDeclaredMethod("getWifiApState")
            method.isAccessible = true
            val actualState = method.invoke(wifi) as Int
            actualState == 12 || actualState == 13
        }.getOrDefault(false)
    }

    @JvmStatic
    fun isLockscreenTimeoutValueTooHigh(contentResolver: ContentResolver): Boolean =
        Settings.Secure.getInt(contentResolver, "lock_screen_lock_after_timeout", 5000) >= 5000

    @JvmStatic
    fun getLockscreenTimeoutValue(contentResolver: ContentResolver): Float =
        (Settings.Secure.getInt(contentResolver, "lock_screen_lock_after_timeout", 5000) / 1000f) / 60f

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

    @JvmStatic
    fun isScreenOn(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return pm != null && pm.isInteractive
    }

    @JvmStatic
    fun isDeviceLocked(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return km.isKeyguardLocked
    }

    @JvmStatic
    fun showDisabledNotification(context: Context) {
        val enabled = PreferenceManager.getDefaultSharedPreferences(context)
            .getBoolean("showDisabledNotification", false)
        if (!enabled) return
        if (!isPostNotificationPermissionGranted(context)) return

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

    @JvmStatic
    fun hideDisabledNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(DISABLED_NOTIFICATION_ID)
    }

    @JvmStatic
    fun updateTileState(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(context, ComponentName(context, ForceDozeTileService::class.java))
            }.onFailure { e ->
                Log.e("Utils", "Failed to update tile state: ${e.message}")
            }
        }
    }

    /**
     * Android 18 compliant file sharing using FileProvider + explicit FLAG_GRANT_READ_URI_PERMISSION + ClipData
     * (avoids both FileUriExposedException and Android 18 implicit URI grant StrictMode violations).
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
