package com.akylas.enforcedoze

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings

/**
 * Captures pre-Doze radio/sensor/battery-saver states, applies configured Doze overrides,
 * and restores original states on wake or service shutdown.
 */
internal class ForceDozeRadioController(private val context: Context) {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver

    private var wasBatterySaverOn = false
    private var wasWiFiTurnedOn = false
    private var wasMobileDataTurnedOn = false
    private var wasAirplaneOn = false
    private var wasBluetoothOn = false
    private var wasGPSOn = false
    private var wasHotSpotTurnedOn = false

    @Volatile
    var networkStateCaptured: Boolean = false
        private set

    private fun hasPrivileged(): Boolean = PrivilegeExecutor.hasPrivilegedBackend(appContext)

    fun enterDozeHandleNetwork(context: Context, config: ForceDozeConfig) {
        if (config.whitelistMusicAppNetwork) {
            val notifService = NotificationService.getInstance()
            if (notifService != null) {
                runCatching {
                    notifService.getPlayingPackageName { playingPkg ->
                        actualEnterDozeHandleNetwork(context, config, playingPkg)
                    }
                    return
                }
            }
        }
        actualEnterDozeHandleNetwork(context, config, null)
    }

    private fun actualEnterDozeHandleNetwork(
        context: Context,
        config: ForceDozeConfig,
        playingPackageName: String?,
    ) {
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

        if (config.turnOffAllSensorsInDoze) setAllSensorsState(false)
        if (config.turnOffBiometricsInDoze) setBiometricsSensorState(false)
        if (config.turnOnBatterySaverInDoze && !wasBatterySaverOn) setBatterySaverState(true)

        val allowRadioCut = (config.ignoreIfHotspot || !wasHotSpotTurnedOn) && playingPackageName == null
        if (config.turnOnAirplaneInDoze && allowRadioCut && !wasAirplaneOn) setAirplaneState(true)
        if (config.turnOffBluetoothInDoze && wasBluetoothOn && playingPackageName == null) setBluetoothState(false)
        if (config.turnOffGPSInDoze && wasGPSOn && playingPackageName == null) setGPSState(false)
        if (config.turnOffWiFiInDoze && allowRadioCut && wasWiFiTurnedOn) setWiFiState(false)

        if (config.turnOffDataInDoze && wasMobileDataTurnedOn &&
            (config.ignoreIfHotspot || !wasHotSpotTurnedOn) &&
            (playingPackageName == null || Utils.isWiFiConnectedWithInternet(context))
        ) {
            setMobileDataState(false)
        }
    }

    fun leaveDozeHandleNetwork(config: ForceDozeConfig) {
        if (!networkStateCaptured) return
        if (config.turnOnAirplaneInDoze && !wasAirplaneOn) setAirplaneState(false)
        if (config.turnOffBluetoothInDoze && wasBluetoothOn) setBluetoothState(true)
        if (config.turnOffGPSInDoze && wasGPSOn) setGPSState(true)
        if (config.turnOffWiFiInDoze && wasWiFiTurnedOn) setWiFiState(true)
        if (config.turnOffAllSensorsInDoze) setAllSensorsState(true)
        if (config.turnOnBatterySaverInDoze && !wasBatterySaverOn) setBatterySaverState(false)
        if (config.turnOffDataInDoze && wasMobileDataTurnedOn) setMobileDataState(true)
    }

    fun resetCapturedNetworkState() {
        networkStateCaptured = false
        wasWiFiTurnedOn = false
        wasBatterySaverOn = false
        wasMobileDataTurnedOn = false
        wasAirplaneOn = false
        wasBluetoothOn = false
        wasGPSOn = false
        wasHotSpotTurnedOn = false
    }

    fun setAllSensorsState(enabled: Boolean) {
        if (!hasPrivileged()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Modern Android 14–18 sensor privacy shell command.
            val action = if (enabled) "disable" else "enable"
            PrivilegeExecutor.execAsync(
                appContext,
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
                appContext,
                "service call sensor_privacy $code i32 ${if (enabled) 0 else 1}",
                privilegedOnly = true,
            )
        }
    }

    fun setBiometricsSensorState(enabled: Boolean) {
        if (!hasPrivileged()) return
        PrivilegeExecutor.execAsync(
            appContext,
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
        PrivilegeExecutor.execAsync(appContext, cmd, privilegedOnly = true)
    }

    private fun setAirplaneState(enabled: Boolean) {
        if (!hasPrivileged()) return
        val cmd = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "cmd connectivity airplane-mode ${if (enabled) "enable" else "disable"}"
        } else {
            "settings put global airplane_mode_on ${if (enabled) 1 else 0}; " +
                "am broadcast -a android.intent.action.AIRPLANE_MODE --ez state $enabled"
        }
        PrivilegeExecutor.execAsync(appContext, cmd, privilegedOnly = true)
    }

    private fun setBluetoothState(enabled: Boolean) {
        if (!hasPrivileged()) return
        PrivilegeExecutor.execAsync(
            appContext,
            "svc bluetooth ${if (enabled) "enable" else "disable"}",
            privilegedOnly = true,
        )
    }

    private fun setGPSState(enabled: Boolean) {
        if (!hasPrivileged()) return
        // Matches LOCATION_MODE read in SystemStateUtils so restore returns to the prior mode.
        @Suppress("DEPRECATION")
        val mode = if (enabled) Settings.Secure.LOCATION_MODE_HIGH_ACCURACY else Settings.Secure.LOCATION_MODE_OFF
        PrivilegeExecutor.execAsync(
            appContext,
            "settings put secure location_mode $mode",
            privilegedOnly = true,
        )
    }

    private fun setWiFiState(enabled: Boolean) {
        if (hasPrivileged()) {
            PrivilegeExecutor.execAsync(
                appContext,
                "svc wifi ${if (enabled) "enable" else "disable"}",
                privilegedOnly = true,
            )
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Direct WifiManager toggle is only permitted below Android 10 without shell privileges.
            @Suppress("DEPRECATION")
            val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            wifi.isWifiEnabled = enabled
        }
    }

    private fun setMobileDataState(enabled: Boolean) {
        if (!hasPrivileged()) return
        PrivilegeExecutor.execAsync(
            appContext,
            "svc data ${if (enabled) "enable" else "disable"}",
            privilegedOnly = true,
        )
    }
}
