package com.akylas.enforcedoze.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BedtimeOff
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.ForceDozeService
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.Utils
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.MainTab
import com.akylas.enforcedoze.ui.SubScreen
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveActionRow
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressiveHeroWithFloatingTabs
import com.akylas.enforcedoze.ui.components.ExpressiveIconBadge
import com.akylas.enforcedoze.ui.components.ExpressivePillBadge
import com.akylas.enforcedoze.ui.components.ExpressivePrimaryActionFooter
import com.akylas.enforcedoze.ui.components.ExpressiveStatus
import com.akylas.enforcedoze.ui.components.ExpressiveToggleRow
import com.akylas.enforcedoze.ui.components.HeroSceneStyle
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.RiskLevelPill
import com.akylas.enforcedoze.ui.components.StatusShape
import com.akylas.enforcedoze.ui.components.WavyBusyProgress
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppTheme

@OptIn(ExperimentalLayoutApi::class)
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
    val delaySec = uiState.settings.dozeEnterDelaySeconds
    val delayText = if (delaySec == 0) "0s" else "${delaySec}s"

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
    val modeShort = when (uiState.settings.executionMode) {
        ExecutionMode.PORTER -> "Porter"
        ExecutionMode.ROOT -> "Root"
        ExecutionMode.ADB_ONLY -> "ADB"
    }
    val heroDetail = when (selectedSection) {
        0 -> "$modeShort · ${if (uiState.settings.useQuickDoze) "Quick Doze" else "Standard Doze"}"
        1 -> if (allCoreGranted) "All auto-selected grants ready" else "Tap Grant All to complete setup"
        else -> "${uiState.appBlocklist.size} blocked · ${uiState.notificationBlocklist.size} silenced"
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Expressive Hero Card + Floating Tab Capsule (my-designs § 8.5 & § 8.7)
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
                )
            }

            when (selectedSection) {
                // --- Tab 0: Overview ---
                0 -> {
                    // Quick expressive toggle pair (connected surface with 3dp gap)
                    item(key = "quick_toggles") {
                        ConnectedGroup {
                            ExpressiveToggleRow(
                                title = "Quick Doze (Fingerprint Safe)",
                                description = "Movement never breaks Doze without shutting off Pixel screen-off fingerprint or tap-to-wake.",
                                checked = uiState.settings.useQuickDoze,
                                onCheckedChange = { onSetBoolPref("useQuickDoze", it) },
                                icon = Icons.Rounded.Bolt,
                                enabled = supportsQuickDoze && uiState.hasPrivilegedAccess,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(0, 2),
                            )
                            ExpressiveToggleRow(
                                title = "Pause while charging",
                                description = "Lets backups, syncs, and updates finish normally whenever plugged in or on a wireless charger.",
                                checked = uiState.settings.disableWhenCharging,
                                onCheckedChange = { onSetBoolPref("disableWhenCharging", it) },
                                icon = Icons.Rounded.BatteryChargingFull,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(1, 2),
                            )
                        }
                    }

                    // Primary 56dp pill action + 56dp rounded-square safe-defaults button (my-designs § 8.6)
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

                    // Direct Porter / Privilege Backend Card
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
                            onShowAdbHelp = { showAdbSheet = true },
                            onSwitchMode = onSelectMode,
                        )
                    }

                    // Device Profile & Pixel Screen-Off Fingerprint Protection Card
                    item(key = "device_profile") {
                        val hw = uiState.hardware
                        val rec = uiState.recommendation
                        if (hw != null && rec != null) {
                            ExpressiveCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ExpressiveIconBadge(
                                        icon = if (hw.hasFingerprintHardware) Icons.Rounded.Fingerprint else Icons.Rounded.AutoFixHigh,
                                        isActive = true,
                                        activePolygon = MaterialShapes.Sunny,
                                        size = 44.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rec.profileTitle,
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${hw.displayLabel} · ${hw.androidVersionLabel}",
                                            style = AppTheme.text.mono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                Text(
                                    text = rec.profileSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                // Detected Android Profiles (Private Space / Work Profile)
                                if (uiState.privateSpaceProfile != null || uiState.workProfile != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        uiState.privateSpaceProfile?.let { ps ->
                                            RiskLevelPill(
                                                level = if (ps.isUnlocked && ps.shellAccessible) RiskLevel.SAFE else RiskLevel.CAUTION,
                                                label = when {
                                                    !ps.shellAccessible -> "PRIVATE SPACE · u${ps.userId} (RESTRICTED)"
                                                    ps.isUnlocked -> "PRIVATE SPACE · u${ps.userId} (UNLOCKED)"
                                                    else -> "PRIVATE SPACE · u${ps.userId} (LOCKED)"
                                                },
                                            )
                                        }
                                        uiState.workProfile?.let { wp ->
                                            ExpressivePillBadge(
                                                text = if (wp.shellAccessible) {
                                                    "WORK PROFILE · u${wp.userId}"
                                                } else {
                                                    "WORK PROFILE · u${wp.userId} (SHELL BLOCKED)"
                                                },
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (uiState.privateSpaceProfile != null) {
                                        Text(
                                            text = "Private Space apps stay excluded from Doze lists by default. Use the Private Space filter chip inside Whitelist or Blocklists if you want to include them.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (!rec.fingerprintSafetyNote.isNullOrBlank()) {
                                    InlineNoteBanner(
                                        text = rec.fingerprintSafetyNote,
                                        level = RiskLevel.SAFE,
                                    )
                                }

                                val hasRiskyFingerprintConfig = hw.hasFingerprintHardware && (
                                    (uiState.settings.disableMotionSensors && !uiState.settings.useQuickDoze) ||
                                        uiState.settings.turnOffAllSensorsInDoze ||
                                        uiState.settings.turnOffBiometricsInDoze ||
                                        uiState.settings.dozeEnterDelaySeconds == 0
                                    )
                                if (hasRiskyFingerprintConfig) {
                                    InlineNoteBanner(
                                        text = "High Risk: Active settings (0s delay, sensor restriction, or biometric lockout) may stop screen-off fingerprint unlock. Tap the wand button above to restore safe defaults for your ${hw.displayLabel}.",
                                        level = RiskLevel.HIGH_RISK,
                                    )
                                }
                            }
                        }
                    }
                }

                // --- Tab 1: Access (Auto-Selected Permissions) ---
                1 -> {
                    item(key = "permissions_card") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (uiState.isGrantingPermissions) {
                                WavyBusyProgress()
                            }
                            ConnectedGroup {
                                corePerms.forEachIndexed { index, perm ->
                                    Surface(
                                        onClick = { if (!perm.isGranted) onRequestSinglePermission(perm.id) },
                                        shape = connectedItemShape(index, corePerms.size),
                                        color = if (perm.isGranted) {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            StatusShape(
                                                status = if (perm.isGranted) ExpressiveStatus.Success else ExpressiveStatus.Warning,
                                                size = 24.dp,
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = perm.title,
                                                    style = MaterialTheme.typography.bodyLargeEmphasized,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = perm.humanDescription,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = perm.deviceReason,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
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
                                    else showAdbSheet = true
                                },
                                secondaryIcon = Icons.Rounded.AutoFixHigh,
                                secondaryContentDescription = "Apply recommended defaults",
                                onSecondaryClick = onApplyRecommendedDefaults,
                            )
                        }
                    } else {
                        item(key = "permissions_ready") {
                            InlineNoteBanner(
                                text = "All auto-selected core permissions are granted and ready for ${uiState.hardware?.displayLabel ?: "your device"}.",
                                level = RiskLevel.SAFE,
                            )
                        }
                    }
                }

                // --- Tab 2: Tools ---
                else -> {
                    item(key = "tools_group") {
                        val toolCount = if (!uiState.isDozeSupportedByOem) 6 else 5
                        ConnectedGroup {
                            ExpressiveActionRow(
                                title = "Doze Whitelist",
                                description = "Keep messaging, alarms, and watch trackers reachable during Doze.",
                                icon = Icons.Rounded.Checklist,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(0, toolCount),
                                onClick = { onOpenSubScreen(SubScreen.WHITELIST_APPS) },
                            )
                            ExpressiveActionRow(
                                title = "Battery Stats & Sessions",
                                description = "Review how long your phone stayed in Doze and battery drain per hour.",
                                icon = Icons.Rounded.BatteryChargingFull,
                                riskLevel = RiskLevel.SAFE,
                                shape = connectedItemShape(1, toolCount),
                                valueText = if (uiState.stats.sessionCount > 0) {
                                    "${uiState.stats.sessionCount} sessions · ${uiState.stats.drainPerHourText}"
                                } else null,
                                onClick = { onOpenTab(MainTab.STATS) },
                            )
                            ExpressiveActionRow(
                                title = "Doze Tunables",
                                description = "Fine-tune Android's Light and Deep Doze timers with plain-English explanations.",
                                icon = Icons.Rounded.Tune,
                                riskLevel = RiskLevel.CAUTION,
                                riskLabel = "ADVANCED",
                                shape = connectedItemShape(2, toolCount),
                                onClick = { onOpenTab(MainTab.TUNABLES) },
                            )
                            ExpressiveActionRow(
                                title = "App & Notification Blocklists",
                                description = "Suspend battery-hungry apps or silence high-priority pushes during Doze.",
                                icon = Icons.Rounded.Block,
                                riskLevel = RiskLevel.HIGH_RISK,
                                shape = connectedItemShape(3, toolCount),
                                valueText = "${uiState.appBlocklist.size} apps · ${uiState.notificationBlocklist.size} notifications",
                                onClick = { onOpenSubScreen(SubScreen.BLOCK_APPS) },
                            )
                            ExpressiveActionRow(
                                title = "How Doze & EnforceDoze Work",
                                description = "Plain-English guide to Android Doze, Quick Doze, and maintenance windows.",
                                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                                shape = connectedItemShape(4, toolCount),
                                onClick = { showHowItWorks = true },
                            )
                            if (!uiState.isDozeSupportedByOem) {
                                ExpressiveActionRow(
                                    title = "Enable Doze on Unsupported Device",
                                    description = "Your OEM disabled Android's auto power modes flag. Tap to activate Doze manually.",
                                    icon = Icons.Rounded.Bolt,
                                    shape = connectedItemShape(5, toolCount),
                                    onClick = onEnableUnsupportedDoze,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showHowItWorks) {
        AlertDialog(
            onDismissRequest = { showHowItWorks = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text("How EnforceDoze Works", style = MaterialTheme.typography.titleLargeEmphasized)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Normally, Android waits ~30 minutes after your screen turns off — and only if your phone sits completely still — before entering Deep Doze.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "EnforceDoze puts your phone into Deep Doze shortly after screen-off so apps can't drain battery in your pocket, while still allowing periodic maintenance windows for syncs and messages.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "On Android 15–18 (especially Google Pixel), EnforceDoze automatically uses Android's Quick Doze mode + a short settle delay so movement doesn't cancel Doze and your screen-off fingerprint unlock, tap-to-wake, and adaptive brightness continue working smoothly.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showHowItWorks = false }, shape = CircleShape) {
                    Text("Got it", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
        )
    }

    if (showAdbSheet) {
        val pkg = context.packageName
        val cmd1 = "adb shell pm grant $pkg android.permission.DUMP"
        val cmd2 = "adb shell pm grant $pkg android.permission.WRITE_SECURE_SETTINGS"
        val combined = "$cmd1 && $cmd2"
        AlertDialog(
            onDismissRequest = { showAdbSheet = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text("One-Time ADB Setup", style = MaterialTheme.typography.titleLargeEmphasized)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Recommended: install Porter for seamless wireless setup with full Quick Doze & radio controls. Or grant basic permissions once from a PC via ADB:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        Text(
                            text = "$cmd1\n$cmd2",
                            style = AppTheme.text.packageId,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    InlineNoteBanner(
                        text = "OPPO / OnePlus / Realme / Xiaomi tip: if ADB returns GRANT_RUNTIME_PERMISSIONS error, enable 'Disable permission monitoring' (or 'USB debugging — Security settings') in Developer Options.",
                        level = RiskLevel.CAUTION,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("ADB commands", combined))
                        onCopyFeedback("ADB commands copied")
                        showAdbSheet = false
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Copy Commands", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdbSheet = false }, shape = CircleShape) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun PrivilegeStatusCard(
    uiState: EnforceDozeUiState,
    onRequestPorterPermission: () -> Unit,
    onOpenPorter: () -> Unit,
    onInstallPorter: () -> Unit,
    onProbeRoot: () -> Unit,
    onShowAdbHelp: () -> Unit,
    onSwitchMode: (ExecutionMode) -> Unit,
) {
    val mode = uiState.settings.executionMode
    when (mode) {
        ExecutionMode.PORTER -> {
            val porterStatus = uiState.porterStatus
            val (statusShape, title, description) = when (porterStatus) {
                is PorterController.Status.Ready -> Triple(
                    ExpressiveStatus.Success,
                    "Porter Connected",
                    if (porterStatus.isRootIdentity) {
                        "Running directly via Porter with Root identity (UID 0). All Doze, Quick Doze, and radio controls are ready."
                    } else {
                        "Running directly via Porter with ADB Shell identity (UID ${porterStatus.uid}). All Doze, Quick Doze, and radio controls are ready."
                    },
                )

                is PorterController.Status.NeedsPermission -> Triple(
                    ExpressiveStatus.Warning,
                    if (porterStatus.permanentlyDenied) "Porter Access Denied" else "Approve Porter Access",
                    if (porterStatus.permanentlyDenied) {
                        "EnforceDoze was denied in Porter. Open Porter to re-allow EnforceDoze so it can manage Doze mode."
                    } else {
                        "Porter is running! Grant EnforceDoze permission once so it can enable Quick Doze and manage standby controls."
                    },
                )

                is PorterController.Status.InstalledNotRunning -> Triple(
                    ExpressiveStatus.Warning,
                    "Porter Is Installed (Not Started)",
                    "Open Porter and start its service using Wireless Debugging or Root. EnforceDoze connects automatically as soon as Porter starts.",
                )

                PorterController.Status.NotInstalled -> Triple(
                    ExpressiveStatus.Error,
                    "Porter Not Installed",
                    "EnforceDoze supports Porter directly (no legacy Shizuku required). Install Porter for wireless non-root setup, or switch to Root / ADB mode.",
                )

                is PorterController.Status.Unrecognized -> Triple(
                    ExpressiveStatus.Error,
                    "Unrecognized Provider Detected",
                    "An unrecognized app (${porterStatus.packageName}) claims Porter's permission. Install the official Porter app from porter.darken.eu.",
                )

                is PorterController.Status.Incompatible -> Triple(
                    ExpressiveStatus.Error,
                    "Porter Protocol Mismatch",
                    if (porterStatus.incompatibility.serverTooOld) {
                        "Your Porter app is older than this SDK expects. Update Porter to connect."
                    } else {
                        "This version of EnforceDoze needs an update to match your newer Porter app."
                    },
                )
            }

            ExpressiveCard(highlighted = porterStatus is PorterController.Status.Ready) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatusShape(status = statusShape, size = 28.dp, description = title)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Direct Porter SDK · No legacy Shizuku",
                            style = AppTheme.text.mono,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (porterStatus) {
                        is PorterController.Status.Ready -> {
                            ExpressivePillBadge(
                                text = if (porterStatus.isRootIdentity) "UID 0 · ROOT" else "UID ${porterStatus.uid} · ADB SHELL",
                                containerColor = AppTheme.status.successContainer,
                                contentColor = AppTheme.status.onSuccessContainer,
                            )
                        }

                        is PorterController.Status.NeedsPermission -> {
                            if (porterStatus.permanentlyDenied) {
                                Button(onClick = onOpenPorter, shape = CircleShape) {
                                    Text("Open Porter", style = MaterialTheme.typography.labelLargeEmphasized)
                                }
                            } else {
                                Button(onClick = onRequestPorterPermission, shape = CircleShape) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Grant Porter Access", style = MaterialTheme.typography.labelLargeEmphasized)
                                }
                            }
                        }

                        is PorterController.Status.InstalledNotRunning -> {
                            Button(onClick = onOpenPorter, shape = CircleShape) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Open Porter", style = MaterialTheme.typography.labelLargeEmphasized)
                            }
                        }

                        else -> {
                            Button(onClick = onInstallPorter, shape = CircleShape) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Get Porter", style = MaterialTheme.typography.labelLargeEmphasized)
                            }
                            OutlinedButton(onClick = { onSwitchMode(ExecutionMode.ROOT) }, shape = CircleShape) {
                                Text("Use Root")
                            }
                        }
                    }
                }
            }
        }

        ExecutionMode.ROOT -> {
            ExpressiveCard(highlighted = uiState.isRootAvailable) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatusShape(
                        status = if (uiState.isRootAvailable) ExpressiveStatus.Success else ExpressiveStatus.Error,
                        size = 28.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.isRootAvailable) "Root (SU) Ready" else "Root Access Needed",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Text(
                            text = if (uiState.isRootAvailable) {
                                "Superuser access granted. All Doze, Quick Doze, and radio controls are available."
                            } else {
                                "Grant Root access in your SU manager, or switch to Porter for non-root wireless setup."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!uiState.isRootAvailable) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onProbeRoot, shape = CircleShape) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Request Root")
                        }
                        OutlinedButton(onClick = { onSwitchMode(ExecutionMode.PORTER) }, shape = CircleShape) {
                            Text("Switch to Porter")
                        }
                    }
                }
            }
        }

        ExecutionMode.ADB_ONLY -> {
            ExpressiveCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StatusShape(
                        status = if (uiState.canRunService) ExpressiveStatus.Success else ExpressiveStatus.Warning,
                        size = 28.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ADB Permissions Mode",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Text(
                            text = "Uses one-time PC ADB permissions for basic Doze tunables. For full Quick Doze & radio toggles, switch to Porter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onShowAdbHelp, shape = CircleShape) {
                        Text("View ADB Commands")
                    }
                    OutlinedButton(onClick = { onSwitchMode(ExecutionMode.PORTER) }, shape = CircleShape) {
                        Text("Use Porter")
                    }
                }
            }
        }
    }
}
