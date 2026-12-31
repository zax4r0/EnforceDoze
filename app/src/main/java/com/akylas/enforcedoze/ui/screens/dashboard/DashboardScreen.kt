package com.akylas.enforcedoze.ui.screens.dashboard

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BedtimeOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.ForceDozeService
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.MainTab
import com.akylas.enforcedoze.ui.SubScreen
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ExpressiveHeroWithFloatingTabs
import com.akylas.enforcedoze.ui.components.HeroSceneStyle
import com.akylas.enforcedoze.ui.theme.AppSpacing

/**
 * Primary dashboard screen with hero landscape + floating sub-view tabs
 * (`Overview`, `Access`, `Tools`).
 */
@Composable
fun DashboardScreen(
    uiState: EnforceDozeUiState,
    listState: LazyListState,
    onToggleService: (Boolean) -> Unit,
    onSetBoolPref: (String, Boolean) -> Unit,
    onRequestPorterPermission: () -> Unit,
    onProbeRoot: () -> Unit,
    onSelectMode: (ExecutionMode) -> Unit,
    onApplyRecommendedDefaults: () -> Unit,
    onGrantAllPermissions: () -> Unit,
    onRequestSinglePermission: (String) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    onOpenTab: (MainTab) -> Unit,
    onEnableUnsupportedDoze: () -> Unit,
    onCopyFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    var showHowItWorks by remember { mutableStateOf(false) }
    var showAdbSheet by remember { mutableStateOf(false) }
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }

    val corePerms = uiState.permissions.filter { it.autoSelected }
    val grantedCount = corePerms.count { it.isGranted }
    val allCoreGranted = grantedCount == corePerms.size && corePerms.isNotEmpty()
    val active = uiState.settings.serviceEnabled
    val supportsQuickDoze = Build.VERSION.SDK_INT >= ForceDozeService.QUICK_DOZE_MIN_SDK
    val delayText = "${uiState.settings.dozeEnterDelaySeconds}s"
    val modeShort = when (uiState.settings.executionMode) {
        ExecutionMode.PORTER -> "Porter"
        ExecutionMode.ROOT -> "Root"
        ExecutionMode.ADB_ONLY -> "ADB"
    }

    val heroKicker = when (selectedSection) {
        0 -> if (active) "Standby Doze active" else "Standby Doze paused"
        1 -> "Permissions ready"
        else -> "Quick tools"
    }
    val heroMetric = when (selectedSection) {
        0 -> if (active) delayText else "OFF"
        1 -> grantedCount.toString()
        else -> uiState.stats.sessionCount.toString()
    }
    val heroUnit = when (selectedSection) {
        0 -> if (active) "delay" else ""
        1 -> "of ${corePerms.size}"
        else -> "sessions"
    }
    val heroDetail = when (selectedSection) {
        0 -> "$modeShort · ${if (uiState.settings.useQuickDoze) "Quick Doze" else "Standard"}"
        1 -> if (allCoreGranted) "All core grants ready" else "Tap Grant All to finish"
        else -> "${uiState.appBlocklist.size} blocked · ${uiState.notificationBlocklist.size} muted"
    }
    val heroBadgeIcon = when (selectedSection) {
        0 -> if (active) Icons.Rounded.Bedtime else Icons.Rounded.BedtimeOff
        1 -> Icons.Rounded.Shield
        else -> Icons.Rounded.Tune
    }
    val heroBadgePolygon = when (selectedSection) {
        0 -> MaterialShapes.Cookie9Sided
        1 -> MaterialShapes.Cookie12Sided
        else -> MaterialShapes.Sunny
    }

    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = AppSpacing.ScreenTop,
                bottom = AppSpacing.ScreenBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            item(key = "hero_tabs") {
                ExpressiveHeroWithFloatingTabs(
                    kicker = heroKicker,
                    metric = heroMetric,
                    unit = heroUnit,
                    detail = heroDetail,
                    badgeIcon = heroBadgeIcon,
                    badgePolygon = heroBadgePolygon,
                    sceneStyle = HeroSceneStyle.FOCUS_NIGHT,
                    isHeroHighlighted = active || selectedSection != 0,
                    tabs = listOf("Overview", "Access", "Tools"),
                    selectedTab = selectedSection,
                    onSelectTab = { selectedSection = it },
                    badgeAnimationKey = "$selectedSection-$active",
                    modifier = Modifier.padding(bottom = AppSpacing.HeroToContent - AppSpacing.ItemGap),
                )
            }

            when (selectedSection) {
                0 -> dashboardOverviewItems(
                    uiState = uiState,
                    active = active,
                    supportsQuickDoze = supportsQuickDoze,
                    context = context,
                    onToggleService = onToggleService,
                    onSetBoolPref = onSetBoolPref,
                    onRequestPorterPermission = onRequestPorterPermission,
                    onProbeRoot = onProbeRoot,
                    onSelectMode = onSelectMode,
                    onApplyRecommendedDefaults = onApplyRecommendedDefaults,
                    onShowAdbHelp = { showAdbSheet = true },
                )

                1 -> dashboardAccessItems(
                    uiState = uiState,
                    corePerms = corePerms,
                    allCoreGranted = allCoreGranted,
                    onGrantAllPermissions = onGrantAllPermissions,
                    onRequestSinglePermission = onRequestSinglePermission,
                    onApplyRecommendedDefaults = onApplyRecommendedDefaults,
                    onShowAdbHelp = { showAdbSheet = true },
                )

                else -> dashboardToolsItems(
                    uiState = uiState,
                    onOpenSubScreen = onOpenSubScreen,
                    onOpenTab = onOpenTab,
                    onEnableUnsupportedDoze = onEnableUnsupportedDoze,
                    onShowHowItWorks = { showHowItWorks = true },
                )
            }
        }
    }

    if (showHowItWorks) {
        HowItWorksDialog(onDismiss = { showHowItWorks = false })
    }

    if (showAdbSheet) {
        AdbSetupDialog(
            context = context,
            onCopyFeedback = onCopyFeedback,
            onDismiss = { showAdbSheet = false },
        )
    }
}
