package com.akylas.enforcedoze.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.InstalledAppEntry
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressivePillBadge
import com.akylas.enforcedoze.ui.components.ExpressiveSearchBar
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.WavyBusyProgress
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme

/** Determines which package set [AppListManagementScreen] edits. */
enum class AppListKind {
    WHITELIST,
    APP_BLOCKLIST,
    NOTIFICATION_BLOCKLIST,
}

/** Searchable connected-list editor for Doze whitelist, app blocklist, and notification blocklist. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppListManagementScreen(
    kind: AppListKind,
    uiState: EnforceDozeUiState,
    onToggleEntry: (InstalledAppEntry, Boolean) -> Unit,
    onAddManualPackage: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showSelectedOnly by remember { mutableStateOf(false) }
    var showSystemApps by remember { mutableStateOf(false) }
    var showPrivateSpace by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }

    val selectedKeys = when (kind) {
        AppListKind.WHITELIST -> uiState.whitelistedPackages
        AppListKind.APP_BLOCKLIST -> uiState.appBlocklist
        AppListKind.NOTIFICATION_BLOCKLIST -> uiState.notificationBlocklist
    }

    fun isEntrySelected(app: InstalledAppEntry): Boolean = when (kind) {
        AppListKind.WHITELIST -> app.packageName in selectedKeys
        AppListKind.APP_BLOCKLIST, AppListKind.NOTIFICATION_BLOCKLIST -> app.storageKey in selectedKeys
    }

    val privateSpace = uiState.privateSpaceProfile
    val privateSpaceUserAppCount = remember(uiState.privateSpaceApps, showSystemApps) {
        if (showSystemApps) uiState.privateSpaceApps.size
        else uiState.privateSpaceApps.count { !it.isSystem }
    }

    val combinedApps = remember(uiState.installedApps, uiState.privateSpaceApps, showPrivateSpace, selectedKeys, kind) {
        val personal = uiState.installedApps
        if (showPrivateSpace) {
            personal + uiState.privateSpaceApps
        } else {
            // Keep Private Space apps hidden unless toggled or explicitly selected in blocklists.
            val explicitlySelectedPs = if (kind != AppListKind.WHITELIST) {
                uiState.privateSpaceApps.filter { it.storageKey in selectedKeys }
            } else {
                emptyList()
            }
            personal + explicitlySelectedPs
        }
    }

    val filteredApps = remember(combinedApps, selectedKeys, query, showSelectedOnly, showSystemApps, showPrivateSpace) {
        val q = query.trim().lowercase()
        combinedApps.filter { app ->
            val selected = isEntrySelected(app)
            val passesProfile = !app.isPrivateSpace || showPrivateSpace || selected
            val passesSystem = showSystemApps || !app.isSystem || selected
            val passesSelected = !showSelectedOnly || selected
            val passesQuery = q.isEmpty() ||
                app.label.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            passesProfile && passesSystem && passesSelected && passesQuery
        }.sortedWith(
            compareByDescending<InstalledAppEntry> { isEntrySelected(it) }
                .thenBy { it.isPrivateSpace }
                .thenBy { it.label.lowercase() }
        )
    }

    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = AppSpacing.ScreenTop,
                bottom = AppSpacing.ScreenBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.ConnectedGap),
        ) {
            item(key = "intro") {
                ExpressiveCard(modifier = Modifier.padding(bottom = AppSpacing.InlineGap)) {
                    Text(
                        text = when (kind) {
                            AppListKind.WHITELIST -> "Whitelisted apps keep network access and wake locks during Doze."
                            AppListKind.APP_BLOCKLIST -> "Blocked apps are suspended during Doze and re-enabled on wake."
                            AppListKind.NOTIFICATION_BLOCKLIST -> "Selected apps won't wake your screen with high-priority pushes during Doze."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (kind == AppListKind.APP_BLOCKLIST) {
                        InlineNoteBanner(
                            text = "Never suspend critical system packages like SystemUI, Settings, or Biometrics.",
                            level = RiskLevel.HIGH_RISK,
                        )
                    }

                    if (kind == AppListKind.WHITELIST && showPrivateSpace) {
                        InlineNoteBanner(
                            text = "Android's Doze whitelist applies by package name across profiles.",
                            level = RiskLevel.CAUTION,
                        )
                    }

                    if (privateSpace != null && !privateSpace.isUnlocked) {
                        InlineNoteBanner(
                            text = "Private Space (u${privateSpace.userId}) is locked and excluded. Unlock it and tap Refresh to filter its apps.",
                            level = RiskLevel.CAUTION,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                    ) {
                        FilledTonalButton(onClick = { showManualDialog = true }, shape = CircleShape) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Add by Package")
                        }
                        if (kind == AppListKind.WHITELIST) {
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                },
                                shape = CircleShape,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("System Settings")
                            }
                        }
                        OutlinedButton(onClick = onRefresh, shape = CircleShape) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Refresh")
                        }
                    }
                }
            }

            item(key = "search_filters") {
                Column(
                    modifier = Modifier.padding(bottom = AppSpacing.InlineGap),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                ) {
                    ExpressiveSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Search apps or package name",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                    ) {
                        FilterChip(
                            selected = showSelectedOnly,
                            onClick = { showSelectedOnly = !showSelectedOnly },
                            label = { Text("Selected (${selectedKeys.size})") },
                            shape = CircleShape,
                        )
                        FilterChip(
                            selected = showSystemApps,
                            onClick = { showSystemApps = !showSystemApps },
                            label = { Text("System apps") },
                            shape = CircleShape,
                        )
                        if (privateSpace != null) {
                            FilterChip(
                                selected = showPrivateSpace,
                                enabled = privateSpace.isUnlocked && privateSpace.shellAccessible,
                                onClick = { showPrivateSpace = !showPrivateSpace },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = {
                                    Text(
                                        when {
                                            !privateSpace.shellAccessible -> "Private Space (Restricted)"
                                            !privateSpace.isUnlocked -> "Private Space (Locked)"
                                            else -> "Private Space ($privateSpaceUserAppCount)"
                                        }
                                    )
                                },
                                shape = CircleShape,
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingApps || uiState.isLoadingPrivateSpace || (kind == AppListKind.WHITELIST && uiState.isLoadingWhitelist)) {
                item(key = "busy") {
                    WavyBusyProgress()
                }
            }

            itemsIndexed(
                items = filteredApps,
                key = { _, it -> it.storageKey },
                contentType = { _, _ -> "app_entry" },
            ) { index, app ->
                val selected = isEntrySelected(app)
                Surface(
                    onClick = { onToggleEntry(app, selected) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = connectedItemShape(index, filteredApps.size),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = AppSpacing.RowPaddingHorizontal,
                                vertical = AppSpacing.ItemGap,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLargeEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (app.isPrivateSpace) {
                                    ExpressivePillBadge(
                                        text = "PRIVATE · u${app.userId}",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                                if (app.isSystem) {
                                    ExpressivePillBadge(
                                        text = "SYSTEM",
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = app.packageName,
                                style = AppTheme.text.packageId,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { onToggleEntry(app, selected) },
                        )
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        var pkgInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Add Package Name", style = MaterialTheme.typography.titleLargeEmphasized) },
            text = {
                OutlinedTextField(
                    value = pkgInput,
                    onValueChange = { pkgInput = it },
                    label = { Text("e.g. com.spotify.music") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pkgInput.isNotBlank()) onAddManualPackage(pkgInput.trim())
                        showManualDialog = false
                    },
                    shape = CircleShape,
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }, shape = CircleShape) {
                    Text("Cancel")
                }
            },
        )
    }
}
