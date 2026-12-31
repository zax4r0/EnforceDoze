package com.akylas.enforcedoze.ui

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.akylas.enforcedoze.DozeTunableHandler
import com.akylas.enforcedoze.DozeTunablesCatalog
import com.akylas.enforcedoze.PrivilegeExecutor
import com.akylas.enforcedoze.ui.theme.DarkThemeMode

/**
 * IO and preference-mapping helpers backing [EnforceDozeViewModel].
 *
 * Isolates SharedPreferences snapshots, PackageManager queries, whitelist parsing, tunable
 * command formatting, and logcat retrieval so the ViewModel focuses on state orchestration.
 */
internal object EnforceDozeDataLoaders {

    private const val EMPTY_LOGS_PLACEHOLDER =
        "No EnforceDoze logs captured yet. Turn on EnforceDoze or connect Porter/Root to read system logs."

    fun loadSettingsSnapshot(context: Context, prefs: SharedPreferences): AppSettingsSnapshot {
        val mode = PrivilegeExecutor.getExecutionMode(context)
        val periods = (prefs.getStringSet("customDozePeriods", emptySet()) ?: emptySet()).sorted()
        return AppSettingsSnapshot(
            serviceEnabled = prefs.getBoolean("serviceEnabled", false),
            executionMode = mode,
            disableWhenCharging = prefs.getBoolean("disableWhenCharging", true),
            ignoreLockscreenTimeout = prefs.getBoolean("ignoreLockscreenTimeout", true),
            waitForUnlock = prefs.getBoolean("waitForUnlock", false),
            showPersistentNotif = prefs.getBoolean("showPersistentNotif", false),
            showDisabledNotification = prefs.getBoolean("showDisabledNotification", false),
            autoRotateAndBrightnessFix = prefs.getBoolean("autoRotateAndBrightnessFix", false),
            ignoreIfHotspot = prefs.getBoolean("ignoreIfHotspot", true),
            whitelistMusicAppNetwork = prefs.getBoolean("whitelistMusicAppNetwork", false),
            whitelistCurrentApp = prefs.getBoolean("whitelistCurrentApp", false),
            disableMotionSensors = prefs.getBoolean("disableMotionSensors", false),
            useQuickDoze = prefs.getBoolean("useQuickDoze", false),
            turnOffWiFiInDoze = prefs.getBoolean("turnOffWiFiInDoze", false),
            turnOffDataInDoze = prefs.getBoolean("turnOffDataInDoze", false),
            turnOnAirplaneInDoze = prefs.getBoolean("turnOnAirplaneInDoze", false),
            turnOffBluetoothInDoze = prefs.getBoolean("turnOffBluetoothInDoze", false),
            turnOffGPSInDoze = prefs.getBoolean("turnOffGPSInDoze", false),
            turnOffAllSensorsInDoze = prefs.getBoolean("turnOffAllSensorsInDoze", false),
            turnOffBiometricsInDoze = prefs.getBoolean("turnOffBiometricsInDoze", false),
            turnOnBatterySaverInDoze = prefs.getBoolean("turnOnBatterySaverInDoze", false),
            dozeEnterDelaySeconds = prefs.getInt("dozeEnterDelay", 0),
            customDozePeriods = periods,
            disableStats = prefs.getBoolean("disableStats", false),
            disableLogcat = prefs.getBoolean("disableLogcat", false),
            darkThemeMode = DarkThemeMode.fromPref(prefs.getString("darkThemeMode", DarkThemeMode.SYSTEM.prefValue)),
            dynamicColor = prefs.getBoolean("dynamicColor", true),
            amoledBlack = prefs.getBoolean("amoledBlack", false),
        )
    }

    fun loadTunables(prefs: SharedPreferences): Map<String, String> =
        DozeTunablesCatalog.all.associate { spec ->
            spec.key to (prefs.getString(spec.key, spec.defaultValue) ?: spec.defaultValue)
        }

    fun buildTunableAdbCommand(): String {
        val handler = DozeTunableHandler.getInstance()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            handler.commandsList.joinToString(" && ") { "adb shell $it" }
        } else {
            "adb shell settings put global device_idle_constants ${handler.tunableString}"
        }
    }

    fun buildTunableShellCommand(): String {
        val handler = DozeTunableHandler.getInstance()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            handler.commandsList.joinToString("; ")
        } else {
            "settings put global device_idle_constants ${handler.tunableString}"
        }
    }

    fun loadInstalledApps(context: Context): List<InstalledAppEntry> {
        val pm = context.packageManager
        return pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .map { info ->
                val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                InstalledAppEntry(info.packageName, label, isSys)
            }
            .sortedWith(compareBy<InstalledAppEntry> { it.isSystem }.thenBy { it.label.lowercase() })
    }

    suspend fun loadDozeWhitelist(context: Context): Set<String> {
        // Fix upstream #121: use `cmd deviceidle whitelist` (ColorOS 17 / Android 15–18) with fallback.
        val result = PrivilegeExecutor.execBestEffort(
            context,
            "cmd deviceidle whitelist || dumpsys deviceidle whitelist",
        )
        return result.stdout
            .mapNotNull { line ->
                val trimmed = line.trim()
                val parts = trimmed.split(",")
                when {
                    parts.size >= 2 && parts[1].trim().contains(".") -> parts[1].trim()
                    parts.size == 1 && trimmed.contains(".") && !trimmed.contains(" ") -> trimmed
                    else -> null
                }
            }
            .toSet()
    }

    suspend fun loadDebugLogs(context: Context): List<String> {
        val result = PrivilegeExecutor.execBestEffort(
            context,
            "logcat -d -t 400 -s ForceDozeService EnforceDoze PorterController PrivilegeExecutor",
        )
        return if (result.stdout.isNotEmpty()) result.stdout else listOf(EMPTY_LOGS_PLACEHOLDER)
    }
}
