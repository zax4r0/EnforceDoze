package com.akylas.enforcedoze.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import com.akylas.enforcedoze.ui.AppSettingsSnapshot
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.SubScreen
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveActionRow
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressiveSectionHeader
import com.akylas.enforcedoze.ui.components.ExpressiveToggleRow
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.DarkThemeMode

/** Whitelist and blocklist navigation entries. */
internal fun LazyListScope.settingsListsItems(
    uiState: EnforceDozeUiState,
    priv: Boolean,
    onOpenSubScreen: (SubScreen) -> Unit,
) {
    item(key = "sec_lists") {
        ExpressiveSectionHeader(
            title = "App Whitelist & Blocklists",
            subtitle = "Private Space is filtered cleanly inside each list.",
        )
    }
    item(key = "group_lists") {
        ConnectedGroup {
            ExpressiveActionRow(
                title = "Doze Whitelist",
                description = "Apps exempted from Doze network and wakelock limits.",
                icon = Icons.Rounded.Checklist,
                shape = connectedItemShape(0, 3),
                valueText = "${uiState.whitelistedPackages.size} exempted",
                onClick = { onOpenSubScreen(SubScreen.WHITELIST_APPS) },
            )
            ExpressiveActionRow(
                title = "Notification Blocklist",
                description = "Silence high-priority pushes from selected apps in Doze.",
                icon = Icons.Rounded.NotificationsOff,
                enabled = priv,
                riskLevel = RiskLevel.CAUTION,
                shape = connectedItemShape(1, 3),
                valueText = "${uiState.notificationBlocklist.size} selected",
                onClick = { onOpenSubScreen(SubScreen.BLOCK_NOTIFICATIONS) },
            )
            ExpressiveActionRow(
                title = "App Blocklist",
                description = "Suspend selected apps in Doze. Never add SystemUI or biometrics.",
                icon = Icons.Rounded.AppBlocking,
                enabled = priv,
                riskLevel = RiskLevel.HIGH_RISK,
                shape = connectedItemShape(2, 3),
                valueText = "${uiState.appBlocklist.size} selected",
                onClick = { onOpenSubScreen(SubScreen.BLOCK_APPS) },
            )
        }
    }
    uiState.privateSpaceProfile?.let { ps ->
        item(key = "ps_list_note") {
            InlineNoteBanner(
                text = "Private Space (u${ps.userId}) is ${if (ps.isUnlocked) "unlocked" else "locked"} and excluded unless toggled inside a list.",
                level = if (ps.isUnlocked && ps.shellAccessible) RiskLevel.SAFE else RiskLevel.CAUTION,
            )
        }
    }
}

/** Appearance, backup/restore, diagnostics, automation, reset, and about entries. */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.settingsSystemItems(
    settings: AppSettingsSnapshot,
    onSetDarkTheme: (DarkThemeMode) -> Unit,
    onSetBoolPref: (String, Boolean) -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onRequestReset: () -> Unit,
) {
    item(key = "sec_theme") {
        ExpressiveSectionHeader(
            title = "Appearance",
            subtitle = "Dynamic wallpaper colors and pure black OLED dark mode.",
        )
    }
    item(key = "theme_mode") {
        ExpressiveCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Theme", style = MaterialTheme.typography.bodyLargeEmphasized)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                DarkThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.darkThemeMode == mode,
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
                    description = "Adapts accents to wallpaper while keeping status colors fixed.",
                    checked = settings.dynamicColor,
                    onCheckedChange = { onSetBoolPref("dynamicColor", it) },
                    icon = Icons.Rounded.Palette,
                    shape = connectedItemShape(0, count),
                )
            }
            ExpressiveToggleRow(
                title = "AMOLED pure black dark theme",
                description = "Uses true #000000 surfaces in dark mode for OLED contrast.",
                checked = settings.amoledBlack,
                onCheckedChange = { onSetBoolPref("amoledBlack", it) },
                icon = Icons.Rounded.Contrast,
                shape = connectedItemShape(if (hasDynamic) 1 else 0, count),
            )
        }
    }

    item(key = "sec_adv") {
        ExpressiveSectionHeader(
            title = "Backup, Diagnostics & Info",
            subtitle = "Export settings, inspect logs, automate, or reset cleanly.",
        )
    }
    item(key = "group_adv") {
        ConnectedGroup {
            ExpressiveActionRow(
                title = "Backup settings to JSON",
                description = "Save preferences, schedules, tunables, and blocklists locally.",
                icon = Icons.Rounded.Backup,
                shape = connectedItemShape(0, 8),
                onClick = onBackup,
            )
            ExpressiveActionRow(
                title = "Restore settings from JSON",
                description = "Import preferences and blocklists from a backup file.",
                icon = Icons.Rounded.Restore,
                riskLevel = RiskLevel.CAUTION,
                riskLabel = "OVERWRITES",
                shape = connectedItemShape(1, 8),
                onClick = onRestore,
            )
            ExpressiveToggleRow(
                title = "Disable battery stats recording",
                description = "Stops recording Doze timestamps and drain percentages locally.",
                checked = settings.disableStats,
                onCheckedChange = { onSetBoolPref("disableStats", it) },
                icon = Icons.Rounded.QueryStats,
                shape = connectedItemShape(2, 8),
            )
            ExpressiveToggleRow(
                title = "Disable debug logcat output",
                description = "Silences EnforceDoze diagnostic messages in system logs.",
                checked = settings.disableLogcat,
                onCheckedChange = { onSetBoolPref("disableLogcat", it) },
                icon = Icons.Rounded.BugReport,
                shape = connectedItemShape(3, 8),
            )
            ExpressiveActionRow(
                title = "Debug Logs",
                description = "View recent activity logs and share via FileProvider.",
                icon = Icons.Rounded.Terminal,
                shape = connectedItemShape(4, 8),
                onClick = { onOpenSubScreen(SubScreen.DEBUG_LOGS) },
            )
            ExpressiveActionRow(
                title = "Tasker Broadcasts",
                description = "Intent actions for Tasker, MacroDroid, or ADB automation.",
                icon = Icons.Rounded.Bolt,
                shape = connectedItemShape(5, 8),
                onClick = { onOpenSubScreen(SubScreen.TASKER_BROADCASTS) },
            )
            ExpressiveActionRow(
                title = "Reset EnforceDoze",
                description = "Stop service, restore sensors/Doze, and apply safe defaults.",
                icon = Icons.Rounded.DeleteForever,
                riskLevel = RiskLevel.HIGH_RISK,
                riskLabel = "RESET ALL",
                shape = connectedItemShape(6, 8),
                onClick = onRequestReset,
            )
            ExpressiveActionRow(
                title = "About EnforceDoze",
                description = "Version, Porter SDK credits, and open-source licenses.",
                icon = Icons.Rounded.Info,
                shape = connectedItemShape(7, 8),
                onClick = { onOpenSubScreen(SubScreen.ABOUT) },
            )
        }
    }
}
