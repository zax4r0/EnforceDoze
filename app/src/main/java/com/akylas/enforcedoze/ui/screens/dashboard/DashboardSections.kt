package com.akylas.enforcedoze.ui.screens.dashboard

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.PermissionDescriptor
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.Utils
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.MainTab
import com.akylas.enforcedoze.ui.SubScreen
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveActionRow
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressivePillBadge
import com.akylas.enforcedoze.ui.components.ExpressivePrimaryActionFooter
import com.akylas.enforcedoze.ui.components.ExpressiveToggleRow
import com.akylas.enforcedoze.ui.components.IconWell
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.RiskLevelPill
import com.akylas.enforcedoze.ui.components.WavyBusyProgress
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme

internal fun LazyListScope.dashboardOverviewItems(
    uiState: EnforceDozeUiState,
    active: Boolean,
    supportsQuickDoze: Boolean,
    context: Context,
    onToggleService: (Boolean) -> Unit,
    onSetBoolPref: (String, Boolean) -> Unit,
    onRequestPorterPermission: () -> Unit,
    onProbeRoot: () -> Unit,
    onSelectMode: (ExecutionMode) -> Unit,
    onApplyRecommendedDefaults: () -> Unit,
    onShowAdbHelp: () -> Unit,
) {
    item(key = "quick_toggles") {
        ConnectedGroup {
            ExpressiveToggleRow(
                title = "Quick Doze (Fingerprint Safe)",
                description = "Movement never breaks Doze without shutting off screen-off fingerprint or tap-to-wake.",
                checked = uiState.settings.useQuickDoze,
                onCheckedChange = { onSetBoolPref("useQuickDoze", it) },
                icon = Icons.Rounded.Bolt,
                enabled = supportsQuickDoze && uiState.hasPrivilegedAccess,
                shape = connectedItemShape(0, 2),
            )
            ExpressiveToggleRow(
                title = "Pause while charging",
                description = "Lets backups, syncs, and updates finish normally whenever plugged in.",
                checked = uiState.settings.disableWhenCharging,
                onCheckedChange = { onSetBoolPref("disableWhenCharging", it) },
                icon = Icons.Rounded.BatteryChargingFull,
                shape = connectedItemShape(1, 2),
            )
        }
    }

    item(key = "primary_footer") {
        ExpressivePrimaryActionFooter(
            primaryLabel = if (active) "Pause EnforceDoze" else "Start EnforceDoze",
            primaryIcon = if (active) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            onPrimaryClick = { onToggleService(!active) },
            primaryEnabled = uiState.canRunService || active,
            secondaryIcon = Icons.Rounded.AutoFixHigh,
            secondaryContentDescription = "Apply recommended device defaults",
            onSecondaryClick = onApplyRecommendedDefaults,
        )
    }

    item(key = "privilege") {
        PrivilegeStatusCard(
            uiState = uiState,
            onRequestPorterPermission = onRequestPorterPermission,
            onOpenPorter = {
                if (!PorterController.launchManagerApp(context)) {
                    Utils.openUrl(context, PorterController.PORTER_SETUP_URL)
                }
            },
            onInstallPorter = { Utils.openUrl(context, PorterController.PORTER_SETUP_URL) },
            onProbeRoot = onProbeRoot,
            onShowAdbHelp = onShowAdbHelp,
            onSwitchMode = onSelectMode,
        )
    }

    item(key = "device_profile") {
        DeviceProfileCard(uiState = uiState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceProfileCard(uiState: EnforceDozeUiState) {
    val hw = uiState.hardware ?: return
    val rec = uiState.recommendation ?: return

    ExpressiveCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconWell(
                icon = if (hw.hasFingerprintHardware) Icons.Rounded.Fingerprint else Icons.Rounded.AutoFixHigh,
                active = true,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rec.profileTitle,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${hw.displayLabel} · ${hw.androidVersionLabel}",
                    style = AppTheme.text.mono,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Text(
            text = rec.profileSummary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (uiState.privateSpaceProfile != null || uiState.workProfile != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                uiState.privateSpaceProfile?.let { ps ->
                    val stateLabel = when {
                        !ps.shellAccessible -> "RESTRICTED"
                        ps.isUnlocked -> "UNLOCKED"
                        else -> "LOCKED"
                    }
                    if (ps.isUnlocked && ps.shellAccessible) {
                        ExpressivePillBadge(
                            text = "PRIVATE SPACE · u${ps.userId} ($stateLabel)",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        RiskLevelPill(
                            level = RiskLevel.CAUTION,
                            label = "PRIVATE SPACE · u${ps.userId} ($stateLabel)",
                        )
                    }
                }
                uiState.workProfile?.let { wp ->
                    ExpressivePillBadge(
                        text = if (wp.shellAccessible) {
                            "WORK · u${wp.userId}"
                        } else {
                            "WORK · u${wp.userId} (BLOCKED)"
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val hasRiskyFingerprintConfig = hw.hasFingerprintHardware && (
            (uiState.settings.disableMotionSensors && !uiState.settings.useQuickDoze) ||
                uiState.settings.turnOffAllSensorsInDoze ||
                uiState.settings.turnOffBiometricsInDoze ||
                uiState.settings.dozeEnterDelaySeconds == 0
            )
        if (hasRiskyFingerprintConfig) {
            InlineNoteBanner(
                text = "Active settings (0s delay, sensor restriction, or biometric lockout) may stop screen-off fingerprint unlock. Tap the wand button above to restore safe defaults.",
                level = RiskLevel.HIGH_RISK,
            )
        }
    }
}

internal fun LazyListScope.dashboardAccessItems(
    uiState: EnforceDozeUiState,
    corePerms: List<PermissionDescriptor>,
    allCoreGranted: Boolean,
    onGrantAllPermissions: () -> Unit,
    onRequestSinglePermission: (String) -> Unit,
    onApplyRecommendedDefaults: () -> Unit,
    onShowAdbHelp: () -> Unit,
) {
    item(key = "permissions_card") {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap)) {
            if (uiState.isGrantingPermissions) {
                WavyBusyProgress()
            }
            ConnectedGroup {
                corePerms.forEachIndexed { index, perm ->
                    Surface(
                        onClick = { if (!perm.isGranted) onRequestSinglePermission(perm.id) },
                        shape = connectedItemShape(index, corePerms.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppSpacing.RowMinHeight)
                                .padding(
                                    horizontal = AppSpacing.RowPaddingHorizontal,
                                    vertical = AppSpacing.RowPaddingVertical,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            IconWell(
                                icon = if (perm.isGranted) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                                active = perm.isGranted,
                                activeContainerColor = AppTheme.status.successContainer,
                                activeContentColor = AppTheme.status.onSuccessContainer,
                                inactiveContainerColor = AppTheme.status.warningContainer,
                                inactiveContentColor = AppTheme.status.onWarningContainer,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                            ) {
                                Text(
                                    text = perm.title,
                                    style = MaterialTheme.typography.bodyLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = perm.humanDescription,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!perm.isGranted) {
                                ExpressivePillBadge(
                                    text = "GRANT",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (!allCoreGranted) {
        item(key = "permissions_actions") {
            ExpressivePrimaryActionFooter(
                primaryLabel = if (uiState.hasPrivilegedAccess) "Auto-Grant All" else "View ADB Commands",
                primaryIcon = if (uiState.hasPrivilegedAccess) Icons.Rounded.VerifiedUser else Icons.Rounded.Terminal,
                onPrimaryClick = {
                    if (uiState.hasPrivilegedAccess) onGrantAllPermissions()
                    else onShowAdbHelp()
                },
                secondaryIcon = Icons.Rounded.AutoFixHigh,
                secondaryContentDescription = "Apply recommended defaults",
                onSecondaryClick = onApplyRecommendedDefaults,
            )
        }
    } else {
        item(key = "permissions_ready") {
            InlineNoteBanner(
                text = "All auto-selected core permissions are granted for ${uiState.hardware?.displayLabel ?: "your device"}.",
                level = RiskLevel.SAFE,
            )
        }
    }
}

internal fun LazyListScope.dashboardToolsItems(
    uiState: EnforceDozeUiState,
    onOpenSubScreen: (SubScreen) -> Unit,
    onOpenTab: (MainTab) -> Unit,
    onEnableUnsupportedDoze: () -> Unit,
    onShowHowItWorks: () -> Unit,
) {
    item(key = "tools_group") {
        val toolCount = if (!uiState.isDozeSupportedByOem) 6 else 5
        ConnectedGroup {
            ExpressiveActionRow(
                title = "Doze Whitelist",
                description = "Keep messaging, alarms, and watch trackers reachable during Doze.",
                icon = Icons.Rounded.Checklist,
                shape = connectedItemShape(0, toolCount),
                onClick = { onOpenSubScreen(SubScreen.WHITELIST_APPS) },
            )
            ExpressiveActionRow(
                title = "Battery Stats & Sessions",
                description = "Review how long your phone stayed in Doze and drain per hour.",
                icon = Icons.Rounded.BatteryChargingFull,
                shape = connectedItemShape(1, toolCount),
                valueText = if (uiState.stats.sessionCount > 0) {
                    "${uiState.stats.sessionCount} sessions · ${uiState.stats.drainPerHourText}"
                } else null,
                onClick = { onOpenTab(MainTab.STATS) },
            )
            ExpressiveActionRow(
                title = "Doze Tunables",
                description = "Fine-tune Light and Deep Doze timers with plain-English notes.",
                icon = Icons.Rounded.Tune,
                riskLevel = RiskLevel.CAUTION,
                riskLabel = "ADVANCED",
                shape = connectedItemShape(2, toolCount),
                onClick = { onOpenTab(MainTab.TUNABLES) },
            )
            ExpressiveActionRow(
                title = "App & Notification Blocklists",
                description = "Suspend battery-hungry apps or silence pushes during Doze.",
                icon = Icons.Rounded.Block,
                riskLevel = RiskLevel.HIGH_RISK,
                shape = connectedItemShape(3, toolCount),
                valueText = "${uiState.appBlocklist.size} apps · ${uiState.notificationBlocklist.size} muted",
                onClick = { onOpenSubScreen(SubScreen.BLOCK_APPS) },
            )
            ExpressiveActionRow(
                title = "How Doze & EnforceDoze Work",
                description = "Plain-English guide to Android Doze, Quick Doze, and maintenance.",
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                shape = connectedItemShape(4, toolCount),
                onClick = onShowHowItWorks,
            )
            if (!uiState.isDozeSupportedByOem) {
                ExpressiveActionRow(
                    title = "Enable Doze on Unsupported Device",
                    description = "Activate Doze manually when your OEM disables auto power modes.",
                    icon = Icons.Rounded.Bolt,
                    shape = connectedItemShape(5, toolCount),
                    onClick = onEnableUnsupportedDoze,
                )
            }
        }
    }
}
