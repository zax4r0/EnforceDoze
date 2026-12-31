package com.akylas.enforcedoze.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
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
import com.akylas.enforcedoze.BuildConfig
import com.akylas.enforcedoze.PorterController
import com.akylas.enforcedoze.Utils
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
import com.akylas.enforcedoze.ui.theme.AppTheme

enum class AppListKind {
    WHITELIST,
    APP_BLOCKLIST,
    NOTIFICATION_BLOCKLIST,
}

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
            // Keep Private Space apps completely out unless user turns on the filter (or already explicitly selected one in blocklists)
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(key = "intro") {
                ExpressiveCard(modifier = Modifier.padding(bottom = 7.dp)) {
                    Text(
                        text = when (kind) {
                            AppListKind.WHITELIST -> "Whitelisted apps keep network access and wake locks during Doze (great for messaging, alarms, and watch companions)."
                            AppListKind.APP_BLOCKLIST -> "Blocked apps are suspended while your phone is in Doze and automatically re-enabled when you wake the screen."
                            AppListKind.NOTIFICATION_BLOCKLIST -> "Selected apps won't wake your screen with high-priority FCM push notifications while your phone is in Doze."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (kind == AppListKind.APP_BLOCKLIST) {
                        InlineNoteBanner(
                            text = "High Risk: Never suspend critical system packages like SystemUI, Settings, or Biometrics — doing so can freeze your lockscreen or fingerprint sensor.",
                            level = RiskLevel.HIGH_RISK,
                        )
                    }

                    if (kind == AppListKind.WHITELIST && showPrivateSpace) {
                        InlineNoteBanner(
                            text = "Note: Android's Doze whitelist applies by package name across profiles.",
                            level = RiskLevel.CAUTION,
                        )
                    }

                    if (privateSpace != null && !privateSpace.isUnlocked) {
                        InlineNoteBanner(
                            text = "Pixel Private Space (u${privateSpace.userId}) is currently locked and automatically excluded. Unlock Private Space and tap Refresh if you want to filter its apps.",
                            level = RiskLevel.CAUTION,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    modifier = Modifier.padding(bottom = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressiveSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Search apps or package name",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                            label = { Text("Show system apps") },
                            shape = CircleShape,
                        )
                        if (privateSpace != null) {
                            FilterChip(
                                selected = showPrivateSpace,
                                enabled = privateSpace.isUnlocked && privateSpace.shellAccessible,
                                onClick = { showPrivateSpace = !showPrivateSpace },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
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

            itemsIndexed(filteredApps, key = { _, it -> it.storageKey }) { index, app ->
                val selected = isEntrySelected(app)
                Surface(
                    onClick = { onToggleEntry(app, selected) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = connectedItemShape(index, filteredApps.size),
                    color = if (selected) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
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
                                        text = "PRIVATE SPACE · u${app.userId}",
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

            item { Spacer(modifier = Modifier.height(12.dp)) }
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

@Composable
fun DebugLogsScreen(
    uiState: EnforceDozeUiState,
    onRefresh: () -> Unit,
    onShare: () -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(uiState.logLines, filter) {
        if (filter.isBlank()) uiState.logLines
        else uiState.logLines.filter { it.contains(filter, ignoreCase = true) }
    }

    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "log_controls") {
                ExpressiveCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(onClick = onRefresh, shape = CircleShape, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Refresh Logs")
                        }
                        FilledTonalButton(onClick = onShare, shape = CircleShape, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Share Log")
                        }
                    }
                    ExpressiveSearchBar(
                        query = filter,
                        onQueryChange = { filter = it },
                        placeholder = "Filter log lines",
                    )
                }
            }

            if (uiState.isLoadingLogs) {
                item(key = "logs_busy") { WavyBusyProgress() }
            }

            item(key = "logs_body") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        filtered.forEach { line ->
                            Text(
                                text = line,
                                style = AppTheme.text.packageId,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class BroadcastSpec(
    val action: String,
    val title: String,
    val description: String,
    val extras: String,
)

@Composable
fun TaskerBroadcastsScreen(
    onCopied: (String) -> Unit,
) {
    val context = LocalContext.current
    val items = remember {
        listOf(
            BroadcastSpec(
                action = "com.akylas.enforcedoze.ENABLE_FORCEDOZE",
                title = "Enable EnforceDoze",
                description = "Starts standby Doze monitoring immediately.",
                extras = "Extras: None",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.DISABLE_FORCEDOZE",
                title = "Pause EnforceDoze",
                description = "Stops EnforceDoze and restores sensors and radios cleanly.",
                extras = "Extras: None",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.ADD_WHITELIST",
                title = "Add App to Doze Whitelist",
                description = "Exempts a package from Doze mode via Porter, Root, or ADB shell.",
                extras = "Extra: packageName (String, e.g. com.whatsapp)",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.REMOVE_WHITELIST",
                title = "Remove App from Doze Whitelist",
                description = "Removes a package from Android's Doze whitelist.",
                extras = "Extra: packageName (String)",
            ),
            BroadcastSpec(
                action = "com.akylas.enforcedoze.CHANGE_SETTING",
                title = "Change a Setting Dynamically",
                description = "Updates a preference and reloads ForceDozeService live.",
                extras = "Extras: settingName (e.g. dozeEnterDelay, useQuickDoze, turnOffWiFiInDoze, disableWhenCharging) & settingValue (true/false or integer seconds)",
            ),
        )
    }

    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "tasker_intro") {
                ExpressiveCard {
                    Text(
                        text = "Send these explicit broadcasts from Tasker, MacroDroid, or ADB to automate EnforceDoze. Tap any card to copy its intent action.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(items, key = { it.action }) { spec ->
                ExpressiveCard(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Tasker action", spec.action))
                        onCopied("Copied ${spec.action}")
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(spec.title, style = MaterialTheme.typography.titleSmallEmphasized)
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy action",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(spec.action, style = AppTheme.text.mono, color = MaterialTheme.colorScheme.primary)
                    Text(spec.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(spec.extras, style = AppTheme.text.packageId, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun AboutScreen() {
    val context = LocalContext.current
    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "about_hero") {
                ExpressiveCard(highlighted = true) {
                    Text("EnforceDoze", style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        style = AppTheme.text.mono,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Modern Material 3 Expressive standby Doze manager with direct Porter SDK integration, device-aware Pixel screen-off fingerprint protection, and Android 17/18 compatibility.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { Utils.openUrl(context, PorterController.PORTER_SETUP_URL) },
                            shape = CircleShape,
                        ) {
                            Text("Porter Docs")
                        }
                        OutlinedButton(
                            onClick = { Utils.openUrl(context, "https://github.com/sponsors/farfromrefug") },
                            shape = CircleShape,
                        ) {
                            Text("Support Project")
                        }
                    }
                }
            }

            item(key = "about_android18") {
                ExpressiveCard {
                    Text("Android 17 & 18 Readiness", style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(
                        text = "• Direct Porter SDK (0.9.1) — zero legacy Shizuku dependencies.\n" +
                            "• Pixel & UDFPS safe defaults (Quick Doze on Android 15+, 30s settle delay, instant sensor/biometric recovery on screen wake).\n" +
                            "• Lean single-handler foreground service with PROPERTY_SPECIAL_USE_FGS_SUBTYPE for Android 18 soft memory ceilings.\n" +
                            "• FileProvider + explicit URI permission grants for Android 18 StrictMode compliance.\n" +
                            "• Fixed Android 14–18 device_config device_idle namespace & modern cmd sensor_privacy commands.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "about_oss") {
                ExpressiveCard {
                    Text("Open Source Libraries", style = MaterialTheme.typography.titleSmallEmphasized)
                    Text(
                        text = "• Porter API SDK — Matthias Urhahn (d4rken) · Apache 2.0 / MIT\n" +
                            "• Jetpack Compose & Material 3 Expressive — Google · Apache 2.0\n" +
                            "• Kotlin Coroutines — JetBrains · Apache 2.0\n" +
                            "• AndroidX Core, Activity, Browser, Lifecycle — Google · Apache 2.0",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
