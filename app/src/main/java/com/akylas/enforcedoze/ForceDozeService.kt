package com.akylas.enforcedoze

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.LinkedHashSet
import java.util.Locale
import java.util.TreeMap
import java.util.regex.Pattern

/**
 * Foreground monitoring service for EnforceDoze.
 *
 * Modernized for Android 15–18:
 * - Direct Porter SDK & Root command execution via PrivilegeExecutor (no old Shizuku or libsuperuser).
 * - Lean single-handler scheduling (no leaking Timer threads) for Android 18 soft memory ceilings.
 * - Explicit RECEIVER_EXPORTED registration flags for Android 14–18.
 * - Proper API 34+ FOREGROUND_SERVICE_TYPE_SPECIAL_USE startForeground handling.
 * - Pixel & under-display fingerprint safety: prefers Quick Doze on Android 15+ without restricting
 *   sensorservice, and always restores sensors/biometrics immediately on ACTION_SCREEN_ON.
 */
class ForceDozeService : Service() {

    companion object {
        private const val TAG = "ForceDozeService"
        private const val CHANNEL_STATS = "CHANNEL_STATS"
        private const val CHANNEL_TIPS = "CHANNEL_TIPS"
        private const val CHANNEL_SILENT = "CHANNEL_SILENT"
        private const val PERSISTENT_NOTIF_ID = 1234
        private const val MAX_STATS_ENTRIES = 100
        private const val SENSOR_RESTRICT_PLACEHOLDER_PACKAGE = "dummy"
        const val QUICK_DOZE_MIN_SDK = Build.VERSION_CODES.VANILLA_ICE_CREAM

        private const val QUICK_DOZE_ENABLE_MODE_MANAGER =
            "c=$(settings get global device_idle_constants); " +
                "case \",\$c,\" in *,use_mode_manager=true,*) ;; " +
                "*) if [ -z \"\$c\" ] || [ \"\$c\" = null ]; then " +
                "settings put global device_idle_constants use_mode_manager=true; " +
                "else settings put global device_idle_constants \"\$c,use_mode_manager=true\"; fi; sleep 1;; esac"

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var currentDozeState: String = "ACTIVE"
            private set
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val sensorLock = Any()

    private lateinit var pm: PowerManager
    private lateinit var mStatsBuilder: NotificationCompat.Builder
    private var tempWakeLock: PowerManager.WakeLock? = null

    private var disableWhenCharging = true
    private var disableMotionSensors = false
    private var useQuickDoze = false
    private var quickDozeForced = false
    private var motionSensorsRestricted = false
    private var useAutoRotateAndBrightnessFix = false
    private var showPersistentNotif = false
    private var ignoreLockscreenTimeout = true
    private var waitForUnlock = false
    private var turnOffAllSensorsInDoze = false
    private var turnOffBiometricsInDoze = false
    private var turnOnBatterySaverInDoze = false
    private var turnOnAirplaneInDoze = false
    private var turnOffBluetoothInDoze = false
    private var turnOffGPSInDoze = false
    private var turnOffWiFiInDoze = false
    private var ignoreIfHotspot = true
    private var turnOffDataInDoze = false
    private var whitelistMusicAppNetwork = false
    private var whitelistCurrentApp = false
    private var disableStats = false
    private var disableLogcat = false
    private var dozeEnterDelay = 0
    private var sensorWhitelistPackage = ""

    private var wasBatterySaverOn = false
    private var wasWiFiTurnedOn = false
    private var wasMobileDataTurnedOn = false
    private var wasAirplaneOn = false
    private var wasBluetoothOn = false
    private var wasGPSOn = false
    private var wasHotSpotTurnedOn = false
    private var networkStateCaptured = false
    private var dozeSessionActive = false
    private var maintenance = false

    private var dozeUsageData: MutableSet<String> = LinkedHashSet()
    private var dozeNotificationBlocklist: Set<String> = LinkedHashSet()
    private var dozeAppBlocklist: Set<String> = LinkedHashSet()

    private var timeEnterDoze = 0L
    private var timeExitDoze = 0L
    private var lastScreenOff = "Unknown"
    private var lastDozeEnterBatteryLife = 0
    private var lastDozeExitBatteryLife = 0
    private var lastKnownState = "ACTIVE"

    private val enterDozeRunnable = Runnable { enterDoze(applicationContext) }
    private val disableSensorsRunnable = Runnable { restrictMotionSensorsNow() }
    private val updateNotifRunnable = Runnable {
        updatePersistentNotification(
            lastScreenOff,
            Utils.diffInMins(timeEnterDoze, timeExitDoze),
            (lastDozeEnterBatteryLife - lastDozeExitBatteryLife),
        )
    }

    private val localDozeReceiver = DozeReceiver()

    private fun log(message: String) {
        Utils.logToLogcat(TAG, message)
    }

    private fun hasPrivileged(): Boolean = PrivilegeExecutor.hasPrivilegedBackend(applicationContext)

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        pm = getSystemService(POWER_SERVICE) as PowerManager
        createNotificationChannels()
        mStatsBuilder = NotificationCompat.Builder(this, CHANNEL_STATS)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                addAction("android.os.action.LIGHT_DEVICE_IDLE_MODE_CHANGED")
            }
        }
        ContextCompat.registerReceiver(this, localDozeReceiver, filter, ContextCompat.RECEIVER_EXPORTED)

        loadSettings()

        // Observe in-process events (settings reload, blocklists, battery optimization result)
        serviceScope.launch {
            AppEventBus.events.collect { event ->
                when (event) {
                    AppEventBus.Event.ReloadSettings -> reloadSettings()
                    AppEventBus.Event.ReloadNotificationBlocklist -> reloadNotificationBlockList()
                    AppEventBus.Event.ReloadAppBlocklist -> reloadAppsBlockList()
                    AppEventBus.Event.ReenterDoze -> enterDoze(applicationContext)
                    is AppEventBus.Event.IgnoreBatteryResult -> handleIgnoreBatteryResult(event.ignored)
                    else -> Unit
                }
            }
        }

        // Auto-grant core permissions when Porter or Root becomes ready
        serviceScope.launch(Dispatchers.IO) {
            if (PrivilegeExecutor.getExecutionMode(applicationContext) == ExecutionMode.ROOT) {
                PrivilegeExecutor.probeRoot(applicationContext)
            }
            if (hasPrivileged()) {
                PrivilegeExecutor.grantCorePermissions(applicationContext)
            }
            // Ensure any blocked apps from an unexpected crash are re-enabled
            if (dozeAppBlocklist.isNotEmpty()) {
                log("Re-enabling apps in Doze app blocklist on service start")
                for (pkg in dozeAppBlocklist) {
                    setPackageState(pkg, true)
                }
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_STATS,
                getString(R.string.notification_channel_stats_name),
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = getString(R.string.notification_channel_stats_description)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TIPS,
                getString(R.string.notification_channel_tips_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.notification_channel_tips_description)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SILENT,
                getString(R.string.notification_channel_silent_name),
                NotificationManager.IMPORTANCE_MIN,
            ).apply {
                description = getString(R.string.notification_channel_silent_description)
                setSound(null, null)
                setShowBadge(false)
            }
        )
    }

    private fun loadSettings() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        turnOffDataInDoze = prefs.getBoolean("turnOffDataInDoze", false)
        ignoreIfHotspot = prefs.getBoolean("ignoreIfHotspot", true)
        turnOffWiFiInDoze = prefs.getBoolean("turnOffWiFiInDoze", false)
        turnOffAllSensorsInDoze = prefs.getBoolean("turnOffAllSensorsInDoze", false)
        turnOffBiometricsInDoze = prefs.getBoolean("turnOffBiometricsInDoze", false)
        turnOnBatterySaverInDoze = prefs.getBoolean("turnOnBatterySaverInDoze", false)
        turnOnAirplaneInDoze = prefs.getBoolean("turnOnAirplaneInDoze", false)
        turnOffBluetoothInDoze = prefs.getBoolean("turnOffBluetoothInDoze", false)
        turnOffGPSInDoze = prefs.getBoolean("turnOffGPSInDoze", false)
        whitelistMusicAppNetwork = prefs.getBoolean("whitelistMusicAppNetwork", false)
        whitelistCurrentApp = prefs.getBoolean("whitelistCurrentApp", false)
        ignoreLockscreenTimeout = prefs.getBoolean("ignoreLockscreenTimeout", true)
        waitForUnlock = prefs.getBoolean("waitForUnlock", false)
        dozeEnterDelay = prefs.getInt("dozeEnterDelay", 0)
        useAutoRotateAndBrightnessFix = prefs.getBoolean("autoRotateAndBrightnessFix", false)
        sensorWhitelistPackage = prefs.getString("sensorWhitelistPackage", "") ?: ""
        disableMotionSensors = prefs.getBoolean("disableMotionSensors", false)
        useQuickDoze = prefs.getBoolean("useQuickDoze", false)
        disableStats = prefs.getBoolean("disableStats", false)
        disableLogcat = prefs.getBoolean("disableLogcat", false)
        disableWhenCharging = prefs.getBoolean("disableWhenCharging", true)
        showPersistentNotif = prefs.getBoolean("showPersistentNotif", false)
        dozeUsageData = LinkedHashSet(prefs.getStringSet("dozeUsageDataAdvanced", emptySet()) ?: emptySet())
        dozeNotificationBlocklist = LinkedHashSet(prefs.getStringSet("notificationBlockList", emptySet()) ?: emptySet())
        dozeAppBlocklist = LinkedHashSet(prefs.getStringSet("dozeAppBlockList", emptySet()) ?: emptySet())
        Utils.reloadLogcatSetting(applicationContext)
    }

    private fun reloadSettings() {
        log("Reloading EnforceDoze settings")
        loadSettings()
        updateForegroundNotification()
    }

    private fun reloadNotificationBlockList() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        dozeNotificationBlocklist = LinkedHashSet(prefs.getStringSet("notificationBlockList", emptySet()) ?: emptySet())
    }

    private fun reloadAppsBlockList() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        dozeAppBlocklist = LinkedHashSet(prefs.getStringSet("dozeAppBlockList", emptySet()) ?: emptySet())
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        log("ForceDozeService started")
        updateForegroundNotification()
        addSelfToDozeWhitelist()
        enterDoze(this)
        lastKnownState = getDeviceIdleState()
        currentDozeState = lastKnownState
        Utils.hideDisabledNotification(applicationContext)
        Utils.updateTileState(applicationContext)
        AppEventBus.emit(AppEventBus.Event.ServiceStateChanged(true))
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        log("Stopping ForceDozeService and restoring device state")
        mainHandler.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(localDozeReceiver) }
        releaseTempWakeLock()
        restoreMotionSensors()
        if (turnOffBiometricsInDoze) {
            setBiometricsSensorState(true)
        }
        if (turnOffAllSensorsInDoze) {
            setAllSensorsState(true)
        }
        // Fix upstream #30: always restore Battery Saver & radios even when stopped while screen is off
        leaveDozeHandleNetwork()
        resetCapturedNetworkState()
        exitDoze(getDeviceIdleState())
        serviceScope.cancel()

        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        if (!prefs.getBoolean("serviceEnabled", false)) {
            Utils.showDisabledNotification(applicationContext)
        }
        Utils.updateTileState(applicationContext)
        AppEventBus.emit(AppEventBus.Event.ServiceStateChanged(false))
    }

    private fun updateForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (showPersistentNotif) {
                showPersistentNotification()
            } else {
                showSilentNotification()
            }
        } else {
            if (showPersistentNotif) {
                showPersistentNotification()
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
        }
    }

    private fun startForegroundCompat(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(PERSISTENT_NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(PERSISTENT_NOTIF_ID, notification)
        }
    }

    private fun showPersistentNotification() {
        val notificationIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = mStatsBuilder
            .setStyle(NotificationCompat.BigTextStyle().bigText(getString(R.string.stats_no_data)))
            .setSmallIcon(R.drawable.ic_battery_health)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        startForegroundCompat(n)
    }

    private fun updatePersistentNotification(lastOff: String, timeSpentDozing: Int, batteryUsage: Int) {
        val notificationIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = mStatsBuilder
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(getString(R.string.stats_long_text, lastOff, timeSpentDozing, batteryUsage))
                    .setSummaryText(getString(R.string.stats_summary_text, batteryUsage))
            )
            .setShowWhen(false)
            .setSmallIcon(R.drawable.ic_battery_health)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        startForegroundCompat(n)
    }

    private fun showSilentNotification() {
        val notificationIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_SILENT)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(this, CHANNEL_SILENT)
            .setSmallIcon(R.drawable.ic_battery_health)
            .setContentTitle(getString(R.string.silent_notification_title))
            .setContentText(getString(R.string.silent_notification_text))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .build()
        startForegroundCompat(n)
    }

    private fun addSelfToDozeWhitelist() {
        if (pm.isIgnoringBatteryOptimizations(packageName)) return
        if (hasPrivileged()) {
            log("Whitelisting EnforceDoze from battery optimization via Porter/Root")
            PrivilegeExecutor.execAsync(
                applicationContext,
                "cmd deviceidle whitelist +$packageName || dumpsys deviceidle whitelist +$packageName",
                privilegedOnly = true,
            )
        } else {
            runCatching {
                val req = Intent(this, RequestIgnoreBatteryActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(req)
            }.onFailure {
                handleIgnoreBatteryResult(false)
            }
        }
    }

    private fun handleIgnoreBatteryResult(ignored: Boolean) {
        if (ignored || pm.isIgnoringBatteryOptimizations(packageName)) return
        if (!Utils.isPostNotificationPermissionGranted(applicationContext)) return
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val pi = PendingIntent.getActivity(applicationContext, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, CHANNEL_TIPS)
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
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(8765, n)
    }

    private fun canUseQuickDoze(): Boolean =
        useQuickDoze && Build.VERSION.SDK_INT >= QUICK_DOZE_MIN_SDK && hasPrivileged()

    private fun applyDoze() {
        if (hasPrivileged()) {
            if (canUseQuickDoze()) {
                log("Applying Quick Doze (sensors & screen-off fingerprint stay active)")
                quickDozeForced = true
                PrivilegeExecutor.execAsync(
                    applicationContext,
                    "$QUICK_DOZE_ENABLE_MODE_MANAGER; dumpsys deviceidle force-modemanager-quickdoze true; dumpsys deviceidle force-idle deep",
                    privilegedOnly = true,
                )
            } else {
                log("Applying Deep Doze via Porter/Root")
                PrivilegeExecutor.execAsync(applicationContext, "dumpsys deviceidle force-idle deep", privilegedOnly = true)
            }
        } else {
            val handler = DozeTunableHandler.getInstance()
            log("ADB-only mode: applying custom Doze tunables")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val cmd = handler.commandsList.joinToString("; ")
                PrivilegeExecutor.execAsync(applicationContext, cmd)
            } else {
                runCatching {
                    Settings.Global.putString(contentResolver, "device_idle_constants", handler.tunableString)
                }
            }
        }
    }

    private fun leaveDoze() {
        if (hasPrivileged()) {
            if (quickDozeForced) {
                quickDozeForced = false
                PrivilegeExecutor.execAsync(
                    applicationContext,
                    "dumpsys deviceidle force-modemanager-quickdoze false; dumpsys deviceidle unforce",
                    privilegedOnly = true,
                )
            } else {
                PrivilegeExecutor.execAsync(applicationContext, "dumpsys deviceidle unforce", privilegedOnly = true)
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                PrivilegeExecutor.execAsync(
                    applicationContext,
                    "device_config reset trusted_defaults device_idle; dumpsys deviceidle step",
                )
            } else {
                runCatching {
                    Settings.Global.putString(contentResolver, "device_idle_constants", null)
                }
            }
        }
    }

    private fun restrictMotionSensorsNow() {
        synchronized(sensorLock) {
            if (Utils.isScreenOn(applicationContext)) {
                log("Screen turned on before motion sensors were restricted, skipping")
                return
            }
            log("Restricting motion sensors")
            motionSensorsRestricted = true
            val targetPkg = sensorWhitelistPackage.ifBlank { SENSOR_RESTRICT_PLACEHOLDER_PACKAGE }
            PrivilegeExecutor.execAsync(applicationContext, "dumpsys sensorservice restrict $targetPkg")
        }
    }

    private fun restoreMotionSensors() {
        synchronized(sensorLock) {
            mainHandler.removeCallbacks(disableSensorsRunnable)
            if (motionSensorsRestricted) {
                log("Re-enabling motion sensors")
                motionSensorsRestricted = false
                PrivilegeExecutor.execAsync(applicationContext, "dumpsys sensorservice enable") {
                    reRegisterBrightnessSensor()
                }
            }
        }
    }

    private fun reRegisterBrightnessSensor() {
        if (useAutoRotateAndBrightnessFix && Utils.isWriteSettingsPermissionGranted(applicationContext)) {
            serviceScope.launch(Dispatchers.IO) {
                autoRotateBrightnessFix()
            }
        } else if (Utils.isAutoBrightnessEnabled(applicationContext) && hasPrivileged()) {
            log("Re-registering adaptive brightness sensor")
            PrivilegeExecutor.execAsync(
                applicationContext,
                "settings put system screen_brightness_mode 0; sleep 0.1; settings put system screen_brightness_mode 1",
                privilegedOnly = true,
            )
        }
    }

    private fun autoRotateBrightnessFix() {
        val currentRotate = Utils.isAutoRotateEnabled(applicationContext)
        Utils.setAutoRotateEnabled(applicationContext, !currentRotate)
        Thread.sleep(100)
        Utils.setAutoRotateEnabled(applicationContext, currentRotate)
        Thread.sleep(100)
        val currentBright = Utils.isAutoBrightnessEnabled(applicationContext)
        Utils.setAutoBrightnessEnabled(applicationContext, !currentBright)
        Thread.sleep(100)
        Utils.setAutoBrightnessEnabled(applicationContext, currentBright)
    }

    private fun getDeviceIdleState(): String {
        val state = when {
            pm.isDeviceIdleMode -> "IDLE"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && pm.isDeviceLightIdleMode -> "LIGHT_IDLE"
            else -> "ACTIVE"
        }
        currentDozeState = state
        return state
    }

    private fun enterDoze(context: Context) {
        if (!Utils.isInsideCustomDozePeriod(context)) {
            log("Outside custom Doze period, skipping")
            return
        }
        if (Utils.isScreenOn(context)) {
            log("Screen is on, skipping enterDoze")
            return
        }
        if (getDeviceIdleState() == "IDLE" && lastKnownState == "IDLE") {
            log("Already in IDLE, skipping duplicate enterDoze")
            return
        }

        lastKnownState = "IDLE"
        currentDozeState = "IDLE"
        releaseTempWakeLock()

        // Fix upstream #39: when waitForUnlock=true and user only glanced at the lockscreen
        // without unlocking, re-enter Doze without resetting session start time or overwriting
        // the saved pre-Doze radio/battery-saver snapshot.
        if (waitForUnlock && dozeSessionActive && networkStateCaptured) {
            log("Re-entering Doze after lockscreen glance (preserving active session & saved radio state)")
            applyDoze()
            return
        }

        if (dozeAppBlocklist.isNotEmpty()) {
            suspendBlockedApps(context)
        }
        if (dozeNotificationBlocklist.isNotEmpty()) {
            for (pkg in dozeNotificationBlocklist) {
                if (pkg !in dozeAppBlocklist) {
                    setNotificationEnabledForPackage(pkg, false)
                }
            }
        }

        dozeSessionActive = true
        timeEnterDoze = System.currentTimeMillis()
        lastDozeEnterBatteryLife = if (Utils.isConnectedToCharger(applicationContext)) 0 else Utils.getBatteryLevel(applicationContext)
        log("Entering Doze")
        applyDoze()
        lastScreenOff = Utils.getDateCurrentTimeZone(timeEnterDoze)

        if (!disableStats) {
            val level = if (Utils.isConnectedToCharger(applicationContext)) 0.0f else Utils.getBatteryLevel(applicationContext).toFloat()
            recordStatEntry("$timeEnterDoze,$level,ENTER")
        }

        if (quickDozeForced) {
            log("Quick Doze active: leaving motion & fingerprint sensors enabled")
        } else if (disableMotionSensors) {
            mainHandler.removeCallbacks(disableSensorsRunnable)
            mainHandler.postDelayed(disableSensorsRunnable, 2000L)
        }

        enterDozeHandleNetwork(context)
    }

    private fun exitDoze(newDeviceIdleState: String) {
        timeExitDoze = System.currentTimeMillis()
        lastDozeExitBatteryLife = if (Utils.isConnectedToCharger(applicationContext)) 0 else Utils.getBatteryLevel(applicationContext)
        lastKnownState = "ACTIVE"
        currentDozeState = "ACTIVE"
        dozeSessionActive = false
        leaveDoze()
        log("Exited Doze (previous state: $newDeviceIdleState)")

        if (!disableStats) {
            val level = if (Utils.isConnectedToCharger(applicationContext)) 0.0f else Utils.getBatteryLevel(applicationContext).toFloat()
            recordStatEntry("$timeExitDoze,$level,EXIT")
        }

        reEnableBlockedAppsAndNotifications()
        restoreMotionSensors()

        if (showPersistentNotif) {
            mainHandler.removeCallbacks(updateNotifRunnable)
            mainHandler.postDelayed(updateNotifRunnable, 2000L)
        }
    }

    private fun recordStatEntry(entry: String) {
        dozeUsageData.add(entry)
        // Keep bounded ring buffer so SharedPreferences memory stays lean (Android 18 cgroup v2)
        if (dozeUsageData.size > MAX_STATS_ENTRIES) {
            val trimmed = dozeUsageData.sortedDescending().take(MAX_STATS_ENTRIES)
            dozeUsageData = LinkedHashSet(trimmed)
        }
        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        prefs.edit().putStringSet("dozeUsageDataAdvanced", LinkedHashSet(dozeUsageData)).apply()
    }

    private fun suspendBlockedApps(context: Context) {
        if (!whitelistCurrentApp) {
            for (pkg in dozeAppBlocklist) setPackageState(pkg, false)
            return
        }
        if (hasPrivileged()) {
            PrivilegeExecutor.execAsync(
                applicationContext,
                "dumpsys activity activities | grep -E 'CurrentFocus|ResumedActivity|FocusedApp'",
                privilegedOnly = true,
            ) { result ->
                val focused = extractFocusedPackages(result.stdout)
                for (entry in dozeAppBlocklist) {
                    val (_, pkg) = ProfileHelper.decodeEntryKey(entry)
                    if (pkg !in focused) setPackageState(entry, false)
                }
            }
        } else {
            val focused = getNonRootFocusedPackageName()
            for (entry in dozeAppBlocklist) {
                val (_, pkg) = ProfileHelper.decodeEntryKey(entry)
                if (pkg != focused) setPackageState(entry, false)
            }
        }
    }

    private fun extractFocusedPackages(lines: List<String>): Set<String> {
        val regex = Pattern.compile("\\{[a-z0-9]+\\s[a-z0-9]+\\s([^/\\s]+)/")
        val pkgs = mutableSetOf<String>()
        for (line in lines) {
            val m = regex.matcher(line)
            if (m.find()) {
                m.group(1)?.let { pkgs.add(it) }
            }
        }
        return pkgs
    }

    private fun getNonRootFocusedPackageName(): String? {
        if (!Utils.isUsageStatsPermissionGranted(applicationContext)) return null
        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 10_000, now) ?: return null
        val sorted = TreeMap<Long, String>()
        for (s in stats) sorted[s.lastTimeUsed] = s.packageName
        return if (sorted.isEmpty()) null else sorted[sorted.lastKey()]
    }

    private fun reEnableBlockedAppsAndNotifications() {
        for (pkg in dozeAppBlocklist) {
            setPackageState(pkg, true)
        }
        for (pkg in dozeNotificationBlocklist) {
            if (pkg !in dozeAppBlocklist) {
                setNotificationEnabledForPackage(pkg, true)
            }
        }
    }

    private fun setPackageState(entry: String, enabled: Boolean) {
        if (!hasPrivileged()) return
        val (userId, pkg) = ProfileHelper.decodeEntryKey(entry)
        if (!enabled && pkg in ProfileHelper.PROTECTED_SYSTEM_PACKAGES) {
            log("Skipping suspend for protected system package: $pkg")
            return
        }
        val cmd = if (enabled) {
            "pm unsuspend --user $userId $pkg"
        } else {
            "pm suspend --user $userId $pkg"
        }
        PrivilegeExecutor.execAsync(applicationContext, cmd, privilegedOnly = true)
    }

    private fun setNotificationEnabledForPackage(entry: String, enabled: Boolean) {
        if (!hasPrivileged()) return
        val (userId, pkg) = ProfileHelper.decodeEntryKey(entry)
        val state = if (enabled) "true" else "false"
        val cmd = if (userId > 0) {
            "cmd notification set_notifications_enabled_for_package --user $userId $pkg $state || " +
                "cmd notification set_notifications_enabled_for_package $pkg $state"
        } else {
            "cmd notification set_notifications_enabled_for_package $pkg $state"
        }
        PrivilegeExecutor.execAsync(applicationContext, cmd, privilegedOnly = true)
    }

    private fun setAllSensorsState(enabled: Boolean) {
        if (!hasPrivileged()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Modern Android 14–18 sensor privacy shell command
            val action = if (enabled) "disable" else "enable"
            PrivilegeExecutor.execAsync(
                applicationContext,
                "cmd sensor_privacy $action 0 camera; cmd sensor_privacy $action 0 microphone",
                privilegedOnly = true,
            )
        } else {
            val code = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> 9
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> 8
                else -> 4
            }
            PrivilegeExecutor.execAsync(
                applicationContext,
                "service call sensor_privacy $code i32 ${if (enabled) 0 else 1}",
                privilegedOnly = true,
            )
        }
    }

    private fun setBiometricsSensorState(enabled: Boolean) {
        if (!hasPrivileged()) return
        PrivilegeExecutor.execAsync(
            applicationContext,
            "settings put secure biometric_keyguard_enabled ${if (enabled) 1 else 0}",
            privilegedOnly = true,
        )
    }

    private fun setBatterySaverState(enabled: Boolean) {
        if (!hasPrivileged()) return
        // Fix upstream #30: use `cmd power set-mode` on Android 10+ so PowerManagerService & QS tile
        // cleanly toggle Battery Saver without getting stuck ON.
        val cmd = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mode = if (enabled) 1 else 0
            "cmd power set-mode $mode || settings put global low_power $mode"
        } else {
            "settings put global low_power ${if (enabled) 1 else 0}"
        }
        PrivilegeExecutor.execAsync(applicationContext, cmd, privilegedOnly = true)
    }

    private fun setAirplaneState(enabled: Boolean) {
        if (!hasPrivileged()) return
        val cmd = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "cmd connectivity airplane-mode ${if (enabled) "enable" else "disable"}"
        } else {
            "settings put global airplane_mode_on ${if (enabled) 1 else 0}; " +
                "am broadcast -a android.intent.action.AIRPLANE_MODE --ez state $enabled"
        }
        PrivilegeExecutor.execAsync(applicationContext, cmd, privilegedOnly = true)
    }

    private fun setBluetoothState(enabled: Boolean) {
        if (!hasPrivileged()) return
        PrivilegeExecutor.execAsync(
            applicationContext,
            "svc bluetooth ${if (enabled) "enable" else "disable"}",
            privilegedOnly = true,
        )
    }

    private fun setGPSState(enabled: Boolean) {
        if (!hasPrivileged()) return
        @Suppress("DEPRECATION")
        val mode = if (enabled) Settings.Secure.LOCATION_MODE_HIGH_ACCURACY else Settings.Secure.LOCATION_MODE_OFF
        PrivilegeExecutor.execAsync(
            applicationContext,
            "settings put secure location_mode $mode",
            privilegedOnly = true,
        )
    }

    private fun setWiFiState(enabled: Boolean) {
        if (hasPrivileged()) {
            PrivilegeExecutor.execAsync(
                applicationContext,
                "svc wifi ${if (enabled) "enable" else "disable"}",
                privilegedOnly = true,
            )
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            wifi.isWifiEnabled = enabled
        }
    }

    private fun setMobileDataState(enabled: Boolean) {
        if (!hasPrivileged()) return
        PrivilegeExecutor.execAsync(
            applicationContext,
            "svc data ${if (enabled) "enable" else "disable"}",
            privilegedOnly = true,
        )
    }

    private fun enterDozeHandleNetwork(context: Context) {
        if (whitelistMusicAppNetwork) {
            val notifService = NotificationService.getInstance()
            if (notifService != null) {
                runCatching {
                    notifService.getPlayingPackageName { playingPkg ->
                        actualEnterDozeHandleNetwork(context, playingPkg)
                    }
                    return
                }
            }
        }
        actualEnterDozeHandleNetwork(context, null)
    }

    private fun actualEnterDozeHandleNetwork(context: Context, playingPackageName: String?) {
        if (!networkStateCaptured) {
            wasWiFiTurnedOn = Utils.isWiFiEnabled(context)
            wasMobileDataTurnedOn = Utils.isMobileDataEnabled(context)
            wasAirplaneOn = Utils.isAirplaneEnabled(contentResolver)
            wasBluetoothOn = Utils.isBluetoothEnabled(contentResolver)
            wasGPSOn = Utils.isLocationEnabled(contentResolver)
            wasHotSpotTurnedOn = Utils.isHotspotEnabled(context)
            wasBatterySaverOn = Utils.isBatterSaverEnabled(contentResolver)
            networkStateCaptured = true
        }

        if (turnOffAllSensorsInDoze) setAllSensorsState(false)
        if (turnOffBiometricsInDoze) setBiometricsSensorState(false)
        if (turnOnBatterySaverInDoze && !wasBatterySaverOn) setBatterySaverState(true)

        val allowRadioCut = (ignoreIfHotspot || !wasHotSpotTurnedOn) && playingPackageName == null
        if (turnOnAirplaneInDoze && allowRadioCut && !wasAirplaneOn) setAirplaneState(true)
        if (turnOffBluetoothInDoze && wasBluetoothOn && playingPackageName == null) setBluetoothState(false)
        if (turnOffGPSInDoze && wasGPSOn && playingPackageName == null) setGPSState(false)
        if (turnOffWiFiInDoze && allowRadioCut && wasWiFiTurnedOn) setWiFiState(false)

        if (turnOffDataInDoze && wasMobileDataTurnedOn && (ignoreIfHotspot || !wasHotSpotTurnedOn) &&
            (playingPackageName == null || Utils.isWiFiConnectedWithInternet(context))
        ) {
            setMobileDataState(false)
        }
    }

    private fun leaveDozeHandleNetwork() {
        if (!networkStateCaptured) return
        if (turnOnAirplaneInDoze && !wasAirplaneOn) setAirplaneState(false)
        if (turnOffBluetoothInDoze && wasBluetoothOn) setBluetoothState(true)
        if (turnOffGPSInDoze && wasGPSOn) setGPSState(true)
        if (turnOffWiFiInDoze && wasWiFiTurnedOn) setWiFiState(true)
        if (turnOffAllSensorsInDoze) setAllSensorsState(true)
        if (turnOnBatterySaverInDoze && !wasBatterySaverOn) setBatterySaverState(false)
        if (turnOffDataInDoze && wasMobileDataTurnedOn) setMobileDataState(true)
    }

    private fun resetCapturedNetworkState() {
        networkStateCaptured = false
        wasWiFiTurnedOn = false
        wasBatterySaverOn = false
        wasMobileDataTurnedOn = false
        wasAirplaneOn = false
        wasBluetoothOn = false
        wasGPSOn = false
        wasHotSpotTurnedOn = false
    }

    private fun handleScreenOn(context: Context) {
        log("handleScreenOn (lastKnownState=$lastKnownState)")
        mainHandler.removeCallbacks(enterDozeRunnable)
        restoreMotionSensors()
        releaseTempWakeLock()

        leaveDozeHandleNetwork()
        resetCapturedNetworkState()

        val state = getDeviceIdleState()
        if (state != "ACTIVE" || lastKnownState != "ACTIVE") {
            exitDoze(state)
        } else {
            reEnableBlockedAppsAndNotifications()
        }
    }

    private fun acquireTempWakeLock(durationMs: Long) {
        releaseTempWakeLock()
        tempWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "enforcedoze:tempWakelock").apply {
            acquire(durationMs.coerceIn(5_000L, 10 * 60 * 1000L))
        }
    }

    private fun releaseTempWakeLock() {
        runCatching {
            if (tempWakeLock?.isHeld == true) {
                tempWakeLock?.release()
            }
        }
        tempWakeLock = null
    }

    inner class DozeReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action ?: return
            val lockTimeoutMs = Settings.Secure.getInt(contentResolver, "lock_screen_lock_after_timeout", 5000).let {
                if (it <= 0) 1000 else it
            }
            val delayMs = dozeEnterDelay * 1000L

            when (action) {
                Intent.ACTION_USER_PRESENT -> {
                    log("Device unlocked (waitForUnlock=$waitForUnlock)")
                    if (waitForUnlock) {
                        handleScreenOn(context)
                    }
                }

                Intent.ACTION_SCREEN_ON -> {
                    log("Screen ON (waitForUnlock=$waitForUnlock)")
                    // Always cancel pending sensor restriction and restore sensors & biometrics immediately
                    // so lockscreen fingerprint unlock NEVER gets blocked!
                    mainHandler.removeCallbacks(enterDozeRunnable)
                    restoreMotionSensors()
                    if (turnOffBiometricsInDoze) setBiometricsSensorState(true)
                    if (turnOffAllSensorsInDoze) setAllSensorsState(true)

                    if (!Utils.isDeviceLocked(context) || !waitForUnlock) {
                        handleScreenOn(context)
                    }
                }

                Intent.ACTION_SCREEN_OFF -> {
                    log("Screen OFF")
                    when {
                        disableWhenCharging && Utils.isConnectedToCharger(applicationContext) ->
                            log("Charging and disableWhenCharging=true, skipping Doze")
                        Utils.isUserInCommunicationCall(context) ->
                            log("VoIP/communication call active, skipping Doze")
                        Utils.isUserInCall(context) ->
                            log("Phone call active, skipping Doze")
                        else -> {
                            mainHandler.removeCallbacks(enterDozeRunnable)
                            val totalWaitMs = if (ignoreLockscreenTimeout) delayMs else lockTimeoutMs + delayMs
                            if (totalWaitMs <= 0L) {
                                enterDoze(context)
                            } else {
                                log("Waiting ${totalWaitMs}ms before entering Doze (protects screen-off fingerprint/AOD settle)")
                                acquireTempWakeLock(totalWaitMs + 5_000L)
                                mainHandler.postDelayed(enterDozeRunnable, totalWaitMs)
                            }
                        }
                    }
                }

                Intent.ACTION_POWER_CONNECTED -> {
                    if (disableWhenCharging) {
                        val state = getDeviceIdleState()
                        if (state != "ACTIVE" || !Utils.isScreenOn(context)) {
                            log("Charger connected, exiting Doze")
                            mainHandler.removeCallbacks(enterDozeRunnable)
                            exitDoze(state)
                        }
                    }
                }

                PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED -> {
                    if (!Utils.isScreenOn(context)) {
                        val newState = getDeviceIdleState()
                        lastKnownState = newState
                        log("Device idle mode changed -> $newState")
                        if (newState != "IDLE" && !maintenance) {
                            maintenance = true
                            if (!disableStats) {
                                recordStatEntry("${System.currentTimeMillis()},${Utils.getBatteryLevel(applicationContext).toFloat()},EXIT_MAINTENANCE")
                            }
                            leaveDozeHandleNetwork()
                        } else if (newState == "IDLE" && maintenance) {
                            maintenance = false
                            if (!disableStats) {
                                recordStatEntry("${System.currentTimeMillis()},${Utils.getBatteryLevel(applicationContext).toFloat()},ENTER_MAINTENANCE")
                            }
                            enterDozeHandleNetwork(context)
                        }
                    }
                }
            }
        }
    }
}
