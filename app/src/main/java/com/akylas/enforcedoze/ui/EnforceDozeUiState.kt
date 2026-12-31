package com.akylas.enforcedoze.ui

import com.akylas.enforcedoze.DeviceHardwareSnapshot
import com.akylas.enforcedoze.DeviceProfileUser
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.PermissionDescriptor
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.ProfileHelper
import com.akylas.enforcedoze.ProfileKind
import com.akylas.enforcedoze.RecommendedDefaults
import com.akylas.enforcedoze.ui.theme.DarkThemeMode

/** Top-level navigation tabs displayed in the main EnforceDoze shell. */
enum class MainTab(val title: String) {
    DASHBOARD("Home"),
    SETTINGS("Settings"),
    STATS("Battery"),
    TUNABLES("Tunables"),
}

/** Secondary screens pushed over the active tab. */
enum class SubScreen {
    NONE,
    WHITELIST_APPS,
    BLOCK_APPS,
    BLOCK_NOTIFICATIONS,
    DEBUG_LOGS,
    TASKER_BROADCASTS,
    ABOUT,
}

/** Installed package entry scoped to a personal, work, or Private Space user profile. */
data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val userId: Int = 0,
    val profileKind: ProfileKind = ProfileKind.PERSONAL,
) {
    val storageKey: String get() = ProfileHelper.encodeEntryKey(packageName, userId)
    val isPrivateSpace: Boolean get() = profileKind == ProfileKind.PRIVATE_SPACE
}

/** Single recorded Doze or maintenance window entry for battery statistics. */
data class DozeSessionItem(
    val startMs: Long,
    val endMs: Long,
    val drainPercent: Int,
    val maintenance: Boolean,
    val dayHeader: String,
)

/** Aggregated Doze battery usage summary rendered on the Battery tab. */
data class DozeStatsSummary(
    val totalDozeMs: Long = 0L,
    val sessionCount: Int = 0,
    val drainPerHourText: String = "–",
    val sessions: List<DozeSessionItem> = emptyList(),
)

/** Immutable snapshot of user-configurable preferences mirrored in [EnforceDozeUiState]. */
data class AppSettingsSnapshot(
    val serviceEnabled: Boolean = false,
    val executionMode: ExecutionMode = ExecutionMode.PORTER,
    val disableWhenCharging: Boolean = true,
    val ignoreLockscreenTimeout: Boolean = true,
    val waitForUnlock: Boolean = false,
    val showPersistentNotif: Boolean = false,
    val showDisabledNotification: Boolean = false,
    val autoRotateAndBrightnessFix: Boolean = false,
    val ignoreIfHotspot: Boolean = true,
    val whitelistMusicAppNetwork: Boolean = false,
    val whitelistCurrentApp: Boolean = false,
    val disableMotionSensors: Boolean = false,
    val useQuickDoze: Boolean = false,
    val turnOffWiFiInDoze: Boolean = false,
    val turnOffDataInDoze: Boolean = false,
    val turnOnAirplaneInDoze: Boolean = false,
    val turnOffBluetoothInDoze: Boolean = false,
    val turnOffGPSInDoze: Boolean = false,
    val turnOffAllSensorsInDoze: Boolean = false,
    val turnOffBiometricsInDoze: Boolean = false,
    val turnOnBatterySaverInDoze: Boolean = false,
    val dozeEnterDelaySeconds: Int = 0,
    val customDozePeriods: List<String> = emptyList(),
    val disableStats: Boolean = false,
    val disableLogcat: Boolean = false,
    val darkThemeMode: DarkThemeMode = DarkThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val amoledBlack: Boolean = false,
)

/** Single immutable UI state emitted by [EnforceDozeViewModel]. */
data class EnforceDozeUiState(
    val activeTab: MainTab = MainTab.DASHBOARD,
    val subScreen: SubScreen = SubScreen.NONE,
    val settings: AppSettingsSnapshot = AppSettingsSnapshot(),
    val porterStatus: PorterController.Status = PorterController.Status.NotInstalled,
    val isRootAvailable: Boolean = false,
    val isDozeSupportedByOem: Boolean = true,
    val currentDozeState: String = "ACTIVE",
    val hardware: DeviceHardwareSnapshot? = null,
    val recommendation: RecommendedDefaults? = null,
    val permissions: List<PermissionDescriptor> = emptyList(),
    val stats: DozeStatsSummary = DozeStatsSummary(),
    val tunablesValues: Map<String, String> = emptyMap(),
    val whitelistedPackages: Set<String> = emptySet(),
    val appBlocklist: Set<String> = emptySet(),
    val notificationBlocklist: Set<String> = emptySet(),
    val installedApps: List<InstalledAppEntry> = emptyList(),
    val privateSpaceProfile: DeviceProfileUser? = null,
    val workProfile: DeviceProfileUser? = null,
    val privateSpaceApps: List<InstalledAppEntry> = emptyList(),
    val isLoadingApps: Boolean = false,
    val isLoadingPrivateSpace: Boolean = false,
    val isLoadingWhitelist: Boolean = false,
    val isLoadingLogs: Boolean = false,
    val isGrantingPermissions: Boolean = false,
    val logLines: List<String> = emptyList(),
    val snackbarMessage: String? = null,
) {
    /** True when the selected execution backend currently has usable privileged access. */
    val hasPrivilegedAccess: Boolean
        get() = when (settings.executionMode) {
            ExecutionMode.PORTER -> porterStatus is PorterController.Status.Ready
            ExecutionMode.ROOT -> isRootAvailable
            ExecutionMode.ADB_ONLY -> false
        }

    /** True when the service has either a privileged backend or both core ADB permissions. */
    val canRunService: Boolean
        get() {
            val dumpOk = permissions.firstOrNull { it.id == "android.permission.DUMP" }?.isGranted == true
            val secureOk = permissions.firstOrNull { it.id == "android.permission.WRITE_SECURE_SETTINGS" }?.isGranted == true
            return hasPrivilegedAccess || (dumpOk && secureOk)
        }
}
