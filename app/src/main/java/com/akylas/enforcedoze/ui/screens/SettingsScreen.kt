package com.akylas.enforcedoze.ui.screens

import android.app.TimePickerDialog
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenSearchDesktop
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.DeviceFamily
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.ForceDozeService
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.SubScreen
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveActionRow
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressiveHeroWithFloatingTabs
import com.akylas.enforcedoze.ui.components.ExpressiveSectionHeader
import com.akylas.enforcedoze.ui.components.ExpressiveToggleRow
import com.akylas.enforcedoze.ui.components.HeroSceneStyle
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLegendCard
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.RiskLevelPill
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppTheme
import com.akylas.enforcedoze.ui.theme.DarkThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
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
    val heroDetail = when (selectedSection) {
        0 -> "${s.executionMode.label} · ${uiState.hardware?.displayLabel ?: "Android"}"
        1 -> if (priv) "Auto-restored on screen wake" else "Connect Porter or Root"
        2 -> "${uiState.whitelistedPackages.size} whitelisted · Private Space filter ready"
        else -> if (s.amoledBlack) "AMOLED true black enabled" else if (s.dynamicColor) "Material You dynamic color" else "Blue seed palette"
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero + Floating Tab Capsule (my-designs § 8.5)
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
                )
            }

            when (selectedSection) {
                // --- Tab 0: Core ---
                0 -> {
                    item(key = "risk_legend") {
                        RiskLegendCard()
                    }

                    item(key = "sec_exec") {
                        ExpressiveSectionHeader(
                            title = "Execution Backend",
                            subtitle = "Choose how EnforceDoze runs system Doze commands. Porter connects directly without legacy Shizuku.",
                        )
                    }
                    item(key = "exec_card") {
                        ExpressiveCard {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ExecutionMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = s.executionMode == mode,
                                        onClick = { onSelectMode(mode) },
                                        label = { Text(mode.label) },
                                        shape = CircleShape,
                                    )
                                }
                            }
                            Text(
                                text = when (s.executionMode) {
                                    ExecutionMode.PORTER -> "Porter connects directly via its modern API permission (works with official and custom Porter builds, no root required)."
                                    ExecutionMode.ROOT -> "Runs commands directly through your Superuser (Magisk / KernelSU / APatch) manager."
                                    ExecutionMode.ADB_ONLY -> "Uses one-time PC ADB permissions (DUMP + WRITE_SECURE_SETTINGS) to tune Android's Doze constants."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item(key = "sec_general") {
                        ExpressiveSectionHeader(
                            title = "General & Wake Behavior",
                            subtitle = "Control when EnforceDoze activates, pauses, and restores your phone.",
                        )
                    }
                    item(key = "group_general") {
                        ConnectedGroup {
                            ExpressiveActionRow(
                                title = "Apply Safe Defaults for ${uiState.hardware?.displayLabel ?: "This Device"}",
                                description = "Re-applies recommended Green settings for your phone model, Android version, and fingerprint hardware.",
                                icon = Icons.Rounded.AutoFixHigh,
                                riskLevel = RiskLevel.SAFE,
                                riskLabel = "RECOMMENDED",
                                shape = connectedItemShape(0, 7),
                                onClick = onApplyRecommendedDefaults,
                            )
                            ExpressiveToggleRow(
                                title = "Pause while charging",
                                description = "Automatically disables Doze enforcement when plugged in or wirelessly charging so backups and updates finish normally.",
                                checked = s.disableWhenCharging,
                                onCheckedChange = { onSetBoolPref("disableWhenCharging", it) },
                                icon = Icons.Rounded.BatteryChargingFull,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(1, 7),
                            )
                            ExpressiveToggleRow(
                                title = "Ignore lockscreen auto-lock delay",
                                description = "Starts counting toward Doze right when the screen turns off instead of waiting for Android's security lock timeout.",
                                checked = s.ignoreLockscreenTimeout,
                                onCheckedChange = { onSetBoolPref("ignoreLockscreenTimeout", it) },
                                icon = Icons.Rounded.LockClock,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(2, 7),
                            )
                            ExpressiveToggleRow(
                                title = "Stay in Doze until unlocked",
                                description = "Keeps Doze and disabled radios active if you only glance at the lockscreen, restoring everything once you unlock.",
                                checked = s.waitForUnlock,
                                onCheckedChange = { onSetBoolPref("waitForUnlock", it) },
                                icon = Icons.Rounded.LockOpen,
                                riskLevel = RiskLevel.CAUTION,
                                shape = connectedItemShape(3, 7),
                                warningNote = if (s.waitForUnlock) {
                                    "Notifications and radios stay paused on the lockscreen until you unlock. Sensors and biometrics still re-enable on screen wake."
                                } else null,
                                noteLevel = RiskLevel.CAUTION,
                            )
                            ExpressiveToggleRow(
                                title = "Show Doze stats in notification",
                                description = "Displays your last Doze session length and battery usage in the status bar notification instead of a minimal silent notice.",
                                checked = s.showPersistentNotif,
                                onCheckedChange = { enabled ->
                                    if (enabled) onRequestPermission("android.permission.POST_NOTIFICATIONS")
                                    onSetBoolPref("showPersistentNotif", enabled)
                                },
                                icon = Icons.Rounded.NotificationsActive,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(4, 7),
                            )
                            ExpressiveToggleRow(
                                title = "Remind when EnforceDoze is paused",
                                description = "Shows a tappable notification whenever EnforceDoze is turned off so you can re-enable it in one tap.",
                                checked = s.showDisabledNotification,
                                onCheckedChange = { onSetBoolPref("showDisabledNotification", it) },
                                icon = Icons.Rounded.NotificationsPaused,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(5, 7),
                            )
                            ExpressiveToggleRow(
                                title = "Auto-rotate & adaptive brightness fix",
                                description = "Legacy workaround that briefly toggles auto-rotate and auto-brightness on wake if motion sensor restriction froze them.",
                                checked = s.autoRotateAndBrightnessFix,
                                onCheckedChange = { enabled ->
                                    if (enabled) onRequestPermission("android.permission.WRITE_SETTINGS")
                                    onSetBoolPref("autoRotateAndBrightnessFix", enabled)
                                },
                                icon = Icons.Rounded.BrightnessAuto,
                                riskLevel = RiskLevel.CAUTION,
                                shape = connectedItemShape(6, 7),
                                warningNote = if (s.autoRotateAndBrightnessFix && s.useQuickDoze) {
                                    "Not needed while Quick Doze is enabled because sensors are never restricted."
                                } else null,
                                noteLevel = RiskLevel.CAUTION,
                            )
                        }
                    }

                    item(key = "sec_motion") {
                        ExpressiveSectionHeader(
                            title = "Motion, Sensors & Biometrics",
                            subtitle = "How EnforceDoze keeps movement from cancelling Doze while protecting screen-off fingerprint unlock.",
                        )
                    }
                    item(key = "group_motion") {
                        ConnectedGroup {
                            ExpressiveToggleRow(
                                title = "Quick Doze (Android 15+)",
                                description = "Uses Android's built-in Quick Doze mode so walking or carrying your phone never breaks Doze — without shutting off sensors, tap-to-wake, or screen-off fingerprint.",
                                checked = s.useQuickDoze,
                                onCheckedChange = { onSetBoolPref("useQuickDoze", it) },
                                icon = Icons.Rounded.Bolt,
                                enabled = supportsQuickDoze && priv,
                                riskLevel = RiskLevel.SAFE,
                                riskLabel = if (supportsQuickDoze) "SAFE · RECOMMENDED" else "ANDROID 15+",
                                shape = connectedItemShape(0, 4),
                            )
                            ExpressiveToggleRow(
                                title = "Restrict motion sensors during Doze",
                                description = "Runs 'dumpsys sensorservice restrict' on screen-off so motion can't wake Android from Doze. Automatically skipped while Quick Doze is enabled.",
                                checked = s.disableMotionSensors,
                                onCheckedChange = { onSetBoolPref("disableMotionSensors", it) },
                                icon = Icons.Rounded.SensorsOff,
                                riskLevel = if (hasFingerprint) RiskLevel.HIGH_RISK else RiskLevel.CAUTION,
                                shape = connectedItemShape(1, 4),
                                warningNote = if (hasFingerprint && !s.useQuickDoze) {
                                    if (isPixel) {
                                        "Pixel High Risk: Restricting sensorservice breaks screen-off fingerprint unlock, tap-to-wake, and adaptive brightness. Use Quick Doze instead."
                                    } else {
                                        "High Risk: May stop screen-off fingerprint unlock, tap-to-wake, and adaptive brightness until screen-on."
                                    }
                                } else null,
                                noteLevel = RiskLevel.HIGH_RISK,
                            )
                            ExpressiveToggleRow(
                                title = "Mute camera & mic sensors in Doze",
                                description = "Enables Android Sensor Privacy for camera and microphone while in Doze and restores them automatically when the screen wakes.",
                                checked = s.turnOffAllSensorsInDoze,
                                onCheckedChange = { onSetBoolPref("turnOffAllSensorsInDoze", it) },
                                icon = Icons.Rounded.SensorsOff,
                                enabled = priv,
                                riskLevel = RiskLevel.HIGH_RISK,
                                badge = if (!priv) "PORTER / ROOT" else null,
                                shape = connectedItemShape(2, 4),
                                warningNote = if (s.turnOffAllSensorsInDoze) {
                                    "High Risk: Can interrupt voice assistants, emergency call mic handoff, or background audio recording until screen-on."
                                } else null,
                                noteLevel = RiskLevel.HIGH_RISK,
                            )
                            ExpressiveToggleRow(
                                title = "Disable biometric unlock while screen off",
                                description = "Blocks fingerprint/face keyguard unlock while the display is off and re-enables it when you press the power button.",
                                checked = s.turnOffBiometricsInDoze,
                                onCheckedChange = { onSetBoolPref("turnOffBiometricsInDoze", it) },
                                icon = Icons.Rounded.Fingerprint,
                                enabled = priv,
                                riskLevel = RiskLevel.HIGH_RISK,
                                badge = if (!priv) "PORTER / ROOT" else null,
                                shape = connectedItemShape(3, 4),
                                warningNote = if (hasFingerprint) {
                                    "High Risk: Directly disables screen-off fingerprint unlock. Keep OFF if you unlock your phone from screen-off."
                                } else null,
                                noteLevel = RiskLevel.HIGH_RISK,
                            )
                        }
                    }

                    item(key = "sec_smart") {
                        ExpressiveSectionHeader(
                            title = "Smart Exceptions",
                            subtitle = "Prevent Doze radio or app limits from interrupting active tasks.",
                        )
                    }
                    item(key = "group_smart") {
                        ConnectedGroup {
                            ExpressiveToggleRow(
                                title = "Protect active Wi-Fi hotspot",
                                description = "Skips turning off Wi-Fi, mobile data, or airplane mode when your phone is tethering other devices.",
                                checked = !s.ignoreIfHotspot,
                                onCheckedChange = { protectHotspot -> onSetBoolPref("ignoreIfHotspot", !protectHotspot) },
                                icon = Icons.Rounded.WifiTethering,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(0, 3),
                            )
                            ExpressiveToggleRow(
                                title = "Keep network on while music plays",
                                description = "Detects active media playback notifications so streaming audio doesn't disconnect when your screen turns off.",
                                checked = s.whitelistMusicAppNetwork,
                                onCheckedChange = { enabled ->
                                    if (enabled) onRequestPermission("NOTIFICATION_LISTENER")
                                    onSetBoolPref("whitelistMusicAppNetwork", enabled)
                                },
                                icon = Icons.Rounded.MusicNote,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(1, 3),
                            )
                            ExpressiveToggleRow(
                                title = "Keep active foreground app running",
                                description = "If an app on your App Blocklist is currently open on screen when you lock your phone, EnforceDoze won't suspend it.",
                                checked = s.whitelistCurrentApp,
                                onCheckedChange = { enabled ->
                                    if (enabled && !priv) onRequestPermission("android.permission.PACKAGE_USAGE_STATS")
                                    onSetBoolPref("whitelistCurrentApp", enabled)
                                },
                                icon = Icons.Rounded.ScreenSearchDesktop,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(2, 3),
                            )
                        }
                    }
                }

                // --- Tab 1: Radios & Scheduling ---
                1 -> {
                    item(key = "sec_radios") {
                        ExpressiveSectionHeader(
                            title = "Radios & Power Controls",
                            subtitle = if (priv) {
                                "Optional extra standby savings. Any radio turned off in Doze is restored automatically when you wake your phone."
                            } else {
                                "Connect Porter or Root to unlock radio, Bluetooth, GPS, and Battery Saver automation."
                            },
                        )
                    }
                    if (!priv) {
                        item(key = "priv_banner") {
                            InlineNoteBanner(
                                text = "Connect Porter (recommended) or Root to enable the radio and app-suspension toggles below.",
                                level = RiskLevel.CAUTION,
                            )
                        }
                    }
                    item(key = "group_radios") {
                        ConnectedGroup {
                            ExpressiveToggleRow(
                                title = "Turn off Wi-Fi in Doze",
                                description = "Switches Wi-Fi off while dozing and turns it back on automatically when you wake your phone (if it was on before).",
                                checked = s.turnOffWiFiInDoze,
                                onCheckedChange = { onSetBoolPref("turnOffWiFiInDoze", it) },
                                icon = Icons.Rounded.WifiOff,
                                enabled = priv,
                                riskLevel = RiskLevel.CAUTION,
                                shape = connectedItemShape(0, 6),
                                warningNote = if (s.turnOffWiFiInDoze) {
                                    "Caution: Wi-Fi-only notifications (chat/email) wait for maintenance windows or screen wake."
                                } else null,
                                noteLevel = RiskLevel.CAUTION,
                            )
                            ExpressiveToggleRow(
                                title = "Turn off mobile data in Doze",
                                description = "Disables cellular data while dozing to stop background polling, then re-enables it automatically on wake.",
                                checked = s.turnOffDataInDoze,
                                onCheckedChange = { onSetBoolPref("turnOffDataInDoze", it) },
                                icon = Icons.Rounded.SignalCellularOff,
                                enabled = priv,
                                riskLevel = RiskLevel.CAUTION,
                                shape = connectedItemShape(1, 6),
                                warningNote = if (s.turnOffDataInDoze) {
                                    "Caution: Mobile data messages pause during Doze; voice calls and SMS still arrive."
                                } else null,
                                noteLevel = RiskLevel.CAUTION,
                            )
                            ExpressiveToggleRow(
                                title = "Turn on Airplane mode in Doze",
                                description = "Cuts all cellular/wireless radios during Doze for extreme overnight battery savings. You will miss calls and SMS until wake.",
                                checked = s.turnOnAirplaneInDoze,
                                onCheckedChange = { onSetBoolPref("turnOnAirplaneInDoze", it) },
                                icon = Icons.Rounded.AirplanemodeActive,
                                enabled = priv,
                                riskLevel = RiskLevel.HIGH_RISK,
                                shape = connectedItemShape(2, 6),
                                warningNote = "High Risk: Incoming phone calls, SMS, and emergency alerts cannot reach you while the screen is off.",
                                noteLevel = RiskLevel.HIGH_RISK,
                            )
                            ExpressiveToggleRow(
                                title = "Turn off Bluetooth in Doze",
                                description = "Turns off Bluetooth while dozing and restores it on wake. Keep OFF if you wear a smartwatch or listen on Bluetooth earbuds.",
                                checked = s.turnOffBluetoothInDoze,
                                onCheckedChange = { onSetBoolPref("turnOffBluetoothInDoze", it) },
                                icon = Icons.Rounded.BluetoothDisabled,
                                enabled = priv,
                                riskLevel = RiskLevel.CAUTION,
                                shape = connectedItemShape(3, 6),
                                warningNote = if (s.turnOffBluetoothInDoze) {
                                    "Caution: Disconnects smartwatches, fitness trackers, and wireless earbuds when screen turns off."
                                } else null,
                                noteLevel = RiskLevel.CAUTION,
                            )
                            ExpressiveToggleRow(
                                title = "Turn off Location / GPS in Doze",
                                description = "Disables system location services while dozing and re-enables them when you wake your device.",
                                checked = s.turnOffGPSInDoze,
                                onCheckedChange = { onSetBoolPref("turnOffGPSInDoze", it) },
                                icon = Icons.Rounded.LocationOff,
                                enabled = priv,
                                riskLevel = RiskLevel.CAUTION,
                                shape = connectedItemShape(4, 6),
                                warningNote = if (s.turnOffGPSInDoze) {
                                    "Caution: Pauses Find My Device, geofences, and background navigation while screen is off."
                                } else null,
                                noteLevel = RiskLevel.CAUTION,
                            )
                            ExpressiveToggleRow(
                                title = "Turn on Android Battery Saver in Doze",
                                description = "Activates Android's built-in Battery Saver while screen-off and restores your normal mode on wake.",
                                checked = s.turnOnBatterySaverInDoze,
                                onCheckedChange = { onSetBoolPref("turnOnBatterySaverInDoze", it) },
                                icon = Icons.Rounded.BatterySaver,
                                enabled = priv,
                                riskLevel = if (isPixel) RiskLevel.HIGH_RISK else RiskLevel.CAUTION,
                                shape = connectedItemShape(5, 6),
                                warningNote = if (isPixel) {
                                    "Pixel warning: Battery Saver turns off Always-On Display (AOD) and can reduce screen-off fingerprint responsiveness."
                                } else null,
                                noteLevel = if (isPixel) RiskLevel.HIGH_RISK else RiskLevel.CAUTION,
                            )
                        }
                    }

                    item(key = "sec_sched") {
                        ExpressiveSectionHeader(
                            title = "Scheduling & Delay",
                            subtitle = "Control how soon Doze starts after screen-off and optionally restrict EnforceDoze to specific hours.",
                        )
                    }
                    item(key = "sched_delay") {
                        val delaySec = s.dozeEnterDelaySeconds
                        val delayHuman = when {
                            delaySec == 0 -> "Immediate (0s)"
                            delaySec < 60 -> "$delaySec seconds"
                            delaySec % 60 == 0 -> "${delaySec / 60} min"
                            else -> "${delaySec / 60}m ${delaySec % 60}s"
                        }
                        val delayRisk = when {
                            delaySec == 0 && hasFingerprint -> RiskLevel.HIGH_RISK
                            delaySec >= 300 -> RiskLevel.CAUTION
                            else -> RiskLevel.SAFE
                        }
                        ExpressiveCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text("Doze enter delay", style = MaterialTheme.typography.bodyLargeEmphasized)
                                    RiskLevelPill(
                                        level = delayRisk,
                                        label = when (delayRisk) {
                                            RiskLevel.SAFE -> "SAFE DELAY"
                                            RiskLevel.CAUTION -> "LONG DELAY"
                                            RiskLevel.HIGH_RISK -> "FINGERPRINT RISK"
                                        },
                                    )
                                    Text(
                                        text = "Wait time after screen turns off before activating Doze. A 15–30s delay lets Pixel AOD and screen-off fingerprint settle cleanly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(delayHuman, style = AppTheme.text.metric, color = MaterialTheme.colorScheme.primary)
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val presets = listOf(
                                    0 to "0s",
                                    15 to "15s",
                                    30 to if (isPixel) "30s (Pixel)" else "30s",
                                    60 to "1 min",
                                    120 to "2 min",
                                    300 to "5 min",
                                )
                                presets.forEach { (sec, label) ->
                                    FilterChip(
                                        selected = delaySec == sec,
                                        onClick = { onSetDelay(sec) },
                                        label = { Text(label) },
                                        shape = CircleShape,
                                    )
                                }
                            }

                            Slider(
                                value = delaySec.toFloat(),
                                onValueChange = { onSetDelay((it / 15f).roundToInt() * 15) },
                                valueRange = 0f..1800f,
                            )

                            if (delaySec == 0 && hasFingerprint) {
                                InlineNoteBanner(
                                    text = "High Risk: 0s delay enters Deep Doze the instant your screen turns off and can break Pixel screen-off fingerprint unlock. Use 15–30s.",
                                    level = RiskLevel.HIGH_RISK,
                                )
                            } else if (delaySec >= 300) {
                                InlineNoteBanner(
                                    text = "Caution: Delays of 5+ minutes reduce standby battery savings during short screen-off intervals.",
                                    level = RiskLevel.CAUTION,
                                )
                            }
                        }
                    }

                    item(key = "sched_periods") {
                        ExpressiveCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Custom active periods", style = MaterialTheme.typography.bodyLargeEmphasized)
                                    Text(
                                        text = if (s.customDozePeriods.isEmpty()) {
                                            "No schedule set — EnforceDoze runs whenever your screen is off. Add a window (e.g. 23:00–07:00) for night-only mode."
                                        } else {
                                            "EnforceDoze automatically activates only during the time windows below."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        TimePickerDialog(context, { _, sh, sm ->
                                            TimePickerDialog(context, { _, eh, em ->
                                                onAddCustomPeriod(sh, sm, eh, em)
                                            }, 7, 0, true).apply {
                                                setTitle("End time")
                                                show()
                                            }
                                        }, 23, 0, true).apply {
                                            setTitle("Start time")
                                            show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add period")
                                }
                            }

                            if (s.customDozePeriods.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    s.customDozePeriods.forEach { period ->
                                        InputChip(
                                            selected = true,
                                            onClick = { onRemoveCustomPeriod(period) },
                                            label = { Text(period, style = AppTheme.text.mono) },
                                            trailingIcon = {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                            },
                                            shape = CircleShape,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // --- Tab 2: Lists ---
                2 -> {
                    item(key = "sec_lists") {
                        ExpressiveSectionHeader(
                            title = "App Whitelist & Blocklists",
                            subtitle = "Choose which apps are exempt from Doze and which should be paused during standby. Private Space is filtered cleanly inside each list.",
                        )
                    }
                    item(key = "group_lists") {
                        ConnectedGroup {
                            ExpressiveActionRow(
                                title = "Doze Whitelist",
                                description = "Apps exempted from Doze network and wakelock restrictions (ideal for alarms, chat apps, and wearables).",
                                icon = Icons.Rounded.Checklist,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(0, 3),
                                valueText = "${uiState.whitelistedPackages.size} apps exempted",
                                onClick = { onOpenSubScreen(SubScreen.WHITELIST_APPS) },
                            )
                            ExpressiveActionRow(
                                title = "Doze Notification Blocklist",
                                description = "Silences high-priority push notifications from selected apps while dozing (Porter or Root).",
                                icon = Icons.Rounded.NotificationsOff,
                                enabled = priv,
                                riskLevel = RiskLevel.CAUTION,
                                shape = connectedItemShape(1, 3),
                                valueText = "${uiState.notificationBlocklist.size} apps selected",
                                onClick = { onOpenSubScreen(SubScreen.BLOCK_NOTIFICATIONS) },
                            )
                            ExpressiveActionRow(
                                title = "Doze App Blocklist",
                                description = "Temporarily suspends selected apps and their background services during Doze. Never add SystemUI or biometrics.",
                                icon = Icons.Rounded.AppBlocking,
                                enabled = priv,
                                riskLevel = RiskLevel.HIGH_RISK,
                                shape = connectedItemShape(2, 3),
                                valueText = "${uiState.appBlocklist.size} apps selected",
                                onClick = { onOpenSubScreen(SubScreen.BLOCK_APPS) },
                            )
                        }
                    }
                    if (uiState.privateSpaceProfile != null) {
                        val ps = uiState.privateSpaceProfile
                        item(key = "ps_list_note") {
                            InlineNoteBanner(
                                text = "Pixel Private Space (u${ps.userId}) detected (${if (ps.isUnlocked) "unlocked" else "locked"}). Its apps stay hidden from Doze lists unless you turn on the Private Space filter chip inside a list.",
                                level = if (ps.isUnlocked && ps.shellAccessible) RiskLevel.SAFE else RiskLevel.CAUTION,
                            )
                        }
                    }
                }

                // --- Tab 3: System (Appearance, Backup, Diagnostics, Info) ---
                else -> {
                    item(key = "sec_theme") {
                        ExpressiveSectionHeader(
                            title = "Appearance",
                            subtitle = "Material 3 Expressive theming with dynamic wallpaper colors and pure black OLED mode.",
                        )
                    }
                    item(key = "theme_mode") {
                        ExpressiveCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Theme", style = MaterialTheme.typography.bodyLargeEmphasized)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DarkThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = s.darkThemeMode == mode,
                                        onClick = { onSetDarkTheme(mode) },
                                        label = { Text(mode.label) },
                                        shape = CircleShape,
                                    )
                                }
                            }
                        }
                    }
                    item(key = "group_theme_toggles") {
                        val hasDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        val count = if (hasDynamic) 2 else 1
                        ConnectedGroup {
                            if (hasDynamic) {
                                ExpressiveToggleRow(
                                    title = "Dynamic Material You colors",
                                    description = "Adapts surfaces and accent colors to your wallpaper while keeping Green/Yellow/Red warning colors fixed.",
                                    checked = s.dynamicColor,
                                    onCheckedChange = { onSetBoolPref("dynamicColor", it) },
                                    icon = Icons.Rounded.Palette,
                                    riskLevel = RiskLevel.SAFE,
                                    shape = connectedItemShape(0, count),
                                )
                            }
                            ExpressiveToggleRow(
                                title = "AMOLED pure black dark theme",
                                description = "Uses true #000000 backgrounds in dark mode for maximum OLED contrast and battery savings.",
                                checked = s.amoledBlack,
                                onCheckedChange = { onSetBoolPref("amoledBlack", it) },
                                icon = Icons.Rounded.Contrast,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(if (hasDynamic) 1 else 0, count),
                            )
                        }
                    }

                    item(key = "sec_adv") {
                        ExpressiveSectionHeader(
                            title = "Backup, Diagnostics & Info",
                            subtitle = "Export settings, inspect logs, automate via Tasker, or reset everything cleanly.",
                        )
                    }
                    item(key = "group_adv") {
                        ConnectedGroup {
                            ExpressiveActionRow(
                                title = "Backup settings to JSON",
                                description = "Save all your Doze preferences, custom schedules, tunables, and blocklists to a portable file.",
                                icon = Icons.Rounded.Backup,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(0, 8),
                                onClick = onBackup,
                            )
                            ExpressiveActionRow(
                                title = "Restore settings from JSON",
                                description = "Import settings and blocklists from a previously exported EnforceDoze backup file.",
                                icon = Icons.Rounded.Restore,
                                riskLevel = RiskLevel.CAUTION,
                                riskLabel = "OVERWRITES",
                                shape = connectedItemShape(1, 8),
                                onClick = onRestore,
                            )
                            ExpressiveToggleRow(
                                title = "Disable battery stats recording",
                                description = "Stops recording Doze enter/exit timestamps and battery percentages locally.",
                                checked = s.disableStats,
                                onCheckedChange = { onSetBoolPref("disableStats", it) },
                                icon = Icons.Rounded.QueryStats,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(2, 8),
                            )
                            ExpressiveToggleRow(
                                title = "Disable debug logcat output",
                                description = "Silences EnforceDoze diagnostic messages written to Android's system log.",
                                checked = s.disableLogcat,
                                onCheckedChange = { onSetBoolPref("disableLogcat", it) },
                                icon = Icons.Rounded.BugReport,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(3, 8),
                            )
                            ExpressiveActionRow(
                                title = "Debug Logs",
                                description = "View recent EnforceDoze activity logs and share them safely using Android's FileProvider.",
                                icon = Icons.Rounded.Terminal,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(4, 8),
                                onClick = { onOpenSubScreen(SubScreen.DEBUG_LOGS) },
                            )
                            ExpressiveActionRow(
                                title = "Tasker & Automation Broadcasts",
                                description = "Intent actions you can call from Tasker, MacroDroid, or ADB to toggle Doze and settings.",
                                icon = Icons.Rounded.Bolt,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(5, 8),
                                onClick = { onOpenSubScreen(SubScreen.TASKER_BROADCASTS) },
                            )
                            ExpressiveActionRow(
                                title = "Reset EnforceDoze",
                                description = "Stops the service, re-enables all sensors and system Doze, and restores your device's safe defaults.",
                                icon = Icons.Rounded.DeleteForever,
                                riskLevel = RiskLevel.HIGH_RISK,
                                riskLabel = "RESET ALL",
                                shape = connectedItemShape(6, 8),
                                onClick = { showResetConfirm = true },
                            )
                            ExpressiveActionRow(
                                title = "About EnforceDoze",
                                description = "App version, Porter SDK credits, Android 18 compliance info, and open-source licenses.",
                                icon = Icons.Rounded.Info,
                                shape = connectedItemShape(7, 8),
                                onClick = { onOpenSubScreen(SubScreen.ABOUT) },
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Reset EnforceDoze?", style = MaterialTheme.typography.titleLargeEmphasized) },
            text = {
                Text(
                    "This stops the background service, re-enables all sensors, resets Android's Doze state cleanly, clears saved stats, and re-applies recommended defaults for your device."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetAll()
                    },
                    shape = CircleShape,
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }, shape = CircleShape) {
                    Text("Cancel")
                }
            },
        )
    }
}
