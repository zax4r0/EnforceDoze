package com.akylas.enforcedoze.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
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
import com.akylas.enforcedoze.DeviceFamily
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.ForceDozeService
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.SubScreen
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ExpressiveHeroWithFloatingTabs
import com.akylas.enforcedoze.ui.components.HeroSceneStyle
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.DarkThemeMode

/**
 * Settings screen with hero card and 4 short floating sub-view tabs
 * (`Core`, `Radios`, `Lists`, `System`).
 */
@Composable
fun SettingsScreen(
    uiState: EnforceDozeUiState,
    listState: LazyListState,
    onSelectMode: (ExecutionMode) -> Unit,
    onApplyRecommendedDefaults: () -> Unit,
    onSetBoolPref: (String, Boolean) -> Unit,
    onSetDelay: (Int) -> Unit,
    onAddCustomPeriod: (Int, Int, Int, Int) -> Unit,
    onRemoveCustomPeriod: (String) -> Unit,
    onSetDarkTheme: (DarkThemeMode) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    onRequestPermission: (String) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onResetAll: () -> Unit,
) {
    val context = LocalContext.current
    val s = uiState.settings
    val priv = uiState.hasPrivilegedAccess
    val hasFingerprint = uiState.hardware?.hasFingerprintHardware == true
    val isPixel = uiState.recommendation?.family == DeviceFamily.GOOGLE_PIXEL
    val supportsQuickDoze = Build.VERSION.SDK_INT >= ForceDozeService.QUICK_DOZE_MIN_SDK

    var showResetConfirm by remember { mutableStateOf(false) }
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }

    val activeRadiosCount = listOf(
        s.turnOffWiFiInDoze,
        s.turnOffDataInDoze,
        s.turnOnAirplaneInDoze,
        s.turnOffBluetoothInDoze,
        s.turnOffGPSInDoze,
        s.turnOnBatterySaverInDoze,
    ).count { it }

    val highRiskActiveCount = listOf(
        hasFingerprint && s.disableMotionSensors && !s.useQuickDoze,
        s.turnOffAllSensorsInDoze,
        s.turnOffBiometricsInDoze,
        s.turnOnAirplaneInDoze,
        isPixel && s.turnOnBatterySaverInDoze,
        hasFingerprint && s.dozeEnterDelaySeconds == 0,
    ).count { it }

    val modeShort = when (s.executionMode) {
        ExecutionMode.PORTER -> "Porter"
        ExecutionMode.ROOT -> "Root"
        ExecutionMode.ADB_ONLY -> "ADB"
    }
    val deviceShort = uiState.hardware?.displayLabel
        ?.removePrefix("Google ")
        ?: "Android"

    val heroKicker = when (selectedSection) {
        0 -> "Profile safety"
        1 -> "Radios paused in Doze"
        2 -> "Managed app lists"
        else -> "Appearance & system"
    }
    val heroMetric = when (selectedSection) {
        0 -> if (highRiskActiveCount == 0) "Safe" else highRiskActiveCount.toString()
        1 -> activeRadiosCount.toString()
        2 -> (uiState.appBlocklist.size + uiState.notificationBlocklist.size).toString()
        else -> s.darkThemeMode.label.split(" ").first()
    }
    val heroUnit = when (selectedSection) {
        0 -> if (highRiskActiveCount == 0) "" else "risks"
        1 -> "of 6"
        2 -> "blocked"
        else -> ""
    }
    // Keep hero detail copy strictly short so it stays 1 line clear of the dashed curve.
    val heroDetail = when (selectedSection) {
        0 -> "$modeShort · $deviceShort"
        1 -> if (priv) "Auto-restored on wake" else "Connect Porter or Root"
        2 -> "${uiState.whitelistedPackages.size} whitelisted"
        else -> when {
            s.amoledBlack -> "AMOLED black"
            s.dynamicColor -> "Dynamic color"
            else -> "Blue seed palette"
        }
    }
    val heroIcon = when (selectedSection) {
        0 -> Icons.Rounded.AutoFixHigh
        1 -> Icons.Rounded.Radio
        2 -> Icons.Rounded.Checklist
        else -> Icons.Rounded.Settings
    }
    val heroPolygon = when (selectedSection) {
        0 -> MaterialShapes.Sunny
        1 -> MaterialShapes.Clover4Leaf
        2 -> MaterialShapes.Cookie12Sided
        else -> MaterialShapes.Cookie9Sided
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
            item(key = "settings_hero") {
                ExpressiveHeroWithFloatingTabs(
                    kicker = heroKicker,
                    metric = heroMetric,
                    unit = heroUnit,
                    detail = heroDetail,
                    badgeIcon = heroIcon,
                    badgePolygon = heroPolygon,
                    sceneStyle = HeroSceneStyle.SIGNAL_WAVES,
                    isHeroHighlighted = highRiskActiveCount == 0,
                    tabs = listOf("Core", "Radios", "Lists", "System"),
                    selectedTab = selectedSection,
                    onSelectTab = { selectedSection = it },
                    modifier = Modifier.padding(bottom = AppSpacing.HeroToContent - AppSpacing.ItemGap),
                )
            }

            when (selectedSection) {
                0 -> settingsCoreItems(
                    uiState = uiState,
                    priv = priv,
                    hasFingerprint = hasFingerprint,
                    isPixel = isPixel,
                    supportsQuickDoze = supportsQuickDoze,
                    onSelectMode = onSelectMode,
                    onApplyRecommendedDefaults = onApplyRecommendedDefaults,
                    onSetBoolPref = onSetBoolPref,
                    onRequestPermission = onRequestPermission,
                )

                1 -> settingsRadioItems(
                    context = context,
                    settings = s,
                    priv = priv,
                    hasFingerprint = hasFingerprint,
                    isPixel = isPixel,
                    onSetBoolPref = onSetBoolPref,
                    onSetDelay = onSetDelay,
                    onAddCustomPeriod = onAddCustomPeriod,
                    onRemoveCustomPeriod = onRemoveCustomPeriod,
                )

                2 -> settingsListsItems(
                    uiState = uiState,
                    priv = priv,
                    onOpenSubScreen = onOpenSubScreen,
                )

                else -> settingsSystemItems(
                    settings = s,
                    onSetDarkTheme = onSetDarkTheme,
                    onSetBoolPref = onSetBoolPref,
                    onOpenSubScreen = onOpenSubScreen,
                    onBackup = onBackup,
                    onRestore = onRestore,
                    onRequestReset = { showResetConfirm = true },
                )
            }
        }
    }

    if (showResetConfirm) {
        ResetConfirmDialog(
            onConfirm = {
                showResetConfirm = false
                onResetAll()
            },
            onDismiss = { showResetConfirm = false },
        )
    }
}
