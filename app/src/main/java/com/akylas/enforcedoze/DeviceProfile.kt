package com.akylas.enforcedoze

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.preference.PreferenceManager

enum class DeviceFamily(val displayName: String) {
    GOOGLE_PIXEL("Google Pixel"),
    SAMSUNG("Samsung Galaxy"),
    ONEPLUS_OPPO("OnePlus / OPPO"),
    XIAOMI("Xiaomi / POCO / Redmi"),
    NOTHING("Nothing"),
    GENERIC("Android Device"),
}

data class DeviceHardwareSnapshot(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val sdkInt: Int,
    val hasFingerprintHardware: Boolean,
) {
    val displayLabel: String
        get() {
            val cleanModel = model.trim()
            val cleanMfr = manufacturer.trim()
            return if (cleanModel.startsWith(cleanMfr, ignoreCase = true)) {
                cleanModel
            } else {
                "$cleanMfr $cleanModel".trim()
            }
        }

    val androidVersionLabel: String
        get() = when {
            sdkInt >= 38 -> "Android 18 (API $sdkInt)"
            sdkInt == 37 -> "Android 17 (API 37)"
            sdkInt == 36 -> "Android 16 (API 36)"
            sdkInt == 35 -> "Android 15 (API 35)"
            sdkInt == 34 -> "Android 14 (API 34)"
            else -> "Android API $sdkInt"
        }
}

data class RecommendedDefaults(
    val family: DeviceFamily,
    val profileTitle: String,
    val profileSummary: String,
    val fingerprintSafetyNote: String?,
    val useQuickDoze: Boolean,
    val disableMotionSensors: Boolean,
    val dozeEnterDelaySeconds: Int,
    val turnOffAllSensorsInDoze: Boolean,
    val turnOffBiometricsInDoze: Boolean,
    val turnOnBatterySaverInDoze: Boolean,
    val waitForUnlock: Boolean,
    val disableWhenCharging: Boolean,
    val ignoreLockscreenTimeout: Boolean,
    val ignoreIfHotspot: Boolean,
    val autoRotateAndBrightnessFix: Boolean,
    val autoSelectedPermissions: List<String>,
) {
    val supportsQuickDoze: Boolean get() = useQuickDoze
}

data class PermissionDescriptor(
    val id: String,
    val title: String,
    val humanDescription: String,
    val deviceReason: String,
    val autoSelected: Boolean,
    val canGrantViaShell: Boolean,
    val isGranted: Boolean,
)

/**
 * Detects device vendor, Android version, and fingerprint hardware so EnforceDoze auto-selects
 * safe settings & permissions (especially preventing screen-off fingerprint failures on Google Pixel
 * and other devices with under-display fingerprint sensors).
 */
object DeviceProfileEngine {
    private const val PREF_PROFILE_APPLIED_VERSION = "deviceProfileAppliedVersion"
    private const val CURRENT_PROFILE_VERSION = 2

    fun captureHardware(context: Context): DeviceHardwareSnapshot {
        val hasFingerprint = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        }.getOrDefault(false)

        return DeviceHardwareSnapshot(
            manufacturer = Build.MANUFACTURER ?: "",
            brand = Build.BRAND ?: "",
            model = Build.MODEL ?: "",
            device = Build.DEVICE ?: "",
            sdkInt = Build.VERSION.SDK_INT,
            hasFingerprintHardware = hasFingerprint,
        )
    }

    fun detectFamily(hw: DeviceHardwareSnapshot): DeviceFamily {
        val combined = "${hw.manufacturer} ${hw.brand} ${hw.model}".lowercase()
        return when {
            combined.contains("google") || combined.contains("pixel") -> DeviceFamily.GOOGLE_PIXEL
            combined.contains("samsung") -> DeviceFamily.SAMSUNG
            combined.contains("oneplus") || combined.contains("oppo") || combined.contains("realme") -> DeviceFamily.ONEPLUS_OPPO
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") -> DeviceFamily.XIAOMI
            combined.contains("nothing") -> DeviceFamily.NOTHING
            else -> DeviceFamily.GENERIC
        }
    }

    /**
     * Pure deterministic computation of device-tailored safe defaults (also covered by JVM unit tests).
     */
    fun computeRecommendation(hw: DeviceHardwareSnapshot): RecommendedDefaults {
        val family = detectFamily(hw)
        val supportsQuickDoze = hw.sdkInt >= Build.VERSION_CODES.VANILLA_ICE_CREAM // Android 15+ (API 35+)

        val corePermissions = buildList {
            add("DUMP")
            add("WRITE_SECURE_SETTINGS")
            add("READ_PHONE_STATE")
            add("BATTERY_WHITELIST")
            if (hw.sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                add("POST_NOTIFICATIONS")
            }
        }

        return when {
            family == DeviceFamily.GOOGLE_PIXEL -> {
                val delaySec = if (hw.hasFingerprintHardware) 30 else 15
                RecommendedDefaults(
                    family = family,
                    profileTitle = "Google Pixel · Screen-Off Fingerprint Safe",
                    profileSummary = if (supportsQuickDoze) {
                        "Uses Android Quick Doze instead of restricting motion sensors, plus a ${delaySec}s settle delay so Pixel screen-off fingerprint, tap-to-wake, and Always-On Display stay reliable."
                    } else {
                        "Keeps motion sensors and biometrics untouched with a ${delaySec}s settle delay so Pixel screen-off fingerprint unlock doesn't stop working after screen off."
                    },
                    fingerprintSafetyNote = "On Google Pixel devices, restricting sensorservice, forcing Deep Doze at 0s, or enabling Battery Saver/Biometric lockouts while screen-off can put the under-display fingerprint sensor to sleep. EnforceDoze automatically uses Quick Doze (Android 15+) and a ${delaySec}s settle delay to keep fingerprint unlock responsive.",
                    useQuickDoze = supportsQuickDoze,
                    disableMotionSensors = false,
                    dozeEnterDelaySeconds = delaySec,
                    turnOffAllSensorsInDoze = false,
                    turnOffBiometricsInDoze = false,
                    turnOnBatterySaverInDoze = false,
                    waitForUnlock = false,
                    disableWhenCharging = true,
                    ignoreLockscreenTimeout = true,
                    ignoreIfHotspot = true,
                    autoRotateAndBrightnessFix = false,
                    autoSelectedPermissions = corePermissions,
                )
            }

            hw.hasFingerprintHardware -> {
                val delaySec = 15
                RecommendedDefaults(
                    family = family,
                    profileTitle = "${family.displayName} · Fingerprint-Safe Profile",
                    profileSummary = if (supportsQuickDoze) {
                        "Enables Android Quick Doze so movement won't interrupt Doze while keeping your fingerprint sensor, tap-to-wake, and auto-brightness active."
                    } else {
                        "Uses a ${delaySec}s settle delay and avoids sensor restrictions so your fingerprint sensor stays awake when the screen is off."
                    },
                    fingerprintSafetyNote = "Fingerprint hardware detected. Sensor restriction, sensor privacy, and biometric lockouts stay disabled by default so screen-off fingerprint unlock continues working reliably.",
                    useQuickDoze = supportsQuickDoze,
                    disableMotionSensors = false,
                    dozeEnterDelaySeconds = delaySec,
                    turnOffAllSensorsInDoze = false,
                    turnOffBiometricsInDoze = false,
                    turnOnBatterySaverInDoze = false,
                    waitForUnlock = false,
                    disableWhenCharging = true,
                    ignoreLockscreenTimeout = true,
                    ignoreIfHotspot = true,
                    autoRotateAndBrightnessFix = false,
                    autoSelectedPermissions = corePermissions,
                )
            }

            else -> {
                RecommendedDefaults(
                    family = family,
                    profileTitle = "${family.displayName} · Balanced Doze Profile",
                    profileSummary = if (supportsQuickDoze) {
                        "Uses Android Quick Doze for maximum standby savings while preserving all sensors."
                    } else {
                        "Enters Doze promptly after screen-off with safe defaults that keep calls, charging, and hotspots working normally."
                    },
                    fingerprintSafetyNote = null,
                    useQuickDoze = supportsQuickDoze,
                    disableMotionSensors = !supportsQuickDoze,
                    dozeEnterDelaySeconds = 0,
                    turnOffAllSensorsInDoze = false,
                    turnOffBiometricsInDoze = false,
                    turnOnBatterySaverInDoze = false,
                    waitForUnlock = false,
                    disableWhenCharging = true,
                    ignoreLockscreenTimeout = true,
                    ignoreIfHotspot = true,
                    autoRotateAndBrightnessFix = false,
                    autoSelectedPermissions = corePermissions,
                )
            }
        }
    }

    /**
     * Applies device-aware defaults automatically on first launch (or upgrades legacy Shizuku mode),
     * without overwriting user customizations on subsequent app opens.
     */
    fun applyDefaultsIfFirstRun(context: Context): Boolean {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        // Always migrate legacy "shizuku" execution mode to direct Porter
        if (prefs.getString("executionMode", null) == "shizuku") {
            prefs.edit().putString("executionMode", ExecutionMode.PORTER.prefValue).apply()
        }
        if (prefs.getInt(PREF_PROFILE_APPLIED_VERSION, 0) >= CURRENT_PROFILE_VERSION) {
            return false
        }
        applyRecommendedDefaults(context)
        return true
    }

    /**
     * Applies the detected device's safe defaults immediately.
     */
    fun applyRecommendedDefaults(context: Context): RecommendedDefaults {
        val hw = captureHardware(context)
        val rec = computeRecommendation(hw)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val currentMode = prefs.getString("executionMode", null)

        prefs.edit().apply {
            // Default to Porter directly unless user already chose Root and it's active
            if (currentMode == null || currentMode == "shizuku") {
                putString("executionMode", ExecutionMode.PORTER.prefValue)
            }
            putBoolean("useQuickDoze", rec.useQuickDoze)
            putBoolean("disableMotionSensors", rec.disableMotionSensors)
            putInt("dozeEnterDelay", rec.dozeEnterDelaySeconds)
            putBoolean("turnOffAllSensorsInDoze", rec.turnOffAllSensorsInDoze)
            putBoolean("turnOffBiometricsInDoze", rec.turnOffBiometricsInDoze)
            putBoolean("turnOnBatterySaverInDoze", rec.turnOnBatterySaverInDoze)
            putBoolean("waitForUnlock", rec.waitForUnlock)
            putBoolean("disableWhenCharging", rec.disableWhenCharging)
            putBoolean("ignoreLockscreenTimeout", rec.ignoreLockscreenTimeout)
            putBoolean("ignoreIfHotspot", rec.ignoreIfHotspot)
            putBoolean("autoRotateAndBrightnessFix", rec.autoRotateAndBrightnessFix)
            putInt(PREF_PROFILE_APPLIED_VERSION, CURRENT_PROFILE_VERSION)
            apply()
        }
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
        return rec
    }

    fun inspectPermissions(context: Context): List<PermissionDescriptor> {
        val hw = captureHardware(context)
        val rec = computeRecommendation(hw)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isIgnoringBattery = pm.isIgnoringBatteryOptimizations(context.packageName)
        val needsWriteSettings = prefs.getBoolean("autoRotateAndBrightnessFix", false)
        val needsUsageStats = prefs.getBoolean("whitelistCurrentApp", false) && !PrivilegeExecutor.hasPrivilegedBackend(context)
        val needsNotifListener = prefs.getBoolean("whitelistMusicAppNetwork", false)

        return buildList {
            add(
                PermissionDescriptor(
                    id = "android.permission.DUMP",
                    title = "Doze State Access (DUMP)",
                    humanDescription = "Lets EnforceDoze check whether your phone is awake or in Doze mode and manage the Doze whitelist.",
                    deviceReason = "Auto-selected for all devices · granted automatically via Porter or Root.",
                    autoSelected = true,
                    canGrantViaShell = true,
                    isGranted = Utils.isDumpPermissionGranted(context),
                )
            )
            add(
                PermissionDescriptor(
                    id = "android.permission.WRITE_SECURE_SETTINGS",
                    title = "System Power Constants",
                    humanDescription = "Allows EnforceDoze to configure Android's Quick Doze mode manager and custom Doze tunables cleanly.",
                    deviceReason = if (rec.useQuickDoze) {
                        "Auto-selected for ${hw.displayLabel} to enable fingerprint-safe Quick Doze."
                    } else {
                        "Auto-selected for Android 7+ Doze controls · granted via Porter or Root."
                    },
                    autoSelected = true,
                    canGrantViaShell = true,
                    isGranted = Utils.isSecureSettingsPermissionGranted(context),
                )
            )
            add(
                PermissionDescriptor(
                    id = "android.permission.READ_PHONE_STATE",
                    title = "Phone Call Detection",
                    humanDescription = "Prevents your phone from entering Deep Doze or shutting off mobile radios while you are on a voice call.",
                    deviceReason = "Auto-selected so active phone calls are never dropped.",
                    autoSelected = true,
                    canGrantViaShell = true,
                    isGranted = Utils.isReadPhoneStatePermissionGranted(context),
                )
            )
            add(
                PermissionDescriptor(
                    id = "BATTERY_WHITELIST",
                    title = "Unrestricted Battery Usage",
                    humanDescription = "Prevents Android from pausing EnforceDoze in the background so your radios and sensors always restore instantly on wake.",
                    deviceReason = "Auto-selected for reliable wake-up recovery on ${hw.androidVersionLabel}.",
                    autoSelected = true,
                    canGrantViaShell = true,
                    isGranted = isIgnoringBattery,
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    PermissionDescriptor(
                        id = "android.permission.POST_NOTIFICATIONS",
                        title = "Service Notifications",
                        humanDescription = "Lets Android show the minimal background service status notification required on Android 13–18.",
                        deviceReason = "Auto-selected for Android 13+ foreground service compliance.",
                        autoSelected = true,
                        canGrantViaShell = true,
                        isGranted = Utils.isPostNotificationPermissionGranted(context),
                    )
                )
            }
            add(
                PermissionDescriptor(
                    id = "android.permission.WRITE_SETTINGS",
                    title = "Modify Display Settings (Optional)",
                    humanDescription = "Only needed if you turn on the legacy Auto-Rotate & Brightness Fix after restricting motion sensors.",
                    deviceReason = if (needsWriteSettings) {
                        "Enabled because Auto-Rotate/Brightness Fix is turned on."
                    } else {
                        "Skipped by default on ${hw.displayLabel} (not needed when sensors stay active)."
                    },
                    autoSelected = needsWriteSettings,
                    canGrantViaShell = true,
                    isGranted = Utils.isWriteSettingsPermissionGranted(context),
                )
            )
            add(
                PermissionDescriptor(
                    id = "android.permission.PACKAGE_USAGE_STATS",
                    title = "App Usage Access (Optional)",
                    humanDescription = "Used only when 'Keep active app running' is enabled without Porter or Root.",
                    deviceReason = if (needsUsageStats) {
                        "Needed for active-app detection in ADB-only mode."
                    } else {
                        "Optional — not needed when using Porter or Root."
                    },
                    autoSelected = needsUsageStats,
                    canGrantViaShell = true,
                    isGranted = Utils.isUsageStatsPermissionGranted(context),
                )
            )
            add(
                PermissionDescriptor(
                    id = "NOTIFICATION_LISTENER",
                    title = "Notification Access (Optional)",
                    humanDescription = "Detects active music or podcast playback so EnforceDoze doesn't turn off Wi-Fi or mobile data while listening.",
                    deviceReason = if (needsNotifListener) {
                        "Needed because 'Keep network on for music' is enabled."
                    } else {
                        "Optional — only needed if you turn on music playback protection."
                    },
                    autoSelected = needsNotifListener,
                    canGrantViaShell = false,
                    isGranted = NotificationService.getInstance() != null,
                )
            )
        }
    }
}
