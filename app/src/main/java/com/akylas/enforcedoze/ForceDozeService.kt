package com.akylas.enforcedoze

import android.app.AlarmManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import dev.zax4r0.suite.ipc.SuiteBroadcaster
import dev.zax4r0.suite.ipc.SuiteContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.LinkedHashSet

/**
 * Foreground monitoring service for EnforceDoze.
 *
 * Orchestrates lifecycle, screen/power callbacks, and Doze state transitions while delegating
 * configuration to [ForceDozeConfig], notifications to [ForceDozeNotifications], radio toggles
 * to [ForceDozeRadioController], and shell/sensor operations to [ForceDozeShellController].
 */
class ForceDozeService : Service(), ForceDozeReceiver.Callbacks {

    companion object {
        private const val TAG = "ForceDozeService"
        const val QUICK_DOZE_MIN_SDK = Build.VERSION_CODES.VANILLA_ICE_CREAM

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var currentDozeState: String = "ACTIVE"
            private set
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val localDozeReceiver = ForceDozeReceiver(this)

    private lateinit var pm: PowerManager
    private lateinit var tempWakeLock: TempWakeLockHolder
    private lateinit var notifications: ForceDozeNotifications
    private lateinit var radioController: ForceDozeRadioController
    private lateinit var shellController: ForceDozeShellController

    private var config = ForceDozeConfig()
    private var dozeUsageData: MutableSet<String> = LinkedHashSet()
    private var dozeNotificationBlocklist: Set<String> = LinkedHashSet()
    private var dozeAppBlocklist: Set<String> = LinkedHashSet()

    private var dozeSessionActive = false
    private var maintenance = false
    private var timeEnterDoze = 0L
    private var timeExitDoze = 0L
    private var lastScreenOff = "Unknown"
    private var lastDozeEnterBatteryLife = 0
    private var lastDozeExitBatteryLife = 0
    private var lastKnownState = "ACTIVE"

    private val enterDozeRunnable = Runnable { enterDoze(applicationContext) }
    private val enterDozeAlarmListener = AlarmManager.OnAlarmListener {
        tempWakeLock.acquire(5_000L)
        enterDoze(applicationContext)
    }
    private val disableSensorsRunnable = Runnable {
        shellController.restrictMotionSensorsNow(config.sensorWhitelistPackage)
    }
    private val updateNotifRunnable = Runnable {
        notifications.updatePersistent(
            lastScreenOff,
            Utils.diffInMins(timeEnterDoze, timeExitDoze),
            (lastDozeEnterBatteryLife - lastDozeExitBatteryLife),
        )
    }

    private fun log(message: String) = Utils.logToLogcat(TAG, message)

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        pm = getSystemService(POWER_SERVICE) as PowerManager
        tempWakeLock = TempWakeLockHolder(pm)
        notifications = ForceDozeNotifications(this).also { it.createChannels() }
        radioController = ForceDozeRadioController(applicationContext)
        shellController = ForceDozeShellController(applicationContext, serviceScope, ::log)

        ContextCompat.registerReceiver(
            this,
            localDozeReceiver,
            ForceDozeReceiver.buildIntentFilter(),
            ContextCompat.RECEIVER_EXPORTED,
        )
        loadSettings()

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

        // Auto-grant core permissions when Porter or Root becomes ready.
        serviceScope.launch(Dispatchers.IO) {
            if (PrivilegeExecutor.getExecutionMode(applicationContext) == ExecutionMode.ROOT) {
                PrivilegeExecutor.probeRoot(applicationContext)
            }
            if (shellController.hasPrivileged()) {
                PrivilegeExecutor.grantCorePermissions(applicationContext)
            }
            // Ensure any blocked apps from an unexpected crash are re-enabled.
            if (dozeAppBlocklist.isNotEmpty()) {
                log("Re-enabling apps in Doze app blocklist on service start")
                for (pkg in dozeAppBlocklist) shellController.setPackageState(pkg, true)
            }
        }
    }

    private fun loadSettings() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        config = ForceDozeConfig.fromPreferences(prefs)
        dozeUsageData = ForceDozeStore.loadUsageData(prefs)
        dozeNotificationBlocklist = ForceDozeStore.loadNotificationBlocklist(prefs)
        dozeAppBlocklist = ForceDozeStore.loadAppBlocklist(prefs)
        Utils.reloadLogcatSetting(applicationContext)
    }

    private fun reloadSettings() {
        log("Reloading EnforceDoze settings")
        loadSettings()
        notifications.updateForeground(config.showPersistentNotif)
    }

    private fun reloadNotificationBlockList() {
        dozeNotificationBlocklist = ForceDozeStore.loadNotificationBlocklist(
            PreferenceManager.getDefaultSharedPreferences(applicationContext)
        )
    }

    private fun reloadAppsBlockList() {
        dozeAppBlocklist = ForceDozeStore.loadAppBlocklist(
            PreferenceManager.getDefaultSharedPreferences(applicationContext)
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        log("ForceDozeService started")
        notifications.updateForeground(config.showPersistentNotif)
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
        cancelPendingEnterDoze()
        mainHandler.removeCallbacksAndMessages(null)
        SuiteDozeBridge.cancelExpiryCheck()
        runCatching { unregisterReceiver(localDozeReceiver) }
        tempWakeLock.release()
        restoreMotionSensors()
        if (config.turnOffBiometricsInDoze) radioController.setBiometricsSensorState(true)
        if (config.turnOffAllSensorsInDoze) radioController.setAllSensorsState(true)
        // Fix upstream #30: always restore Battery Saver & radios even when stopped while screen is off.
        radioController.leaveDozeHandleNetwork(config)
        radioController.resetCapturedNetworkState()
        exitDoze(getDeviceIdleState())
        serviceScope.cancel()

        val prefs = PreferenceManager.getDefaultSharedPreferences(applicationContext)
        if (!prefs.getBoolean("serviceEnabled", false)) Utils.showDisabledNotification(applicationContext)
        Utils.updateTileState(applicationContext)
        AppEventBus.emit(AppEventBus.Event.ServiceStateChanged(false))
    }

    private fun addSelfToDozeWhitelist() {
        if (pm.isIgnoringBatteryOptimizations(packageName)) return
        shellController.whitelistSelfForDoze {
            runCatching {
                startActivity(Intent(this, RequestIgnoreBatteryActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.onFailure { handleIgnoreBatteryResult(false) }
        }
    }

    private fun handleIgnoreBatteryResult(ignored: Boolean) {
        if (ignored || pm.isIgnoringBatteryOptimizations(packageName)) return
        notifications.showBatteryOptimizationTip()
    }

    private fun restoreMotionSensors() {
        shellController.restoreMotionSensors(config.useAutoRotateAndBrightnessFix) {
            mainHandler.removeCallbacks(disableSensorsRunnable)
        }
    }

    private fun getDeviceIdleState(): String =
        ForceDozeTransitionPolicy.resolveIdleState(pm).also { currentDozeState = it }

    private fun enterDoze(context: Context) {
        if (!Utils.isInsideCustomDozePeriod(context)) {
            log("Outside custom Doze period, skipping"); return
        }
        if (Utils.isScreenOn(context)) {
            log("Screen is on, skipping enterDoze"); return
        }
        if (SuiteDozeBridge.holdRegistry.hasFlag(SuiteContract.HoldFlags.DOZE)) {
            log("Suite hold active (${SuiteDozeBridge.describeActiveHolds(SuiteContract.HoldFlags.DOZE)}), skipping enterDoze")
            return
        }
        if (getDeviceIdleState() == "IDLE" && lastKnownState == "IDLE") {
            log("Already in IDLE, skipping duplicate enterDoze"); return
        }

        lastKnownState = "IDLE"
        currentDozeState = "IDLE"
        tempWakeLock.release()

        // Fix upstream #39: when waitForUnlock=true and user only glanced at the lockscreen,
        // re-enter Doze without resetting session start time or overwriting the saved radio snapshot.
        if (config.waitForUnlock && dozeSessionActive && radioController.networkStateCaptured) {
            log("Re-entering Doze after lockscreen glance (preserving active session & saved radio state)")
            shellController.applyDoze(config.useQuickDoze)
            SuiteBroadcaster.emitDozeState(context, SuiteContract.DozeStates.IDLE)
            return
        }

        if (dozeAppBlocklist.isNotEmpty()) {
            shellController.suspendBlockedApps(dozeAppBlocklist, config.whitelistCurrentApp)
        }
        for (pkg in dozeNotificationBlocklist) {
            if (pkg !in dozeAppBlocklist) shellController.setNotificationEnabledForPackage(pkg, false)
        }

        dozeSessionActive = true
        timeEnterDoze = System.currentTimeMillis()
        lastDozeEnterBatteryLife = currentBatteryOrZero()
        log("Entering Doze")
        shellController.applyDoze(config.useQuickDoze)
        lastScreenOff = Utils.getDateCurrentTimeZone(timeEnterDoze)

        if (!config.disableStats) {
            dozeUsageData = ForceDozeStore.recordStatEntry(
                applicationContext, dozeUsageData, "$timeEnterDoze,${lastDozeEnterBatteryLife.toFloat()},ENTER"
            )
        }

        if (shellController.quickDozeForced) {
            log("Quick Doze active: leaving motion & fingerprint sensors enabled")
        } else if (config.disableMotionSensors) {
            mainHandler.removeCallbacks(disableSensorsRunnable)
            mainHandler.postDelayed(disableSensorsRunnable, 2000L)
        }
        if (SuiteDozeBridge.holdRegistry.hasFlag(SuiteContract.HoldFlags.RADIO_TOGGLES)) {
            log("Suite RADIO_TOGGLES hold active, skipping radio toggles in enterDoze")
        } else {
            radioController.enterDozeHandleNetwork(context, config)
        }
        SuiteBroadcaster.emitDozeState(context, SuiteContract.DozeStates.IDLE)
    }

    private fun exitDoze(newDeviceIdleState: String) {
        timeExitDoze = System.currentTimeMillis()
        lastDozeExitBatteryLife = currentBatteryOrZero()
        lastKnownState = "ACTIVE"
        currentDozeState = "ACTIVE"
        dozeSessionActive = false
        shellController.leaveDoze()
        SuiteBroadcaster.emitDozeState(applicationContext, SuiteContract.DozeStates.ACTIVE)
        log("Exited Doze (previous state: $newDeviceIdleState)")

        if (!config.disableStats) {
            dozeUsageData = ForceDozeStore.recordStatEntry(
                applicationContext, dozeUsageData, "$timeExitDoze,${lastDozeExitBatteryLife.toFloat()},EXIT"
            )
        }

        shellController.reEnableBlockedAppsAndNotifications(dozeAppBlocklist, dozeNotificationBlocklist)
        restoreMotionSensors()
        if (config.showPersistentNotif) {
            mainHandler.removeCallbacks(updateNotifRunnable)
            mainHandler.postDelayed(updateNotifRunnable, 2000L)
        }
    }

    private fun currentBatteryOrZero(): Int =
        if (Utils.isConnectedToCharger(applicationContext)) 0 else Utils.getBatteryLevel(applicationContext)

    private fun cancelPendingEnterDoze() {
        mainHandler.removeCallbacks(enterDozeRunnable)
        runCatching {
            val am = getSystemService(AlarmManager::class.java)
            am?.cancel(enterDozeAlarmListener)
        }
    }

    private fun handleScreenOn() {
        log("handleScreenOn (lastKnownState=$lastKnownState)")
        cancelPendingEnterDoze()
        restoreMotionSensors()
        tempWakeLock.release()

        radioController.leaveDozeHandleNetwork(config)
        radioController.resetCapturedNetworkState()

        val state = getDeviceIdleState()
        if (state != "ACTIVE" || lastKnownState != "ACTIVE") {
            exitDoze(state)
        } else {
            shellController.reEnableBlockedAppsAndNotifications(dozeAppBlocklist, dozeNotificationBlocklist)
        }
    }

    override fun onUserPresent(context: Context) {
        log("Device unlocked (waitForUnlock=${config.waitForUnlock})")
        if (config.waitForUnlock) handleScreenOn()
    }

    override fun onScreenOn(context: Context) {
        log("Screen ON (waitForUnlock=${config.waitForUnlock})")
        // Cancel pending restriction and restore sensors & biometrics immediately so
        // lockscreen fingerprint unlock never gets blocked.
        cancelPendingEnterDoze()
        restoreMotionSensors()
        if (config.turnOffBiometricsInDoze) radioController.setBiometricsSensorState(true)
        if (config.turnOffAllSensorsInDoze) radioController.setAllSensorsState(true)
        if (!Utils.isDeviceLocked(context) || !config.waitForUnlock) handleScreenOn()
    }

    override fun onScreenOff(context: Context, lockTimeoutMs: Int) {
        log("Screen OFF")
        val totalWaitMs = ForceDozeTransitionPolicy.screenOffWaitMs(context, config, lockTimeoutMs, ::log) ?: return
        cancelPendingEnterDoze()
        if (totalWaitMs <= 0L) {
            enterDoze(context)
        } else {
            log("Scheduling Doze in ${totalWaitMs}ms via AlarmManager (no wakelock held during wait)")
            val am = getSystemService(AlarmManager::class.java)
            if (am != null) {
                am.setWindow(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + totalWaitMs,
                    1_000L,
                    "enforcedoze:enterDoze",
                    enterDozeAlarmListener,
                    mainHandler,
                )
            } else {
                tempWakeLock.acquire(totalWaitMs + 5_000L)
                mainHandler.postDelayed(enterDozeRunnable, totalWaitMs)
            }
        }
    }

    override fun onPowerConnected(context: Context) {
        if (!config.disableWhenCharging) return
        val state = getDeviceIdleState()
        if (state != "ACTIVE" || !Utils.isScreenOn(context)) {
            log("Charger connected, exiting Doze")
            cancelPendingEnterDoze()
            exitDoze(state)
        }
    }

    override fun onDeviceIdleModeChanged(context: Context) {
        if (Utils.isScreenOn(context)) return
        val newState = getDeviceIdleState()
        val previousState = lastKnownState
        lastKnownState = newState
        log("Device idle mode changed -> $newState")
        if (newState != previousState) SuiteBroadcaster.emitDozeState(context, newState)
        if (newState != "IDLE" && !maintenance) {
            maintenance = true
            if (!config.disableStats) {
                dozeUsageData = ForceDozeStore.recordStatEntry(
                    applicationContext, dozeUsageData,
                    "${System.currentTimeMillis()},${Utils.getBatteryLevel(applicationContext).toFloat()},EXIT_MAINTENANCE"
                )
            }
            radioController.leaveDozeHandleNetwork(config)
        } else if (newState == "IDLE" && maintenance) {
            maintenance = false
            if (!config.disableStats) {
                dozeUsageData = ForceDozeStore.recordStatEntry(
                    applicationContext, dozeUsageData,
                    "${System.currentTimeMillis()},${Utils.getBatteryLevel(applicationContext).toFloat()},ENTER_MAINTENANCE"
                )
            }
            if (SuiteDozeBridge.holdRegistry.hasFlag(SuiteContract.HoldFlags.RADIO_TOGGLES)) {
                log("Suite RADIO_TOGGLES hold active, skipping radio toggles on IDLE re-entry")
            } else {
                radioController.enterDozeHandleNetwork(context, config)
            }
        }
    }
}
