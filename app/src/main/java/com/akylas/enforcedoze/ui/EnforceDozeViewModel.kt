package com.akylas.enforcedoze.ui

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.akylas.enforcedoze.AppEventBus
import com.akylas.enforcedoze.DeviceHardwareSnapshot
import com.akylas.enforcedoze.DeviceProfileEngine
import com.akylas.enforcedoze.DeviceProfileUser
import com.akylas.enforcedoze.DozeTunableHandler
import com.akylas.enforcedoze.DozeTunablesCatalog
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.ForceDozeService
import com.akylas.enforcedoze.PermissionDescriptor
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.PrivilegeExecutor
import com.akylas.enforcedoze.ProfileHelper
import com.akylas.enforcedoze.ProfileKind
import com.akylas.enforcedoze.RecommendedDefaults
import com.akylas.enforcedoze.SettingsBackup
import com.akylas.enforcedoze.Utils
import com.akylas.enforcedoze.ui.theme.DarkThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.LinkedHashSet
import java.util.Locale

enum class MainTab(val title: String) {
    DASHBOARD("Home"),
    SETTINGS("Settings"),
    STATS("Battery"),
    TUNABLES("Tunables"),
}

enum class SubScreen {
    NONE,
    WHITELIST_APPS,
    BLOCK_APPS,
    BLOCK_NOTIFICATIONS,
    DEBUG_LOGS,
    TASKER_BROADCASTS,
    ABOUT,
}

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

data class DozeSessionItem(
    val startMs: Long,
    val endMs: Long,
    val drainPercent: Int,
    val maintenance: Boolean,
    val dayHeader: String,
)

data class DozeStatsSummary(
    val totalDozeMs: Long = 0L,
    val sessionCount: Int = 0,
    val drainPerHourText: String = "–",
    val sessions: List<DozeSessionItem> = emptyList(),
)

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
    val hasPrivilegedAccess: Boolean
        get() = when (settings.executionMode) {
            ExecutionMode.PORTER -> porterStatus is PorterController.Status.Ready
            ExecutionMode.ROOT -> isRootAvailable
            ExecutionMode.ADB_ONLY -> false
        }

    val canRunService: Boolean
        get() {
            val dumpOk = permissions.firstOrNull { it.id == "android.permission.DUMP" }?.isGranted == true
            val secureOk = permissions.firstOrNull { it.id == "android.permission.WRITE_SECURE_SETTINGS" }?.isGranted == true
            return hasPrivilegedAccess || (dumpOk && secureOk)
        }
}

class EnforceDozeViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)

    private val _uiState = MutableStateFlow(EnforceDozeUiState())
    val uiState: StateFlow<EnforceDozeUiState> = _uiState.asStateFlow()

    init {
        val hw = DeviceProfileEngine.captureHardware(appContext)
        val rec = DeviceProfileEngine.computeRecommendation(hw)
        _uiState.update {
            it.copy(
                hardware = hw,
                recommendation = rec,
                isDozeSupportedByOem = Utils.checkForAutoPowerModesFlag(),
            )
        }
        reloadPreferences()
        loadStats()
        loadTunables()

        viewModelScope.launch {
            PorterController.status.collect { status ->
                _uiState.update { it.copy(porterStatus = status) }
                if (status is PorterController.Status.Ready &&
                    PrivilegeExecutor.getExecutionMode(appContext) == ExecutionMode.PORTER
                ) {
                    autoGrantCorePermissionsIfNeeded()
                    refreshProfiles()
                } else {
                    refreshPermissions()
                }
            }
        }

        viewModelScope.launch {
            PrivilegeExecutor.isRootAvailable.collect { root ->
                _uiState.update { it.copy(isRootAvailable = root) }
                if (root) refreshProfiles()
                refreshPermissions()
            }
        }

        viewModelScope.launch {
            AppEventBus.events.collect { event ->
                when (event) {
                    is AppEventBus.Event.ServiceStateChanged,
                    AppEventBus.Event.ReloadSettings -> {
                        reloadPreferences()
                        refreshPermissions()
                    }
                    is AppEventBus.Event.IgnoreBatteryResult -> refreshPermissions()
                    else -> Unit
                }
            }
        }

        viewModelScope.launch {
            if (PrivilegeExecutor.getExecutionMode(appContext) == ExecutionMode.ROOT) {
                val rootOk = PrivilegeExecutor.probeRoot(appContext)
                if (rootOk) autoGrantCorePermissionsIfNeeded()
            }
            refreshPermissions()
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab, subScreen = SubScreen.NONE) }
        when (tab) {
            MainTab.STATS -> loadStats()
            MainTab.TUNABLES -> loadTunables()
            MainTab.DASHBOARD -> {
                PorterController.refreshAvailability()
                refreshPermissions()
            }
            MainTab.SETTINGS -> reloadPreferences()
        }
    }

    fun openSubScreen(screen: SubScreen) {
        _uiState.update { it.copy(subScreen = screen) }
        when (screen) {
            SubScreen.WHITELIST_APPS -> {
                loadInstalledAppsIfNeeded()
                refreshProfiles(loadPrivateSpaceApps = true)
                loadDozeWhitelist()
            }
            SubScreen.BLOCK_APPS, SubScreen.BLOCK_NOTIFICATIONS -> {
                loadInstalledAppsIfNeeded()
                refreshProfiles(loadPrivateSpaceApps = true)
            }
            SubScreen.DEBUG_LOGS -> loadDebugLogs()
            else -> Unit
        }
    }

    fun closeSubScreen() {
        val prev = _uiState.value.subScreen
        _uiState.update { it.copy(subScreen = SubScreen.NONE) }
        if (prev == SubScreen.BLOCK_APPS) {
            AppEventBus.emit(AppEventBus.Event.ReloadAppBlocklist)
        } else if (prev == SubScreen.BLOCK_NOTIFICATIONS) {
            AppEventBus.emit(AppEventBus.Event.ReloadNotificationBlocklist)
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun onResumeRefresh() {
        PorterController.refreshAvailability()
        reloadPreferences()
        refreshPermissions()
        refreshProfiles()
        loadStats()
    }

    fun refreshProfiles(loadPrivateSpaceApps: Boolean = false) {
        viewModelScope.launch {
            val profiles = ProfileHelper.detectProfiles(appContext)
            val privateSpace = profiles.firstOrNull { it.kind == ProfileKind.PRIVATE_SPACE }
            val work = profiles.firstOrNull { it.kind == ProfileKind.WORK_PROFILE }
            _uiState.update {
                it.copy(
                    privateSpaceProfile = privateSpace,
                    workProfile = work,
                )
            }
            if (loadPrivateSpaceApps && privateSpace != null && privateSpace.isUnlocked && privateSpace.shellAccessible) {
                _uiState.update { it.copy(isLoadingPrivateSpace = true) }
                val psApps = ProfileHelper.loadProfileApps(appContext, privateSpace).map { info ->
                    InstalledAppEntry(
                        packageName = info.packageName,
                        label = info.label,
                        isSystem = info.isSystem,
                        userId = info.userId,
                        profileKind = info.profileKind,
                    )
                }
                _uiState.update { it.copy(privateSpaceApps = psApps, isLoadingPrivateSpace = false) }
            } else if (privateSpace == null || !privateSpace.isUnlocked) {
                _uiState.update { it.copy(privateSpaceApps = emptyList(), isLoadingPrivateSpace = false) }
            }
        }
    }

    private fun reloadPreferences() {
        val mode = PrivilegeExecutor.getExecutionMode(appContext)
        val periods = (prefs.getStringSet("customDozePeriods", emptySet()) ?: emptySet()).sorted()
        val snap = AppSettingsSnapshot(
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
        _uiState.update {
            it.copy(
                settings = snap,
                currentDozeState = ForceDozeService.currentDozeState,
                appBlocklist = LinkedHashSet(prefs.getStringSet("dozeAppBlockList", emptySet()) ?: emptySet()),
                notificationBlocklist = LinkedHashSet(prefs.getStringSet("notificationBlockList", emptySet()) ?: emptySet()),
            )
        }
    }

    fun refreshPermissions() {
        val perms = DeviceProfileEngine.inspectPermissions(appContext)
        _uiState.update { it.copy(permissions = perms) }
    }

    fun requestPorterPermission() {
        viewModelScope.launch {
            val granted = PorterController.requestPermission()
            if (granted) {
                showMessage("Porter access granted")
                autoGrantCorePermissionsIfNeeded()
            } else {
                PorterController.refreshAvailability()
            }
        }
    }

    fun probeRootAccess() {
        viewModelScope.launch {
            val ok = PrivilegeExecutor.probeRoot(appContext)
            if (ok) {
                showMessage("Root (SU) access granted")
                autoGrantCorePermissionsIfNeeded()
            } else {
                showMessage("Root access unavailable or denied")
            }
        }
    }

    fun autoGrantCorePermissionsIfNeeded() {
        viewModelScope.launch {
            val coreMissing = DeviceProfileEngine.inspectPermissions(appContext)
                .any { it.autoSelected && it.canGrantViaShell && !it.isGranted }
            if (!coreMissing) {
                refreshPermissions()
                return@launch
            }
            grantAllViaPrivileged(silentIfOk = true)
        }
    }

    fun grantAllViaPrivileged(silentIfOk: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isGrantingPermissions = true) }
            val ok = PrivilegeExecutor.grantCorePermissions(appContext)
            _uiState.update { it.copy(isGrantingPermissions = false) }
            refreshPermissions()
            if (!silentIfOk) {
                showMessage(
                    if (ok) "Core permissions granted automatically"
                    else "Connect Porter or Root first to auto-grant shell permissions"
                )
            }
        }
    }

    fun grantSingleOptionalPermission(permissionId: String) {
        viewModelScope.launch {
            val ok = PrivilegeExecutor.grantOptionalPermission(appContext, permissionId)
            refreshPermissions()
            if (ok) showMessage("Permission granted")
        }
    }

    fun setServiceEnabled(enabled: Boolean) {
        if (enabled && !_uiState.value.canRunService) {
            showMessage("Connect Porter, Root, or grant ADB permissions before enabling EnforceDoze")
            return
        }
        prefs.edit().putBoolean("serviceEnabled", enabled).apply()
        if (enabled) {
            Utils.startForceDozeService(appContext)
            showMessage("EnforceDoze active — standby optimization enabled")
        } else {
            Utils.stopForceDozeService(appContext)
            showMessage("EnforceDoze paused")
        }
        reloadPreferences()
    }

    fun setExecutionMode(mode: ExecutionMode) {
        PrivilegeExecutor.setExecutionMode(appContext, mode)
        reloadPreferences()
        viewModelScope.launch {
            when (mode) {
                ExecutionMode.PORTER -> {
                    PorterController.refreshAvailability()
                    if (PorterController.status.value is PorterController.Status.NeedsPermission) {
                        requestPorterPermission()
                    } else if (PorterController.isReady) {
                        autoGrantCorePermissionsIfNeeded()
                    }
                }
                ExecutionMode.ROOT -> probeRootAccess()
                ExecutionMode.ADB_ONLY -> refreshPermissions()
            }
        }
        if (_uiState.value.settings.serviceEnabled) {
            Utils.stopForceDozeService(appContext)
            Utils.startForceDozeService(appContext)
        }
    }

    fun applyRecommendedDeviceDefaults() {
        val rec = DeviceProfileEngine.applyRecommendedDefaults(appContext)
        reloadPreferences()
        refreshPermissions()
        showMessage("Applied ${rec.profileTitle} defaults")
    }

    fun setBoolPref(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        if (key == "disableLogcat") {
            Utils.reloadLogcatSetting(appContext)
        }
        reloadPreferences()
        refreshPermissions()
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
    }

    fun setDozeEnterDelay(seconds: Int) {
        val clamped = seconds.coerceIn(0, 1800)
        prefs.edit().putInt("dozeEnterDelay", clamped).apply()
        reloadPreferences()
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
    }

    fun addCustomDozePeriod(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        if (startHour * 60 + startMinute == endHour * 60 + endMinute) {
            showMessage("Start and end times must be different")
            return
        }
        val entry = String.format(Locale.US, "%02d:%02d-%02d:%02d", startHour, startMinute, endHour, endMinute)
        val updated = LinkedHashSet(prefs.getStringSet("customDozePeriods", emptySet()) ?: emptySet())
        updated.add(entry)
        prefs.edit().putStringSet("customDozePeriods", updated).apply()
        Utils.scheduleNextCustomDozePeriodBoundary(appContext)
        reloadPreferences()
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
    }

    fun removeCustomDozePeriod(period: String) {
        val updated = LinkedHashSet(prefs.getStringSet("customDozePeriods", emptySet()) ?: emptySet())
        updated.remove(period)
        prefs.edit().putStringSet("customDozePeriods", updated).apply()
        Utils.scheduleNextCustomDozePeriodBoundary(appContext)
        reloadPreferences()
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
    }

    fun setDarkThemeMode(mode: DarkThemeMode) {
        prefs.edit().putString("darkThemeMode", mode.prefValue).apply()
        reloadPreferences()
    }

    fun enableDozeOnUnsupportedDevice() {
        viewModelScope.launch {
            PrivilegeExecutor.execBestEffort(
                appContext,
                "setprop persist.sys.doze_powersave true; dumpsys deviceidle disable all; dumpsys deviceidle enable all",
            )
            showMessage("Requested system Doze activation")
        }
    }

    fun resetForceDoze() {
        viewModelScope.launch {
            Utils.stopForceDozeService(appContext)
            PrivilegeExecutor.execBestEffort(
                appContext,
                "dumpsys sensorservice enable; dumpsys deviceidle force-modemanager-quickdoze false; dumpsys deviceidle unforce; dumpsys deviceidle disable all; dumpsys deviceidle enable all",
            )
            prefs.edit().clear().commit()
            DeviceProfileEngine.applyRecommendedDefaults(appContext)
            reloadPreferences()
            loadStats()
            loadTunables()
            refreshPermissions()
            showMessage("EnforceDoze reset to safe defaults for your device")
        }
    }

    fun backupSettings(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                SettingsBackup.export(appContext, uri)
            }.onSuccess {
                showMessage("Settings backup saved")
            }.onFailure { e ->
                showMessage("Backup failed: ${e.message}")
            }
        }
    }

    fun restoreSettings(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                SettingsBackup.restore(appContext, uri)
            }.onSuccess { count ->
                withContext(Dispatchers.Main) {
                    reloadPreferences()
                    loadTunables()
                    refreshPermissions()
                    AppEventBus.emit(AppEventBus.Event.ReloadSettings)
                    showMessage("Restored $count settings")
                }
            }.onFailure { e ->
                showMessage("Restore failed: ${e.message}")
            }
        }
    }

    // --- Battery Stats ---

    fun loadStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = prefs.getStringSet("dozeUsageDataAdvanced", emptySet()) ?: emptySet()
            if (raw.isEmpty()) {
                _uiState.update { it.copy(stats = DozeStatsSummary()) }
                return@launch
            }
            val sorted = raw.sortedDescending()
            val sessions = mutableListOf<DozeSessionItem>()
            var i = 0
            while (i < sorted.size - 1) {
                val exitParts = sorted[i].split(",")
                val enterParts = sorted[i + 1].split(",")
                if (exitParts.size >= 3 && enterParts.size >= 3) {
                    val isDoze = enterParts[2] == "ENTER" && exitParts[2] == "EXIT"
                    val isMaint = enterParts[2] == "ENTER_MAINTENANCE" && exitParts[2] == "EXIT_MAINTENANCE"
                    if (isDoze || isMaint) {
                        val startMs = enterParts[0].toLongOrNull() ?: 0L
                        val endMs = exitParts[0].toLongOrNull() ?: 0L
                        val enterBatt = enterParts[1].toFloatOrNull()?.toInt() ?: 0
                        val exitBatt = exitParts[1].toFloatOrNull()?.toInt() ?: 0
                        if (endMs >= startMs && startMs > 0L) {
                            sessions.add(
                                DozeSessionItem(
                                    startMs = startMs,
                                    endMs = endMs,
                                    drainPercent = (enterBatt - exitBatt).coerceAtLeast(0),
                                    maintenance = isMaint,
                                    dayHeader = formatDayHeader(startMs),
                                )
                            )
                        }
                        i += 2
                        continue
                    }
                }
                i += 1
            }

            var totalMs = 0L
            var totalDrain = 0
            var dozeCount = 0
            for (s in sessions) {
                if (!s.maintenance) {
                    totalMs += (s.endMs - s.startMs)
                    totalDrain += s.drainPercent
                    dozeCount++
                }
            }
            val hours = totalMs / 3_600_000.0
            val drainPerHr = if (hours >= 1.0 / 60.0) {
                String.format(Locale.getDefault(), "%.1f%%/hr", totalDrain / hours)
            } else {
                "–"
            }

            _uiState.update {
                it.copy(
                    stats = DozeStatsSummary(
                        totalDozeMs = totalMs,
                        sessionCount = dozeCount,
                        drainPerHourText = drainPerHr,
                        sessions = sessions,
                    )
                )
            }
        }
    }

    fun clearStats() {
        prefs.edit().remove("dozeUsageDataAdvanced").apply()
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
        _uiState.update { it.copy(stats = DozeStatsSummary()) }
        showMessage("Doze battery stats cleared")
    }

    private fun formatDayHeader(timeMs: Long): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = cal.timeInMillis
        return when {
            DateUtils.isToday(dayStart) -> "Today"
            DateUtils.isToday(dayStart + DateUtils.DAY_IN_MILLIS) -> "Yesterday"
            else -> DateUtils.formatDateTime(
                appContext,
                dayStart,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL,
            )
        }
    }

    // --- Doze Tunables ---

    fun loadTunables() {
        val values = DozeTunablesCatalog.all.associate { spec ->
            spec.key to (prefs.getString(spec.key, spec.defaultValue) ?: spec.defaultValue)
        }
        _uiState.update { it.copy(tunablesValues = values) }
    }

    fun updateTunable(key: String, newValue: String) {
        val cleaned = newValue.trim()
        if (cleaned.isEmpty()) return
        prefs.edit().putString(key, cleaned).apply()
        loadTunables()
    }

    fun resetTunablesToAndroidDefaults() {
        val editor = prefs.edit()
        for (spec in DozeTunablesCatalog.all) {
            editor.putString(spec.key, spec.defaultValue)
        }
        editor.apply()
        loadTunables()
        showMessage("Tunables reset to Android defaults")
    }

    fun buildTunableAdbCommand(): String {
        val handler = DozeTunableHandler.getInstance()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            handler.commandsList.joinToString(" && ") { "adb shell $it" }
        } else {
            "adb shell settings put global device_idle_constants ${handler.tunableString}"
        }
    }

    fun applyTunablesNow() {
        viewModelScope.launch {
            val handler = DozeTunableHandler.getInstance()
            val command = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                handler.commandsList.joinToString("; ")
            } else {
                "settings put global device_idle_constants ${handler.tunableString}"
            }
            val res = PrivilegeExecutor.execPrivileged(appContext, command)
            showMessage(
                if (res.isSuccess) "Doze tunables applied to Android"
                else "Unable to apply tunables: connect Porter or Root"
            )
        }
    }

    // --- Whitelist & Blocklists ---

    private fun loadInstalledAppsIfNeeded() {
        if (_uiState.value.installedApps.isNotEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingApps = true) }
            val pm = appContext.packageManager
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .map { info ->
                    val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                    val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    InstalledAppEntry(info.packageName, label, isSys)
                }
                .sortedWith(compareBy<InstalledAppEntry> { it.isSystem }.thenBy { it.label.lowercase() })
            _uiState.update { it.copy(installedApps = apps, isLoadingApps = false) }
        }
    }

    fun loadDozeWhitelist() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingWhitelist = true) }
            // Fix upstream #121: use `cmd deviceidle whitelist` (ColorOS 17 / Android 15–18) with fallback
            val result = PrivilegeExecutor.execBestEffort(
                appContext,
                "cmd deviceidle whitelist || dumpsys deviceidle whitelist",
            )
            val pkgs = result.stdout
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
            _uiState.update { it.copy(whitelistedPackages = pkgs, isLoadingWhitelist = false) }
        }
    }

    fun toggleDozeWhitelist(packageName: String, add: Boolean) {
        val clean = packageName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val op = if (add) "+$clean" else "-$clean"
            val res = PrivilegeExecutor.execBestEffort(
                appContext,
                "cmd deviceidle whitelist $op || dumpsys deviceidle whitelist $op",
            )
            if (res.isSuccess) {
                loadDozeWhitelist()
                showMessage(if (add) "Added $clean to Doze whitelist" else "Removed $clean from Doze whitelist")
            } else {
                val err = res.stderr.firstOrNull().orEmpty()
                showMessage(
                    if (err.isNotBlank()) "Whitelist failed: $err"
                    else "Failed to update whitelist — connect Porter/Root or grant DUMP"
                )
            }
        }
    }

    fun toggleAppBlocklist(entryKey: String) {
        val clean = entryKey.trim()
        if (clean.isEmpty()) return
        val (_, pkg) = ProfileHelper.decodeEntryKey(clean)
        val updated = LinkedHashSet(prefs.getStringSet("dozeAppBlockList", emptySet()) ?: emptySet())
        if (clean !in updated && pkg in ProfileHelper.PROTECTED_SYSTEM_PACKAGES) {
            showMessage("Blocked for safety: $pkg is a critical system package")
            return
        }
        if (!updated.remove(clean)) updated.add(clean)
        prefs.edit().putStringSet("dozeAppBlockList", updated).apply()
        _uiState.update { it.copy(appBlocklist = updated) }
        AppEventBus.emit(AppEventBus.Event.ReloadAppBlocklist)
    }

    fun toggleNotificationBlocklist(entryKey: String) {
        val clean = entryKey.trim()
        if (clean.isEmpty()) return
        val updated = LinkedHashSet(prefs.getStringSet("notificationBlockList", emptySet()) ?: emptySet())
        if (!updated.remove(clean)) updated.add(clean)
        prefs.edit().putStringSet("notificationBlockList", updated).apply()
        _uiState.update { it.copy(notificationBlocklist = updated) }
        AppEventBus.emit(AppEventBus.Event.ReloadNotificationBlocklist)
    }

    // --- Debug Logs ---

    fun loadDebugLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingLogs = true) }
            val result = PrivilegeExecutor.execBestEffort(
                appContext,
                "logcat -d -t 400 -s ForceDozeService EnforceDoze PorterController PrivilegeExecutor",
            )
            val lines = if (result.stdout.isNotEmpty()) {
                result.stdout
            } else {
                listOf("No EnforceDoze logs captured yet. Turn on EnforceDoze or connect Porter/Root to read system logs.")
            }
            _uiState.update { it.copy(logLines = lines, isLoadingLogs = false) }
        }
    }

    fun shareCurrentLogs() {
        val content = _uiState.value.logLines.joinToString("\n")
        Utils.shareTextFile(appContext, "enforcedoze_debug_log.txt", content, "Share EnforceDoze debug log")
    }
}
