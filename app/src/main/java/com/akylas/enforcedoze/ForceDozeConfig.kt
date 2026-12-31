package com.akylas.enforcedoze

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import androidx.preference.PreferenceManager
import java.util.LinkedHashSet

/**
 * Immutable snapshot of [ForceDozeService] preferences loaded on start and settings reload events.
 */
internal data class ForceDozeConfig(
    val disableWhenCharging: Boolean = true,
    val disableMotionSensors: Boolean = false,
    val useQuickDoze: Boolean = false,
    val useAutoRotateAndBrightnessFix: Boolean = false,
    val showPersistentNotif: Boolean = false,
    val ignoreLockscreenTimeout: Boolean = true,
    val waitForUnlock: Boolean = false,
    val turnOffAllSensorsInDoze: Boolean = false,
    val turnOffBiometricsInDoze: Boolean = false,
    val turnOnBatterySaverInDoze: Boolean = false,
    val turnOnAirplaneInDoze: Boolean = false,
    val turnOffBluetoothInDoze: Boolean = false,
    val turnOffGPSInDoze: Boolean = false,
    val turnOffWiFiInDoze: Boolean = false,
    val ignoreIfHotspot: Boolean = true,
    val turnOffDataInDoze: Boolean = false,
    val whitelistMusicAppNetwork: Boolean = false,
    val whitelistCurrentApp: Boolean = false,
    val disableStats: Boolean = false,
    val dozeEnterDelay: Int = 0,
    val sensorWhitelistPackage: String = "",
) {
    companion object {
        fun fromPreferences(prefs: SharedPreferences): ForceDozeConfig = ForceDozeConfig(
            turnOffDataInDoze = prefs.getBoolean("turnOffDataInDoze", false),
            ignoreIfHotspot = prefs.getBoolean("ignoreIfHotspot", true),
            turnOffWiFiInDoze = prefs.getBoolean("turnOffWiFiInDoze", false),
            turnOffAllSensorsInDoze = prefs.getBoolean("turnOffAllSensorsInDoze", false),
            turnOffBiometricsInDoze = prefs.getBoolean("turnOffBiometricsInDoze", false),
            turnOnBatterySaverInDoze = prefs.getBoolean("turnOnBatterySaverInDoze", false),
            turnOnAirplaneInDoze = prefs.getBoolean("turnOnAirplaneInDoze", false),
            turnOffBluetoothInDoze = prefs.getBoolean("turnOffBluetoothInDoze", false),
            turnOffGPSInDoze = prefs.getBoolean("turnOffGPSInDoze", false),
            whitelistMusicAppNetwork = prefs.getBoolean("whitelistMusicAppNetwork", false),
            whitelistCurrentApp = prefs.getBoolean("whitelistCurrentApp", false),
            ignoreLockscreenTimeout = prefs.getBoolean("ignoreLockscreenTimeout", true),
            waitForUnlock = prefs.getBoolean("waitForUnlock", false),
            dozeEnterDelay = prefs.getInt("dozeEnterDelay", 0),
            useAutoRotateAndBrightnessFix = prefs.getBoolean("autoRotateAndBrightnessFix", false),
            sensorWhitelistPackage = prefs.getString("sensorWhitelistPackage", "") ?: "",
            disableMotionSensors = prefs.getBoolean("disableMotionSensors", false),
            useQuickDoze = prefs.getBoolean("useQuickDoze", false),
            disableStats = prefs.getBoolean("disableStats", false),
            disableWhenCharging = prefs.getBoolean("disableWhenCharging", true),
            showPersistentNotif = prefs.getBoolean("showPersistentNotif", false),
        )
    }
}

/**
 * Bounded ring buffer and preference loaders for [ForceDozeService] blocklists and usage stats.
 */
internal object ForceDozeStore {
    private const val MAX_STATS_ENTRIES = 100

    fun loadUsageData(prefs: SharedPreferences): MutableSet<String> =
        LinkedHashSet(prefs.getStringSet("dozeUsageDataAdvanced", emptySet()) ?: emptySet())

    fun loadNotificationBlocklist(prefs: SharedPreferences): Set<String> =
        LinkedHashSet(prefs.getStringSet("notificationBlockList", emptySet()) ?: emptySet())

    fun loadAppBlocklist(prefs: SharedPreferences): Set<String> =
        LinkedHashSet(prefs.getStringSet("dozeAppBlockList", emptySet()) ?: emptySet())

    fun recordStatEntry(context: Context, buffer: MutableSet<String>, entry: String): MutableSet<String> {
        buffer.add(entry)
        // Bounded ring buffer keeps SharedPreferences memory lean (Android 18 cgroup v2).
        val next = if (buffer.size > MAX_STATS_ENTRIES) {
            LinkedHashSet(buffer.sortedDescending().take(MAX_STATS_ENTRIES))
        } else {
            buffer
        }
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putStringSet("dozeUsageDataAdvanced", LinkedHashSet(next))
            .apply()
        return next
    }
}

/**
 * Pure decision helpers and wake lock holder for [ForceDozeService] state transitions.
 */
internal object ForceDozeTransitionPolicy {
    fun resolveIdleState(pm: PowerManager): String = when {
        pm.isDeviceIdleMode -> "IDLE"
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && pm.isDeviceLightIdleMode -> "LIGHT_IDLE"
        else -> "ACTIVE"
    }

    /** Returns wait duration in ms before entering Doze, or `null` if entry should be skipped. */
    fun screenOffWaitMs(
        context: Context,
        config: ForceDozeConfig,
        lockTimeoutMs: Int,
        log: (String) -> Unit,
    ): Long? {
        val delayMs = config.dozeEnterDelay * 1000L
        return when {
            config.disableWhenCharging && Utils.isConnectedToCharger(context) -> {
                log("Charging and disableWhenCharging=true, skipping Doze"); null
            }
            Utils.isUserInCommunicationCall(context) -> {
                log("VoIP/communication call active, skipping Doze"); null
            }
            Utils.isUserInCall(context) -> {
                log("Phone call active, skipping Doze"); null
            }
            config.ignoreLockscreenTimeout -> delayMs
            else -> lockTimeoutMs + delayMs
        }
    }
}

/** Single-slot partial wake lock guarding delayed screen-off Doze entry. */
internal class TempWakeLockHolder(private val pm: PowerManager) {
    private var lock: PowerManager.WakeLock? = null

    fun acquire(durationMs: Long) {
        release()
        lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "enforcedoze:tempWakelock").apply {
            acquire(durationMs.coerceIn(5_000L, 10 * 60 * 1000L))
        }
    }

    fun release() {
        runCatching { if (lock?.isHeld == true) lock?.release() }
        lock = null
    }
}
