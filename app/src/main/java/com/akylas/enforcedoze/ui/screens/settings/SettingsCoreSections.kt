package com.akylas.enforcedoze.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.ScreenSearchDesktop
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveActionRow
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressiveSectionHeader
import com.akylas.enforcedoze.ui.components.ExpressiveToggleRow
import com.akylas.enforcedoze.ui.components.RiskLegendCard
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppSpacing

/** Core settings sections: execution backend, general behavior, sensors, and smart exceptions. */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.settingsCoreItems(
    uiState: EnforceDozeUiState,
    priv: Boolean,
    hasFingerprint: Boolean,
    isPixel: Boolean,
    supportsQuickDoze: Boolean,
    onSelectMode: (ExecutionMode) -> Unit,
    onApplyRecommendedDefaults: () -> Unit,
    onSetBoolPref: (String, Boolean) -> Unit,
    onRequestPermission: (String) -> Unit,
) {
    val s = uiState.settings

    item(key = "risk_legend") {
        RiskLegendCard()
    }

    item(key = "sec_exec") {
        ExpressiveSectionHeader(
            title = "Execution Backend",
            subtitle = "Porter connects directly without legacy Shizuku.",
        )
    }
    item(key = "exec_card") {
        ExpressiveCard {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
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
                    ExecutionMode.PORTER -> "Direct Porter API permission — no root required."
                    ExecutionMode.ROOT -> "Runs commands via Magisk / KernelSU / APatch."
                    ExecutionMode.ADB_ONLY -> "Uses one-time PC ADB permissions for Doze constants."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    item(key = "sec_general") {
        ExpressiveSectionHeader(
            title = "General & Wake Behavior",
            subtitle = "When EnforceDoze activates, pauses, and restores your phone.",
        )
    }
    item(key = "group_general") {
        ConnectedGroup {
            ExpressiveActionRow(
                title = "Apply Safe Defaults",
                description = "Restore recommended settings for ${uiState.hardware?.displayLabel ?: "this device"}.",
                icon = Icons.Rounded.AutoFixHigh,
                shape = connectedItemShape(0, 7),
                onClick = onApplyRecommendedDefaults,
            )
            ExpressiveToggleRow(
                title = "Pause while charging",
                description = "Lets backups and updates finish normally while plugged in.",
                checked = s.disableWhenCharging,
                onCheckedChange = { onSetBoolPref("disableWhenCharging", it) },
                icon = Icons.Rounded.BatteryChargingFull,
                shape = connectedItemShape(1, 7),
            )
            ExpressiveToggleRow(
                title = "Ignore lockscreen auto-lock delay",
                description = "Counts toward Doze immediately on screen-off instead of waiting for lock timeout.",
                checked = s.ignoreLockscreenTimeout,
                onCheckedChange = { onSetBoolPref("ignoreLockscreenTimeout", it) },
                icon = Icons.Rounded.LockClock,
                shape = connectedItemShape(2, 7),
            )
            ExpressiveToggleRow(
                title = "Stay in Doze until unlocked",
                description = "Keeps Doze and paused radios active when glancing at the lockscreen.",
                checked = s.waitForUnlock,
                onCheckedChange = { onSetBoolPref("waitForUnlock", it) },
                icon = Icons.Rounded.LockOpen,
                riskLevel = RiskLevel.CAUTION,
                shape = connectedItemShape(3, 7),
                warningNote = if (s.waitForUnlock) {
                    "Radios stay paused until you unlock. Sensors and biometrics still restore on wake."
                } else null,
                noteLevel = RiskLevel.CAUTION,
            )
            ExpressiveToggleRow(
                title = "Show Doze stats in notification",
                description = "Displays last session length and drain inside the persistent notice.",
                checked = s.showPersistentNotif,
                onCheckedChange = { enabled ->
                    if (enabled) onRequestPermission("android.permission.POST_NOTIFICATIONS")
                    onSetBoolPref("showPersistentNotif", enabled)
                },
                icon = Icons.Rounded.NotificationsActive,
                shape = connectedItemShape(4, 7),
            )
            ExpressiveToggleRow(
                title = "Remind when paused",
                description = "Shows a one-tap notification whenever EnforceDoze is turned off.",
                checked = s.showDisabledNotification,
                onCheckedChange = { onSetBoolPref("showDisabledNotification", it) },
                icon = Icons.Rounded.NotificationsPaused,
                shape = connectedItemShape(5, 7),
            )
            ExpressiveToggleRow(
                title = "Auto-rotate & brightness fix",
                description = "Legacy wake workaround if sensor restriction froze rotation or brightness.",
                checked = s.autoRotateAndBrightnessFix,
                onCheckedChange = { enabled ->
                    if (enabled) onRequestPermission("android.permission.WRITE_SETTINGS")
                    onSetBoolPref("autoRotateAndBrightnessFix", enabled)
                },
                icon = Icons.Rounded.BrightnessAuto,
                riskLevel = RiskLevel.CAUTION,
                shape = connectedItemShape(6, 7),
                warningNote = if (s.autoRotateAndBrightnessFix && s.useQuickDoze) {
                    "Not needed while Quick Doze is enabled."
                } else null,
                noteLevel = RiskLevel.CAUTION,
            )
        }
    }

    item(key = "sec_motion") {
        ExpressiveSectionHeader(
            title = "Motion, Sensors & Biometrics",
            subtitle = "Keep movement from breaking Doze without blocking fingerprint unlock.",
        )
    }
    item(key = "group_motion") {
        ConnectedGroup {
            ExpressiveToggleRow(
                title = "Quick Doze (Android 15+)",
                description = "Movement never breaks Doze while keeping sensors and fingerprint active.",
                checked = s.useQuickDoze,
                onCheckedChange = { onSetBoolPref("useQuickDoze", it) },
                icon = Icons.Rounded.Bolt,
                enabled = supportsQuickDoze && priv,
                badge = if (!supportsQuickDoze) "ANDROID 15+" else null,
                shape = connectedItemShape(0, 4),
            )
            ExpressiveToggleRow(
                title = "Restrict motion sensors in Doze",
                description = "Runs sensorservice restrict on screen-off. Skipped when Quick Doze is on.",
                checked = s.disableMotionSensors,
                onCheckedChange = { onSetBoolPref("disableMotionSensors", it) },
                icon = Icons.Rounded.SensorsOff,
                riskLevel = if (hasFingerprint) RiskLevel.HIGH_RISK else RiskLevel.CAUTION,
                shape = connectedItemShape(1, 4),
                warningNote = if (hasFingerprint && !s.useQuickDoze) {
                    if (isPixel) {
                        "Pixel High Risk: breaks screen-off fingerprint, tap-to-wake, and brightness. Use Quick Doze."
                    } else {
                        "May stop screen-off fingerprint, tap-to-wake, and brightness until screen-on."
                    }
                } else null,
                noteLevel = RiskLevel.HIGH_RISK,
            )
            ExpressiveToggleRow(
                title = "Mute camera & mic sensors",
                description = "Toggles Sensor Privacy in Doze and restores automatically on wake.",
                checked = s.turnOffAllSensorsInDoze,
                onCheckedChange = { onSetBoolPref("turnOffAllSensorsInDoze", it) },
                icon = Icons.Rounded.SensorsOff,
                enabled = priv,
                riskLevel = RiskLevel.HIGH_RISK,
                badge = if (!priv) "PORTER / ROOT" else null,
                shape = connectedItemShape(2, 4),
                warningNote = if (s.turnOffAllSensorsInDoze) {
                    "Can interrupt voice assistants or background mic recording until screen-on."
                } else null,
                noteLevel = RiskLevel.HIGH_RISK,
            )
            ExpressiveToggleRow(
                title = "Disable biometrics screen-off",
                description = "Blocks fingerprint/face unlock while display is off until power press.",
                checked = s.turnOffBiometricsInDoze,
                onCheckedChange = { onSetBoolPref("turnOffBiometricsInDoze", it) },
                icon = Icons.Rounded.Fingerprint,
                enabled = priv,
                riskLevel = RiskLevel.HIGH_RISK,
                badge = if (!priv) "PORTER / ROOT" else null,
                shape = connectedItemShape(3, 4),
                warningNote = if (hasFingerprint) {
                    "Directly disables screen-off fingerprint unlock."
                } else null,
                noteLevel = RiskLevel.HIGH_RISK,
            )
        }
    }

    item(key = "sec_smart") {
        ExpressiveSectionHeader(
            title = "Smart Exceptions",
            subtitle = "Keep active tasks uninterrupted during standby.",
        )
    }
    item(key = "group_smart") {
        ConnectedGroup {
            ExpressiveToggleRow(
                title = "Protect active Wi-Fi hotspot",
                description = "Skips toggling Wi-Fi, data, or airplane mode while tethering.",
                checked = !s.ignoreIfHotspot,
                onCheckedChange = { protect -> onSetBoolPref("ignoreIfHotspot", !protect) },
                icon = Icons.Rounded.WifiTethering,
                shape = connectedItemShape(0, 3),
            )
            ExpressiveToggleRow(
                title = "Keep network for music playback",
                description = "Detects active media sessions so streaming audio stays connected.",
                checked = s.whitelistMusicAppNetwork,
                onCheckedChange = { enabled ->
                    if (enabled) onRequestPermission("NOTIFICATION_LISTENER")
                    onSetBoolPref("whitelistMusicAppNetwork", enabled)
                },
                icon = Icons.Rounded.MusicNote,
                shape = connectedItemShape(1, 3),
            )
            ExpressiveToggleRow(
                title = "Keep foreground app running",
                description = "Avoids suspending the currently open app when locking your phone.",
                checked = s.whitelistCurrentApp,
                onCheckedChange = { enabled ->
                    if (enabled && !priv) onRequestPermission("android.permission.PACKAGE_USAGE_STATS")
                    onSetBoolPref("whitelistCurrentApp", enabled)
                },
                icon = Icons.Rounded.ScreenSearchDesktop,
                shape = connectedItemShape(2, 3),
            )
        }
    }
}
