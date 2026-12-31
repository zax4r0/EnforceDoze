package com.akylas.enforcedoze

import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.TreeMap
import java.util.regex.Pattern

/**
 * Privileged shell operations for [ForceDozeService]: entering/exiting Quick or Deep Doze,
 * restricting/restoring motion sensors (with brightness/rotation re-registration), and
 * suspending/unsuspending blocklisted apps and notifications across user profiles.
 */
internal class ForceDozeShellController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val log: (String) -> Unit,
) {
    companion object {
        private const val SENSOR_RESTRICT_PLACEHOLDER_PACKAGE = "dummy"
        private const val QUICK_DOZE_ENABLE_MODE_MANAGER =
            "c=$(settings get global device_idle_constants); " +
                "case \",\$c,\" in *,use_mode_manager=true,*) ;; " +
                "*) if [ -z \"\$c\" ] || [ \"\$c\" = null ]; then " +
                "settings put global device_idle_constants use_mode_manager=true; " +
                "else settings put global device_idle_constants \"\$c,use_mode_manager=true\"; fi; sleep 1;; esac"
    }

    private val appContext = context.applicationContext
    private val sensorLock = Any()
    private var motionSensorsRestricted = false

    @Volatile
    var quickDozeForced: Boolean = false
        private set

    fun hasPrivileged(): Boolean = PrivilegeExecutor.hasPrivilegedBackend(appContext)

    fun whitelistSelfForDoze(onNeedsFallback: () -> Unit) {
        if (hasPrivileged()) {
            log("Whitelisting EnforceDoze from battery optimization via Porter/Root")
            PrivilegeExecutor.execAsync(
                appContext,
                "cmd deviceidle whitelist +${appContext.packageName} || dumpsys deviceidle whitelist +${appContext.packageName}",
                privilegedOnly = true,
            )
        } else {
            onNeedsFallback()
        }
    }

    private fun canUseQuickDoze(useQuickDoze: Boolean): Boolean =
        useQuickDoze && Build.VERSION.SDK_INT >= ForceDozeService.QUICK_DOZE_MIN_SDK && hasPrivileged()

    fun applyDoze(useQuickDoze: Boolean) {
        if (hasPrivileged()) {
            if (canUseQuickDoze(useQuickDoze)) {
                log("Applying Quick Doze (sensors & screen-off fingerprint stay active)")
                quickDozeForced = true
                PrivilegeExecutor.execAsync(
                    appContext,
                    "$QUICK_DOZE_ENABLE_MODE_MANAGER; dumpsys deviceidle force-modemanager-quickdoze true; dumpsys deviceidle force-idle deep",
                    privilegedOnly = true,
                )
            } else {
                log("Applying Deep Doze via Porter/Root")
                PrivilegeExecutor.execAsync(appContext, "dumpsys deviceidle force-idle deep", privilegedOnly = true)
            }
        } else {
            val handler = DozeTunableHandler.getInstance()
            log("ADB-only mode: applying custom Doze tunables")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val cmd = handler.commandsList.joinToString("; ")
                PrivilegeExecutor.execAsync(appContext, cmd)
            } else {
                runCatching {
                    Settings.Global.putString(appContext.contentResolver, "device_idle_constants", handler.tunableString)
                }
            }
        }
    }

    fun leaveDoze() {
        if (hasPrivileged()) {
            if (quickDozeForced) {
                quickDozeForced = false
                PrivilegeExecutor.execAsync(
                    appContext,
                    "dumpsys deviceidle force-modemanager-quickdoze false; dumpsys deviceidle unforce",
                    privilegedOnly = true,
                )
            } else {
                PrivilegeExecutor.execAsync(appContext, "dumpsys deviceidle unforce", privilegedOnly = true)
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                PrivilegeExecutor.execAsync(
                    appContext,
                    "device_config reset trusted_defaults device_idle; dumpsys deviceidle step",
                )
            } else {
                runCatching {
                    Settings.Global.putString(appContext.contentResolver, "device_idle_constants", null)
                }
            }
        }
    }

    fun restrictMotionSensorsNow(sensorWhitelistPackage: String) {
        synchronized(sensorLock) {
            if (Utils.isScreenOn(appContext)) {
                log("Screen turned on before motion sensors were restricted, skipping")
                return
            }
            log("Restricting motion sensors")
            motionSensorsRestricted = true
            val targetPkg = sensorWhitelistPackage.ifBlank { SENSOR_RESTRICT_PLACEHOLDER_PACKAGE }
            PrivilegeExecutor.execAsync(appContext, "dumpsys sensorservice restrict $targetPkg")
        }
    }

    fun restoreMotionSensors(
        useAutoRotateAndBrightnessFix: Boolean,
        cancelPendingRestrict: () -> Unit,
    ) {
        synchronized(sensorLock) {
            cancelPendingRestrict()
            if (motionSensorsRestricted) {
                log("Re-enabling motion sensors")
                motionSensorsRestricted = false
                PrivilegeExecutor.execAsync(appContext, "dumpsys sensorservice enable") {
                    reRegisterBrightnessSensor(useAutoRotateAndBrightnessFix)
                }
            }
        }
    }

    private fun reRegisterBrightnessSensor(useAutoRotateAndBrightnessFix: Boolean) {
        if (useAutoRotateAndBrightnessFix && Utils.isWriteSettingsPermissionGranted(appContext)) {
            scope.launch(Dispatchers.IO) {
                autoRotateBrightnessFix()
            }
        } else if (Utils.isAutoBrightnessEnabled(appContext) && hasPrivileged()) {
            log("Re-registering adaptive brightness sensor")
            PrivilegeExecutor.execAsync(
                appContext,
                "settings put system screen_brightness_mode 0; sleep 0.1; settings put system screen_brightness_mode 1",
                privilegedOnly = true,
            )
        }
    }

    private fun autoRotateBrightnessFix() {
        val currentRotate = Utils.isAutoRotateEnabled(appContext)
        Utils.setAutoRotateEnabled(appContext, !currentRotate)
        Thread.sleep(100)
        Utils.setAutoRotateEnabled(appContext, currentRotate)
        Thread.sleep(100)
        val currentBright = Utils.isAutoBrightnessEnabled(appContext)
        Utils.setAutoBrightnessEnabled(appContext, !currentBright)
        Thread.sleep(100)
        Utils.setAutoBrightnessEnabled(appContext, currentBright)
    }

    fun suspendBlockedApps(appBlocklist: Set<String>, whitelistCurrentApp: Boolean) {
        if (!whitelistCurrentApp) {
            for (pkg in appBlocklist) setPackageState(pkg, false)
            return
        }
        if (hasPrivileged()) {
            PrivilegeExecutor.execAsync(
                appContext,
                "dumpsys activity activities | grep -E 'CurrentFocus|ResumedActivity|FocusedApp'",
                privilegedOnly = true,
            ) { result ->
                val focused = extractFocusedPackages(result.stdout)
                for (entry in appBlocklist) {
                    val (_, pkg) = ProfileHelper.decodeEntryKey(entry)
                    if (pkg !in focused) setPackageState(entry, false)
                }
            }
        } else {
            val focused = getNonRootFocusedPackageName()
            for (entry in appBlocklist) {
                val (_, pkg) = ProfileHelper.decodeEntryKey(entry)
                if (pkg != focused) setPackageState(entry, false)
            }
        }
    }

    fun reEnableBlockedAppsAndNotifications(
        appBlocklist: Set<String>,
        notificationBlocklist: Set<String>,
    ) {
        for (pkg in appBlocklist) {
            setPackageState(pkg, true)
        }
        for (pkg in notificationBlocklist) {
            if (pkg !in appBlocklist) {
                setNotificationEnabledForPackage(pkg, true)
            }
        }
    }

    fun setPackageState(entry: String, enabled: Boolean) {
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
        PrivilegeExecutor.execAsync(appContext, cmd, privilegedOnly = true)
    }

    fun setNotificationEnabledForPackage(entry: String, enabled: Boolean) {
        if (!hasPrivileged()) return
        val (userId, pkg) = ProfileHelper.decodeEntryKey(entry)
        val state = if (enabled) "true" else "false"
        val cmd = if (userId > 0) {
            "cmd notification set_notifications_enabled_for_package --user $userId $pkg $state || " +
                "cmd notification set_notifications_enabled_for_package $pkg $state"
        } else {
            "cmd notification set_notifications_enabled_for_package $pkg $state"
        }
        PrivilegeExecutor.execAsync(appContext, cmd, privilegedOnly = true)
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
        if (!Utils.isUsageStatsPermissionGranted(appContext)) return null
        val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 10_000, now) ?: return null
        val sorted = TreeMap<Long, String>()
        for (s in stats) sorted[s.lastTimeUsed] = s.packageName
        return if (sorted.isEmpty()) null else sorted[sorted.lastKey()]
    }
}
