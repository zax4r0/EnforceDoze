package com.akylas.enforcedoze.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.akylas.enforcedoze.AppEventBus
import com.akylas.enforcedoze.DeviceProfileEngine
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.ForceDozeService
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.PrivilegeExecutor
import com.akylas.enforcedoze.Utils
import com.akylas.enforcedoze.ui.theme.DarkThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.LinkedHashSet

/**
 * Coordinates UI state, privileged permission workflows, service toggles, and background data
 * loaders for EnforceDoze.
 *
 * State models live in [EnforceDozeUiState], stats parsing in [EnforceDozeStatsLoader], and
 * preference/package/shell loaders in [EnforceDozeDataLoaders].
 */
class EnforceDozeViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
    private val settingsController = EnforceDozeSettingsController(appContext, prefs)

    private val _uiState = MutableStateFlow(EnforceDozeUiState())
    val uiState: StateFlow<EnforceDozeUiState> = _uiState.asStateFlow()
    private val privilegeController = EnforceDozePrivilegeController(appContext, _uiState, ::showMessage)

    init {
        val hw = DeviceProfileEngine.captureHardware(appContext)
        _uiState.update {
            it.copy(
                hardware = hw,
                recommendation = DeviceProfileEngine.computeRecommendation(hw),
                isDozeSupportedByOem = Utils.checkForAutoPowerModesFlag(),
            )
        }
        reloadPreferences()
        loadStats()
        loadTunables()
        observePlatformSignals()
    }

    private fun observePlatformSignals() {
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
            if (PrivilegeExecutor.getExecutionMode(appContext) == ExecutionMode.ROOT &&
                PrivilegeExecutor.probeRoot(appContext)
            ) {
                autoGrantCorePermissionsIfNeeded()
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
        when (prev) {
            SubScreen.BLOCK_APPS -> AppEventBus.emit(AppEventBus.Event.ReloadAppBlocklist)
            SubScreen.BLOCK_NOTIFICATIONS -> AppEventBus.emit(AppEventBus.Event.ReloadNotificationBlocklist)
            else -> Unit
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
        viewModelScope.launch { privilegeController.refreshProfiles(loadPrivateSpaceApps) }
    }

    private fun reloadPreferences() {
        _uiState.update {
            it.copy(
                settings = EnforceDozeDataLoaders.loadSettingsSnapshot(appContext, prefs),
                currentDozeState = ForceDozeService.currentDozeState,
                appBlocklist = LinkedHashSet(prefs.getStringSet("dozeAppBlockList", emptySet()) ?: emptySet()),
                notificationBlocklist = LinkedHashSet(prefs.getStringSet("notificationBlockList", emptySet()) ?: emptySet()),
            )
        }
    }

    fun refreshPermissions() = privilegeController.refreshPermissions()

    fun requestPorterPermission() {
        viewModelScope.launch { privilegeController.requestPorterPermission() }
    }

    fun probeRootAccess() {
        viewModelScope.launch { privilegeController.probeRootAccess() }
    }

    fun autoGrantCorePermissionsIfNeeded() {
        viewModelScope.launch { privilegeController.autoGrantCorePermissionsIfNeeded() }
    }

    fun grantAllViaPrivileged(silentIfOk: Boolean = false) {
        viewModelScope.launch { privilegeController.grantAllViaPrivileged(silentIfOk) }
    }

    fun grantSingleOptionalPermission(permissionId: String) {
        viewModelScope.launch { privilegeController.grantSingleOptionalPermission(permissionId) }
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
        viewModelScope.launch { privilegeController.syncModeAccess(mode) }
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
        settingsController.setBoolPref(key, value)
        reloadPreferences()
        refreshPermissions()
    }

    fun setDozeEnterDelay(seconds: Int) {
        settingsController.setDozeEnterDelay(seconds)
        reloadPreferences()
    }

    fun addCustomDozePeriod(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        settingsController.addCustomDozePeriod(startHour, startMinute, endHour, endMinute)?.let {
            showMessage(it); return
        }
        reloadPreferences()
    }

    fun removeCustomDozePeriod(period: String) {
        settingsController.removeCustomDozePeriod(period)
        reloadPreferences()
    }

    fun setDarkThemeMode(mode: DarkThemeMode) {
        settingsController.setDarkThemeMode(mode)
        reloadPreferences()
    }

    fun enableDozeOnUnsupportedDevice() {
        viewModelScope.launch {
            settingsController.enableDozeOnUnsupportedDevice()
            showMessage("Requested system Doze activation")
        }
    }

    fun resetForceDoze() {
        viewModelScope.launch {
            settingsController.resetForceDoze()
            reloadPreferences()
            loadStats()
            loadTunables()
            refreshPermissions()
            showMessage("EnforceDoze reset to safe defaults for your device")
        }
    }

    fun backupSettings(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsController.exportBackup(uri)
                .onSuccess { showMessage("Settings backup saved") }
                .onFailure { e -> showMessage("Backup failed: ${e.message}") }
        }
    }

    fun restoreSettings(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsController.restoreBackup(uri)
                .onSuccess { count ->
                    withContext(Dispatchers.Main) {
                        reloadPreferences()
                        loadTunables()
                        refreshPermissions()
                        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
                        showMessage("Restored $count settings")
                    }
                }
                .onFailure { e -> showMessage("Restore failed: ${e.message}") }
        }
    }

    fun loadStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val summary = EnforceDozeStatsLoader.loadSummary(appContext, prefs)
            _uiState.update { it.copy(stats = summary) }
        }
    }

    fun clearStats() {
        prefs.edit().remove("dozeUsageDataAdvanced").apply()
        AppEventBus.emit(AppEventBus.Event.ReloadSettings)
        _uiState.update { it.copy(stats = DozeStatsSummary()) }
        showMessage("Doze battery stats cleared")
    }

    fun loadTunables() {
        _uiState.update { it.copy(tunablesValues = EnforceDozeDataLoaders.loadTunables(prefs)) }
    }

    fun updateTunable(key: String, newValue: String) {
        val cleaned = newValue.trim()
        if (cleaned.isEmpty()) return
        prefs.edit().putString(key, cleaned).apply()
        loadTunables()
    }

    fun resetTunablesToAndroidDefaults() {
        settingsController.resetTunablesToAndroidDefaults()
        loadTunables()
        showMessage("Tunables reset to Android defaults")
    }

    fun buildTunableAdbCommand(): String = EnforceDozeDataLoaders.buildTunableAdbCommand()

    fun applyTunablesNow() {
        viewModelScope.launch {
            val res = PrivilegeExecutor.execPrivileged(appContext, EnforceDozeDataLoaders.buildTunableShellCommand())
            showMessage(
                if (res.isSuccess) "Doze tunables applied to Android"
                else "Unable to apply tunables: connect Porter or Root"
            )
        }
    }

    private fun loadInstalledAppsIfNeeded() {
        if (_uiState.value.installedApps.isNotEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingApps = true) }
            val apps = EnforceDozeDataLoaders.loadInstalledApps(appContext)
            _uiState.update { it.copy(installedApps = apps, isLoadingApps = false) }
        }
    }

    fun loadDozeWhitelist() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingWhitelist = true) }
            val pkgs = EnforceDozeDataLoaders.loadDozeWhitelist(appContext)
            _uiState.update { it.copy(whitelistedPackages = pkgs, isLoadingWhitelist = false) }
        }
    }

    fun toggleDozeWhitelist(packageName: String, add: Boolean) {
        if (packageName.trim().isEmpty()) return
        viewModelScope.launch {
            settingsController.toggleDozeWhitelist(packageName, add)
                .onSuccess { msg ->
                    loadDozeWhitelist()
                    showMessage(msg)
                }
                .onFailure { err -> showMessage(err.message ?: "Failed to update whitelist") }
        }
    }

    fun toggleAppBlocklist(entryKey: String) {
        val (updated, error) = settingsController.toggleAppBlocklist(entryKey)
        if (error != null) showMessage(error)
        if (updated != null) _uiState.update { it.copy(appBlocklist = updated) }
    }

    fun toggleNotificationBlocklist(entryKey: String) {
        settingsController.toggleNotificationBlocklist(entryKey)?.let { updated ->
            _uiState.update { it.copy(notificationBlocklist = updated) }
        }
    }

    fun loadDebugLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingLogs = true) }
            val lines = EnforceDozeDataLoaders.loadDebugLogs(appContext)
            _uiState.update { it.copy(logLines = lines, isLoadingLogs = false) }
        }
    }

    fun shareCurrentLogs() {
        val content = _uiState.value.logLines.joinToString("\n")
        Utils.shareTextFile(appContext, "enforcedoze_debug_log.txt", content, "Share EnforceDoze debug log")
    }
}
