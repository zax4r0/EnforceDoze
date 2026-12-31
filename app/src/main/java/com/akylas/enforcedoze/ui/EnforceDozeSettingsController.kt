package com.akylas.enforcedoze.ui

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.akylas.enforcedoze.AppEventBus
import com.akylas.enforcedoze.DeviceProfileEngine
import com.akylas.enforcedoze.DozeTunablesCatalog
import com.akylas.enforcedoze.PrivilegeExecutor
import com.akylas.enforcedoze.ProfileHelper
import com.akylas.enforcedoze.SettingsBackup
import com.akylas.enforcedoze.Utils
import com.akylas.enforcedoze.ui.theme.DarkThemeMode
import java.util.LinkedHashSet
import java.util.Locale

/**
 * Encapsulates preference writes, custom Doze period scheduling, blocklist updates, whitelist
 * commands, and backup/restore operations for [EnforceDozeViewModel].
 */
internal class EnforceDozeSettingsController(
    private val context: Context,
    private val prefs: SharedPreferences,
) {
    fun setBoolPref(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        if (key == "disableLogcat") Utils.reloadLogcatSetting(context)
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
    }

    fun setDozeEnterDelay(seconds: Int) {
        prefs.edit().putInt("dozeEnterDelay", seconds.coerceIn(0, 1800)).apply()
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
    }

    fun addCustomDozePeriod(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int): String? {
        if (startHour * 60 + startMinute == endHour * 60 + endMinute) {
            return "Start and end times must be different"
        }
        val entry = String.format(Locale.US, "%02d:%02d-%02d:%02d", startHour, startMinute, endHour, endMinute)
        val updated = LinkedHashSet(prefs.getStringSet("customDozePeriods", emptySet()) ?: emptySet())
        updated.add(entry)
        prefs.edit().putStringSet("customDozePeriods", updated).apply()
        Utils.scheduleNextCustomDozePeriodBoundary(context)
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
        return null
    }

    fun removeCustomDozePeriod(period: String) {
        val updated = LinkedHashSet(prefs.getStringSet("customDozePeriods", emptySet()) ?: emptySet())
        updated.remove(period)
        prefs.edit().putStringSet("customDozePeriods", updated).apply()
        Utils.scheduleNextCustomDozePeriodBoundary(context)
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
    }

    fun setDarkThemeMode(mode: DarkThemeMode) {
        prefs.edit().putString("darkThemeMode", mode.prefValue).apply()
    }

    fun resetTunablesToAndroidDefaults() {
        val editor = prefs.edit()
        for (spec in DozeTunablesCatalog.all) editor.putString(spec.key, spec.defaultValue)
        editor.apply()
    }

    fun toggleAppBlocklist(entryKey: String): Pair<Set<String>?, String?> {
        val clean = entryKey.trim()
        if (clean.isEmpty()) return null to null
        val (_, pkg) = ProfileHelper.decodeEntryKey(clean)
        val updated = LinkedHashSet(prefs.getStringSet("dozeAppBlockList", emptySet()) ?: emptySet())
        if (clean !in updated && pkg in ProfileHelper.PROTECTED_SYSTEM_PACKAGES) {
            return null to "Blocked for safety: $pkg is a critical system package"
        }
        if (!updated.remove(clean)) updated.add(clean)
        prefs.edit().putStringSet("dozeAppBlockList", updated).apply()
        AppEventBus.emit(AppEventBus.Event.ReloadAppBlocklist)
        return updated to null
    }

    fun toggleNotificationBlocklist(entryKey: String): Set<String>? {
        val clean = entryKey.trim()
        if (clean.isEmpty()) return null
        val updated = LinkedHashSet(prefs.getStringSet("notificationBlockList", emptySet()) ?: emptySet())
        if (!updated.remove(clean)) updated.add(clean)
        prefs.edit().putStringSet("notificationBlockList", updated).apply()
        AppEventBus.emit(AppEventBus.Event.ReloadNotificationBlocklist)
        return updated
    }

    suspend fun toggleDozeWhitelist(packageName: String, add: Boolean): Result<String> {
        val clean = packageName.trim()
        val op = if (add) "+$clean" else "-$clean"
        val res = PrivilegeExecutor.execBestEffort(
            context,
            "cmd deviceidle whitelist $op || dumpsys deviceidle whitelist $op",
        )
        return if (res.isSuccess) {
            Result.success(if (add) "Added $clean to Doze whitelist" else "Removed $clean from Doze whitelist")
        } else {
            val err = res.stderr.firstOrNull().orEmpty()
            Result.failure(
                IllegalStateException(
                    if (err.isNotBlank()) "Whitelist failed: $err"
                    else "Failed to update whitelist — connect Porter/Root or grant DUMP"
                )
            )
        }
    }

    suspend fun enableDozeOnUnsupportedDevice() {
        PrivilegeExecutor.execBestEffort(
            context,
            "setprop persist.sys.doze_powersave true; dumpsys deviceidle disable all; dumpsys deviceidle enable all",
        )
    }

    suspend fun resetForceDoze() {
        Utils.stopForceDozeService(context)
        PrivilegeExecutor.execBestEffort(
            context,
            "dumpsys sensorservice enable; dumpsys deviceidle force-modemanager-quickdoze false; dumpsys deviceidle unforce; dumpsys deviceidle disable all; dumpsys deviceidle enable all",
        )
        prefs.edit().clear().commit()
        DeviceProfileEngine.applyRecommendedDefaults(context)
    }

    fun exportBackup(uri: Uri): Result<Unit> = runCatching { SettingsBackup.export(context, uri) }

    fun restoreBackup(uri: Uri): Result<Int> = runCatching { SettingsBackup.restore(context, uri) }
}
