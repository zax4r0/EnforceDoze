package com.akylas.enforcedoze.ui.screens.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ExecutionMode
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressivePillBadge
import com.akylas.enforcedoze.ui.components.ExpressiveStatus
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.StatusShape
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme

/** Connection and setup card for the active privileged backend (Porter, Root, or ADB). */
@Composable
internal fun PrivilegeStatusCard(
    uiState: EnforceDozeUiState,
    onRequestPorterPermission: () -> Unit,
    onOpenPorter: () -> Unit,
    onInstallPorter: () -> Unit,
    onProbeRoot: () -> Unit,
    onShowAdbHelp: () -> Unit,
    onSwitchMode: (ExecutionMode) -> Unit,
) {
    when (uiState.settings.executionMode) {
        ExecutionMode.PORTER -> PorterPrivilegeCard(
            status = uiState.porterStatus,
            onRequestPermission = onRequestPorterPermission,
            onOpenPorter = onOpenPorter,
            onInstallPorter = onInstallPorter,
            onSwitchToRoot = { onSwitchMode(ExecutionMode.ROOT) },
        )

        ExecutionMode.ROOT -> RootPrivilegeCard(
            isRootAvailable = uiState.isRootAvailable,
            onProbeRoot = onProbeRoot,
            onSwitchToPorter = { onSwitchMode(ExecutionMode.PORTER) },
        )

        ExecutionMode.ADB_ONLY -> AdbPrivilegeCard(
            canRunService = uiState.canRunService,
            onShowAdbHelp = onShowAdbHelp,
            onSwitchToPorter = { onSwitchMode(ExecutionMode.PORTER) },
        )
    }
}

@Composable
private fun PorterPrivilegeCard(
    status: PorterController.Status,
    onRequestPermission: () -> Unit,
    onOpenPorter: () -> Unit,
    onInstallPorter: () -> Unit,
    onSwitchToRoot: () -> Unit,
) {
    val (statusShape, title, description) = when (status) {
        is PorterController.Status.Ready -> Triple(
            ExpressiveStatus.Success,
            "Porter Connected",
            if (status.isRootIdentity) {
                "Running via Porter with Root identity (UID 0). All Doze and radio controls are ready."
            } else {
                "Running via Porter with ADB Shell identity (UID ${status.uid}). All Doze and radio controls are ready."
            },
        )

        is PorterController.Status.NeedsPermission -> Triple(
            ExpressiveStatus.Warning,
            if (status.permanentlyDenied) "Porter Access Denied" else "Approve Porter Access",
            if (status.permanentlyDenied) {
                "EnforceDoze was denied in Porter. Open Porter to re-allow access."
            } else {
                "Porter is running. Grant permission once to enable Quick Doze and standby controls."
            },
        )

        is PorterController.Status.InstalledNotRunning -> Triple(
            ExpressiveStatus.Warning,
            "Porter Not Started",
            "Open Porter and start its service using Wireless Debugging or Root.",
        )

        PorterController.Status.NotInstalled -> Triple(
            ExpressiveStatus.Error,
            "Porter Not Installed",
            "Install Porter for wireless non-root setup, or switch to Root / ADB mode.",
        )

        is PorterController.Status.Unrecognized -> Triple(
            ExpressiveStatus.Error,
            "Unrecognized Provider",
            "An unrecognized app (${status.packageName}) claims Porter's permission.",
        )

        is PorterController.Status.Incompatible -> Triple(
            ExpressiveStatus.Error,
            "Porter Protocol Mismatch",
            if (status.incompatibility.serverTooOld) {
                "Your Porter app is older than this SDK expects. Update Porter to connect."
            } else {
                "Update EnforceDoze to match your newer Porter app."
            },
        )
    }

    ExpressiveCard(highlighted = status is PorterController.Status.Ready) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            StatusShape(status = statusShape, size = 28.dp, description = title)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMediumEmphasized)
                Text("Direct Porter SDK", style = AppTheme.text.mono, color = MaterialTheme.colorScheme.primary)
            }
        }
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap)) {
            when (status) {
                is PorterController.Status.Ready -> ExpressivePillBadge(
                    text = if (status.isRootIdentity) "UID 0 · ROOT" else "UID ${status.uid} · SHELL",
                    containerColor = AppTheme.status.successContainer,
                    contentColor = AppTheme.status.onSuccessContainer,
                )

                is PorterController.Status.NeedsPermission -> if (status.permanentlyDenied) {
                    Button(onClick = onOpenPorter, shape = CircleShape) { Text("Open Porter") }
                } else {
                    Button(onClick = onRequestPermission, shape = CircleShape) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Grant Access")
                    }
                }

                is PorterController.Status.InstalledNotRunning -> Button(onClick = onOpenPorter, shape = CircleShape) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Open Porter")
                }

                else -> {
                    Button(onClick = onInstallPorter, shape = CircleShape) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Get Porter")
                    }
                    OutlinedButton(onClick = onSwitchToRoot, shape = CircleShape) { Text("Use Root") }
                }
            }
        }
    }
}

@Composable
private fun RootPrivilegeCard(
    isRootAvailable: Boolean,
    onProbeRoot: () -> Unit,
    onSwitchToPorter: () -> Unit,
) {
    ExpressiveCard(highlighted = isRootAvailable) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            StatusShape(
                status = if (isRootAvailable) ExpressiveStatus.Success else ExpressiveStatus.Error,
                size = 28.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isRootAvailable) "Root (SU) Ready" else "Root Access Needed",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                Text(
                    text = if (isRootAvailable) {
                        "Superuser access granted. All Doze and radio controls are available."
                    } else {
                        "Grant Root access in your SU manager, or switch to Porter."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!isRootAvailable) {
            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap)) {
                Button(onClick = onProbeRoot, shape = CircleShape) {
                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Request Root")
                }
                OutlinedButton(onClick = onSwitchToPorter, shape = CircleShape) { Text("Use Porter") }
            }
        }
    }
}

@Composable
private fun AdbPrivilegeCard(
    canRunService: Boolean,
    onShowAdbHelp: () -> Unit,
    onSwitchToPorter: () -> Unit,
) {
    ExpressiveCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            StatusShape(
                status = if (canRunService) ExpressiveStatus.Success else ExpressiveStatus.Warning,
                size = 28.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("ADB Permissions Mode", style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    text = "Uses one-time PC ADB grants for basic Doze tunables. Switch to Porter for Quick Doze & radios.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap)) {
            FilledTonalButton(onClick = onShowAdbHelp, shape = CircleShape) { Text("ADB Commands") }
            OutlinedButton(onClick = onSwitchToPorter, shape = CircleShape) { Text("Use Porter") }
        }
    }
}

/** Informational dialog explaining Doze, Quick Doze, and maintenance windows. */
@Composable
internal fun HowItWorksDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("How EnforceDoze Works", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Normally, Android waits ~30 minutes after screen-off — and only when stationary — before entering Deep Doze.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "EnforceDoze enters Deep Doze shortly after screen-off so idle apps stop draining battery, while keeping periodic maintenance windows.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "On Android 15–18 (especially Pixel), Quick Doze + a short settle delay keeps screen-off fingerprint unlock, tap-to-wake, and adaptive brightness working smoothly.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = CircleShape) {
                Text("Got it", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        },
    )
}

/** One-time PC ADB setup instructions dialog with clipboard copy button. */
@Composable
internal fun AdbSetupDialog(
    context: Context,
    onCopyFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val pkg = context.packageName
    val cmd1 = "adb shell pm grant $pkg android.permission.DUMP"
    val cmd2 = "adb shell pm grant $pkg android.permission.WRITE_SECURE_SETTINGS"
    val combined = "$cmd1 && $cmd2"
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("One-Time ADB Setup", style = MaterialTheme.typography.titleLargeEmphasized) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Recommended: install Porter for wireless setup with Quick Doze & radio controls. Or grant basic permissions once via ADB:",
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
                    text = "OPPO / OnePlus / Realme / Xiaomi: enable 'Disable permission monitoring' in Developer Options if ADB returns an error.",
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
                    onDismiss()
                },
                shape = CircleShape,
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Copy Commands", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) { Text("Close") }
        },
    )
}
