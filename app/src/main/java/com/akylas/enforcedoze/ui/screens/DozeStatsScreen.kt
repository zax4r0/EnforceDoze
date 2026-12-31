package com.akylas.enforcedoze.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
import com.akylas.enforcedoze.ui.DozeSessionItem
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressiveHeroWithFloatingTabs
import com.akylas.enforcedoze.ui.components.ExpressivePillBadge
import com.akylas.enforcedoze.ui.components.ExpressivePrimaryActionFooter
import com.akylas.enforcedoze.ui.components.ExpressiveSectionHeader
import com.akylas.enforcedoze.ui.components.ExpressiveStatus
import com.akylas.enforcedoze.ui.components.HeroSceneStyle
import com.akylas.enforcedoze.ui.components.StatusShape
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppTheme

@Composable
fun DozeStatsScreen(
    uiState: EnforceDozeUiState,
    listState: LazyListState,
    onClearStats: () -> Unit,
) {
    val context = LocalContext.current
    val stats = uiState.stats
    var showClearConfirm by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val grouped = remember(stats.sessions) {
        stats.sessions.groupBy { it.dayHeader }
    }

    val heroMetric = if (selectedTab == 0) {
        stats.drainPerHourText
    } else {
        stats.sessionCount.toString()
    }
    val heroUnit = if (selectedTab == 0) "" else "cycles"
    val heroKicker = if (selectedTab == 0) "Average standby drain" else "Recorded Doze cycles"
    val heroDetail = "${formatDurationShort(stats.totalDozeMs)} total · ${stats.sessionCount} sessions"

    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "stats_hero") {
                ExpressiveHeroWithFloatingTabs(
                    kicker = heroKicker,
                    metric = heroMetric,
                    unit = heroUnit,
                    detail = heroDetail,
                    badgeIcon = Icons.Rounded.BatteryChargingFull,
                    badgePolygon = MaterialShapes.Cookie12Sided,
                    sceneStyle = HeroSceneStyle.BATTERY_PEAKS,
                    isHeroHighlighted = stats.sessionCount > 0,
                    tabs = listOf("Summary", "Sessions"),
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                )
            }

            if (selectedTab == 0) {
                item(key = "metrics_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricTile(
                            label = "Time in Doze",
                            value = formatDurationShort(stats.totalDozeMs),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Sessions",
                            value = stats.sessionCount.toString(),
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Avg Drain",
                            value = stats.drainPerHourText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item(key = "stats_footer") {
                    ExpressivePrimaryActionFooter(
                        primaryLabel = "How to read stats",
                        primaryIcon = Icons.AutoMirrored.Rounded.HelpOutline,
                        onPrimaryClick = { showInfoDialog = true },
                        secondaryIcon = Icons.Rounded.DeleteOutline,
                        secondaryContentDescription = "Clear stats",
                        onSecondaryClick = { if (stats.sessions.isNotEmpty()) showClearConfirm = true },
                    )
                }

                if (stats.sessions.isEmpty()) {
                    item(key = "empty") {
                        ExpressiveCard {
                            Text(
                                text = "No Doze sessions recorded yet",
                                style = MaterialTheme.typography.titleSmallEmphasized,
                            )
                            Text(
                                text = "Turn on EnforceDoze from Home and lock your screen while unplugged. Your sleep sessions and standby drain per hour will appear here automatically.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    item(key = "latest_preview_header") {
                        ExpressiveSectionHeader(title = "Recent sessions")
                    }
                    item(key = "latest_preview_group") {
                        val preview = stats.sessions.take(5)
                        ConnectedGroup {
                            preview.forEachIndexed { idx, session ->
                                SessionRow(
                                    session = session,
                                    shape = connectedItemShape(idx, preview.size),
                                    timeRange = DateUtils.formatDateRange(
                                        context,
                                        session.startMs,
                                        session.endMs,
                                        DateUtils.FORMAT_SHOW_TIME,
                                    ),
                                )
                            }
                        }
                    }
                }
            } else {
                if (stats.sessions.isEmpty()) {
                    item(key = "empty_sessions") {
                        ExpressiveCard {
                            Text(
                                text = "No Doze cycles yet",
                                style = MaterialTheme.typography.titleSmallEmphasized,
                            )
                            Text(
                                text = "Once your phone enters Deep Doze unplugged, every sleep cycle and maintenance window will be logged here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    grouped.forEach { (dayLabel, daySessions) ->
                        item(key = "day_$dayLabel") {
                            ExpressiveSectionHeader(title = dayLabel)
                        }
                        item(key = "group_$dayLabel") {
                            ConnectedGroup {
                                daySessions.forEachIndexed { idx, session ->
                                    SessionRow(
                                        session = session,
                                        shape = connectedItemShape(idx, daySessions.size),
                                        timeRange = DateUtils.formatDateRange(
                                            context,
                                            session.startMs,
                                            session.endMs,
                                            DateUtils.FORMAT_SHOW_TIME,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Clear Doze stats?", style = MaterialTheme.typography.titleLargeEmphasized) },
            text = { Text("This deletes all recorded Doze session history from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearStats()
                    },
                    shape = CircleShape,
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }, shape = CircleShape) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Reading Battery Stats", style = MaterialTheme.typography.titleLargeEmphasized) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Green check: Standby drain stayed low during that Doze cycle (roughly 1% per hour or less).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Amber triangle: Higher than expected standby drain — usually caused by a whitelisted app, poor cellular signal, or frequent wakeups.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Maintenance sessions are brief windows where Android wakes up to sync messages and deferred jobs before returning to sleep.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showInfoDialog = false }, shape = CircleShape) {
                    Text("Got it")
                }
            },
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = AppTheme.text.metric,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SessionRow(
    session: DozeSessionItem,
    shape: RoundedCornerShape,
    timeRange: String,
) {
    val durationMs = (session.endMs - session.startMs).coerceAtLeast(0L)
    val durationHours = durationMs / 3_600_000.0
    val highDrain = if (durationHours >= 0.25) (session.drainPercent / durationHours) > 2.0 else session.drainPercent > 2
    val status = if (highDrain) ExpressiveStatus.Warning else ExpressiveStatus.Success

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusShape(
                status = status,
                size = 24.dp,
                description = if (highDrain) "High drain" else "Healthy drain",
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (session.maintenance) "Maintenance · $timeRange" else timeRange,
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Duration: ${formatDurationShort(durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpressivePillBadge(
                text = if (session.drainPercent <= 0) "0%" else "-${session.drainPercent}%",
                containerColor = if (highDrain) AppTheme.status.warningContainer else AppTheme.status.successContainer,
                contentColor = if (highDrain) AppTheme.status.onWarningContainer else AppTheme.status.onSuccessContainer,
            )
        }
    }
}

private fun formatDurationShort(ms: Long): String {
    val totalMin = (ms / 60_000L).coerceAtLeast(0L)
    val days = totalMin / (24 * 60)
    val hours = (totalMin % (24 * 60)) / 60
    val mins = totalMin % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins}m"
        totalMin > 0 -> "${mins}m"
        ms > 0 -> "< 1m"
        else -> "0m"
    }
}
