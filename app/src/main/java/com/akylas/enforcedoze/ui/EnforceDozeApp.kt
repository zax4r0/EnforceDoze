package com.akylas.enforcedoze.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.akylas.enforcedoze.SettingsBackup
import com.akylas.enforcedoze.ui.components.ExpressivePillBadge
import com.akylas.enforcedoze.ui.screens.AboutScreen
import com.akylas.enforcedoze.ui.screens.AppListKind
import com.akylas.enforcedoze.ui.screens.AppListManagementScreen
import com.akylas.enforcedoze.ui.screens.DebugLogsScreen
import com.akylas.enforcedoze.ui.screens.DozeStatsScreen
import com.akylas.enforcedoze.ui.screens.DozeTunablesScreen
import com.akylas.enforcedoze.ui.screens.TaskerBroadcastsScreen
import com.akylas.enforcedoze.ui.screens.dashboard.DashboardScreen
import com.akylas.enforcedoze.ui.screens.settings.SettingsScreen
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion
import com.akylas.enforcedoze.ui.theme.expressiveSharedAxisTransition

/** Root adaptive navigation shell hosting top bar, nav bar/rail, and animated screen content. */
@Composable
fun EnforceDozeApp(viewModel: EnforceDozeViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val useNavRail = LocalConfiguration.current.screenWidthDp >= AppSpacing.TwoPaneBreakpoint.value.toInt()

    // Hoisted scroll states preserve position across tab switches and sub-screens.
    val dashboardListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()
    val statsListState = rememberLazyListState()
    val tunablesListState = rememberLazyListState()

    val runtimePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(SettingsBackup.MIME_TYPE)
    ) { uri ->
        if (uri != null) viewModel.backupSettings(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.restoreSettings(uri)
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    BackHandler(enabled = uiState.subScreen != SubScreen.NONE || uiState.activeTab != MainTab.DASHBOARD) {
        if (uiState.subScreen != SubScreen.NONE) {
            viewModel.closeSubScreen()
        } else {
            viewModel.selectTab(MainTab.DASHBOARD)
        }
    }

    val requestSystemPermission: (String) -> Unit = { permId ->
        dispatchPermissionRequest(
            context = context,
            permId = permId,
            runtimePermLauncher = runtimePermLauncher,
            onGrantPrivileged = { viewModel.grantSingleOptionalPermission(it) },
        )
    }

    val isSubScreen = uiState.subScreen != SubScreen.NONE

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                navigationIcon = {
                    if (isSubScreen) {
                        IconButton(onClick = { viewModel.closeSubScreen() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = {
                    Text(
                        text = resolveAppBarTitle(uiState.activeTab, uiState.subScreen),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    // At most one compact borderless status pill in TopAppBar (android.md § 8.1).
                    if (!isSubScreen) {
                        val isActive = uiState.settings.serviceEnabled
                        ExpressivePillBadge(
                            text = when {
                                isActive -> "ACTIVE"
                                uiState.canRunService -> "PAUSED"
                                else -> "SETUP"
                            },
                            containerColor = when {
                                isActive -> AppTheme.status.successContainer
                                uiState.canRunService -> MaterialTheme.colorScheme.surfaceContainerHigh
                                else -> AppTheme.status.warningContainer
                            },
                            contentColor = when {
                                isActive -> AppTheme.status.onSuccessContainer
                                uiState.canRunService -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> AppTheme.status.onWarningContainer
                            },
                            modifier = Modifier.padding(end = AppSpacing.ScreenHorizontal),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (!isSubScreen && !useNavRail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = uiState.activeTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(tabIcon(tab), contentDescription = tab.title) },
                            label = {
                                Text(
                                    text = tab.title,
                                    style = if (uiState.activeTab == tab) {
                                        MaterialTheme.typography.labelMediumEmphasized
                                    } else {
                                        MaterialTheme.typography.labelMedium
                                    },
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (!isSubScreen && useNavRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    MainTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = uiState.activeTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(tabIcon(tab), contentDescription = tab.title) },
                            label = {
                                Text(
                                    text = tab.title,
                                    style = if (uiState.activeTab == tab) {
                                        MaterialTheme.typography.labelMediumEmphasized
                                    } else {
                                        MaterialTheme.typography.labelMedium
                                    },
                                )
                            },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(
                    targetState = Pair(uiState.subScreen, uiState.activeTab),
                    transitionSpec = {
                        val forward = when {
                            targetState.first != SubScreen.NONE && initialState.first == SubScreen.NONE -> true
                            targetState.first == SubScreen.NONE && initialState.first != SubScreen.NONE -> false
                            else -> targetState.second.ordinal >= initialState.second.ordinal
                        }
                        expressiveSharedAxisTransition(
                            forward = forward,
                            reducedMotion = reducedMotion,
                            rtl = isRtl,
                        )
                    },
                    label = "edMainContent",
                ) { (subScreen, tab) ->
                    when (subScreen) {
                        SubScreen.WHITELIST_APPS -> AppListManagementScreen(
                            kind = AppListKind.WHITELIST,
                            uiState = uiState,
                            onToggleEntry = { app, currentlySelected ->
                                viewModel.toggleDozeWhitelist(app.packageName, add = !currentlySelected)
                            },
                            onAddManualPackage = { pkg -> viewModel.toggleDozeWhitelist(pkg, add = true) },
                            onRefresh = {
                                viewModel.loadDozeWhitelist()
                                viewModel.refreshProfiles(loadPrivateSpaceApps = true)
                            },
                        )

                        SubScreen.BLOCK_APPS -> AppListManagementScreen(
                            kind = AppListKind.APP_BLOCKLIST,
                            uiState = uiState,
                            onToggleEntry = { app, _ -> viewModel.toggleAppBlocklist(app.storageKey) },
                            onAddManualPackage = { pkg -> viewModel.toggleAppBlocklist(pkg) },
                            onRefresh = { viewModel.refreshProfiles(loadPrivateSpaceApps = true) },
                        )

                        SubScreen.BLOCK_NOTIFICATIONS -> AppListManagementScreen(
                            kind = AppListKind.NOTIFICATION_BLOCKLIST,
                            uiState = uiState,
                            onToggleEntry = { app, _ -> viewModel.toggleNotificationBlocklist(app.storageKey) },
                            onAddManualPackage = { pkg -> viewModel.toggleNotificationBlocklist(pkg) },
                            onRefresh = { viewModel.refreshProfiles(loadPrivateSpaceApps = true) },
                        )

                        SubScreen.DEBUG_LOGS -> DebugLogsScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.loadDebugLogs() },
                            onShare = { viewModel.shareCurrentLogs() },
                        )

                        SubScreen.TASKER_BROADCASTS -> TaskerBroadcastsScreen(
                            onCopied = { viewModel.showMessage(it) },
                        )

                        SubScreen.ABOUT -> AboutScreen()

                        SubScreen.NONE -> when (tab) {
                            MainTab.DASHBOARD -> DashboardScreen(
                                uiState = uiState,
                                listState = dashboardListState,
                                onToggleService = { viewModel.setServiceEnabled(it) },
                                onSetBoolPref = { k, v -> viewModel.setBoolPref(k, v) },
                                onRequestPorterPermission = { viewModel.requestPorterPermission() },
                                onProbeRoot = { viewModel.probeRootAccess() },
                                onSelectMode = { viewModel.setExecutionMode(it) },
                                onApplyRecommendedDefaults = { viewModel.applyRecommendedDeviceDefaults() },
                                onGrantAllPermissions = { viewModel.grantAllViaPrivileged() },
                                onRequestSinglePermission = requestSystemPermission,
                                onOpenSubScreen = { viewModel.openSubScreen(it) },
                                onOpenTab = { viewModel.selectTab(it) },
                                onEnableUnsupportedDoze = { viewModel.enableDozeOnUnsupportedDevice() },
                                onCopyFeedback = { viewModel.showMessage(it) },
                            )

                            MainTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                listState = settingsListState,
                                onSelectMode = { viewModel.setExecutionMode(it) },
                                onApplyRecommendedDefaults = { viewModel.applyRecommendedDeviceDefaults() },
                                onSetBoolPref = { k, v -> viewModel.setBoolPref(k, v) },
                                onSetDelay = { viewModel.setDozeEnterDelay(it) },
                                onAddCustomPeriod = { sh, sm, eh, em -> viewModel.addCustomDozePeriod(sh, sm, eh, em) },
                                onRemoveCustomPeriod = { viewModel.removeCustomDozePeriod(it) },
                                onSetDarkTheme = { viewModel.setDarkThemeMode(it) },
                                onOpenSubScreen = { viewModel.openSubScreen(it) },
                                onRequestPermission = requestSystemPermission,
                                onBackup = { backupLauncher.launch(SettingsBackup.DEFAULT_FILE_NAME) },
                                onRestore = {
                                    restoreLauncher.launch(
                                        arrayOf(SettingsBackup.MIME_TYPE, "text/plain", "application/octet-stream")
                                    )
                                },
                                onResetAll = { viewModel.resetForceDoze() },
                            )

                            MainTab.STATS -> DozeStatsScreen(
                                uiState = uiState,
                                listState = statsListState,
                                onClearStats = { viewModel.clearStats() },
                            )

                            MainTab.TUNABLES -> DozeTunablesScreen(
                                uiState = uiState,
                                listState = tunablesListState,
                                onUpdateTunable = { k, v -> viewModel.updateTunable(k, v) },
                                onApplyTunables = { viewModel.applyTunablesNow() },
                                onResetDefaults = { viewModel.resetTunablesToAndroidDefaults() },
                                buildAdbCommand = { viewModel.buildTunableAdbCommand() },
                                onCopied = { viewModel.showMessage(it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: MainTab) = when (tab) {
    MainTab.DASHBOARD -> Icons.Rounded.Home
    MainTab.SETTINGS -> Icons.Rounded.Settings
    MainTab.STATS -> Icons.Rounded.BatteryChargingFull
    MainTab.TUNABLES -> Icons.Rounded.Tune
}
