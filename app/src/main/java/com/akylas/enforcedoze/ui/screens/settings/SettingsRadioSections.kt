package com.akylas.enforcedoze.ui.screens.settings

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.AppSettingsSnapshot
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveCard
import com.akylas.enforcedoze.ui.components.ExpressiveSectionHeader
import com.akylas.enforcedoze.ui.components.ExpressiveToggleRow
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.RiskLevelPill
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme
import kotlin.math.roundToInt

/** Radio automation toggles, Doze enter delay slider, and custom active schedules. */
@OptIn(ExperimentalLayoutApi::class)
internal fun LazyListScope.settingsRadioItems(
    context: Context,
    settings: AppSettingsSnapshot,
    priv: Boolean,
    hasFingerprint: Boolean,
    isPixel: Boolean,
    onSetBoolPref: (String, Boolean) -> Unit,
    onSetDelay: (Int) -> Unit,
    onAddCustomPeriod: (Int, Int, Int, Int) -> Unit,
    onRemoveCustomPeriod: (String) -> Unit,
) {
    val s = settings

    item(key = "sec_radios") {
        ExpressiveSectionHeader(
            title = "Radios & Power Controls",
            subtitle = if (priv) {
                "Any radio turned off in Doze restores automatically on wake."
            } else {
                "Connect Porter or Root to unlock radio automation."
            },
        )
    }
    if (!priv) {
        item(key = "priv_banner") {
            InlineNoteBanner(
                text = "Connect Porter (recommended) or Root to enable radio and Battery Saver toggles.",
                level = RiskLevel.CAUTION,
            )
        }
    }
    item(key = "group_radios") {
        ConnectedGroup {
            ExpressiveToggleRow(
                title = "Turn off Wi-Fi in Doze",
                description = "Switches Wi-Fi off while dozing and restores it automatically on wake.",
                checked = s.turnOffWiFiInDoze,
                onCheckedChange = { onSetBoolPref("turnOffWiFiInDoze", it) },
                icon = Icons.Rounded.WifiOff,
                enabled = priv,
                riskLevel = RiskLevel.CAUTION,
                shape = connectedItemShape(0, 6),
                warningNote = if (s.turnOffWiFiInDoze) {
                    "Wi-Fi-only notifications wait for maintenance windows or wake."
                } else null,
                noteLevel = RiskLevel.CAUTION,
            )
            ExpressiveToggleRow(
                title = "Turn off mobile data in Doze",
                description = "Disables cellular data while dozing and re-enables on wake.",
                checked = s.turnOffDataInDoze,
                onCheckedChange = { onSetBoolPref("turnOffDataInDoze", it) },
                icon = Icons.Rounded.SignalCellularOff,
                enabled = priv,
                riskLevel = RiskLevel.CAUTION,
                shape = connectedItemShape(1, 6),
                warningNote = if (s.turnOffDataInDoze) {
                    "Data messages pause during Doze; calls and SMS still arrive."
                } else null,
                noteLevel = RiskLevel.CAUTION,
            )
            ExpressiveToggleRow(
                title = "Turn on Airplane mode in Doze",
                description = "Cuts all wireless radios during Doze for extreme overnight savings.",
                checked = s.turnOnAirplaneInDoze,
                onCheckedChange = { onSetBoolPref("turnOnAirplaneInDoze", it) },
                icon = Icons.Rounded.AirplanemodeActive,
                enabled = priv,
                riskLevel = RiskLevel.HIGH_RISK,
                shape = connectedItemShape(2, 6),
                warningNote = "Incoming calls, SMS, and alerts cannot arrive while screen is off.",
                noteLevel = RiskLevel.HIGH_RISK,
            )
            ExpressiveToggleRow(
                title = "Turn off Bluetooth in Doze",
                description = "Restores on wake. Keep OFF if you wear a watch or earbuds.",
                checked = s.turnOffBluetoothInDoze,
                onCheckedChange = { onSetBoolPref("turnOffBluetoothInDoze", it) },
                icon = Icons.Rounded.BluetoothDisabled,
                enabled = priv,
                riskLevel = RiskLevel.CAUTION,
                shape = connectedItemShape(3, 6),
                warningNote = if (s.turnOffBluetoothInDoze) {
                    "Disconnects smartwatches, trackers, and wireless earbuds."
                } else null,
                noteLevel = RiskLevel.CAUTION,
            )
            ExpressiveToggleRow(
                title = "Turn off Location / GPS in Doze",
                description = "Disables system location while dozing and restores on wake.",
                checked = s.turnOffGPSInDoze,
                onCheckedChange = { onSetBoolPref("turnOffGPSInDoze", it) },
                icon = Icons.Rounded.LocationOff,
                enabled = priv,
                riskLevel = RiskLevel.CAUTION,
                shape = connectedItemShape(4, 6),
                warningNote = if (s.turnOffGPSInDoze) {
                    "Pauses Find My Device, geofences, and background navigation."
                } else null,
                noteLevel = RiskLevel.CAUTION,
            )
            ExpressiveToggleRow(
                title = "Turn on Battery Saver in Doze",
                description = "Enables Android Battery Saver while screen-off and restores on wake.",
                checked = s.turnOnBatterySaverInDoze,
                onCheckedChange = { onSetBoolPref("turnOnBatterySaverInDoze", it) },
                icon = Icons.Rounded.BatterySaver,
                enabled = priv,
                riskLevel = if (isPixel) RiskLevel.HIGH_RISK else RiskLevel.CAUTION,
                shape = connectedItemShape(5, 6),
                warningNote = if (isPixel) {
                    "Battery Saver turns off AOD and can slow screen-off fingerprint."
                } else null,
                noteLevel = if (isPixel) RiskLevel.HIGH_RISK else RiskLevel.CAUTION,
            )
        }
    }

    item(key = "sec_sched") {
        ExpressiveSectionHeader(
            title = "Scheduling & Delay",
            subtitle = "Set how soon Doze starts after screen-off and optional active windows.",
        )
    }
    item(key = "sched_delay") {
        val delaySec = s.dozeEnterDelaySeconds
        val delayHuman = when {
            delaySec == 0 -> "0s"
            delaySec < 60 -> "${delaySec}s"
            delaySec % 60 == 0 -> "${delaySec / 60} min"
            else -> "${delaySec / 60}m ${delaySec % 60}s"
        }
        val delayRisk = when {
            delaySec == 0 && hasFingerprint -> RiskLevel.HIGH_RISK
            delaySec >= 300 -> RiskLevel.CAUTION
            else -> null
        }
        ExpressiveCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                ) {
                    Text("Doze enter delay", style = MaterialTheme.typography.bodyLargeEmphasized)
                    if (delayRisk != null) {
                        RiskLevelPill(
                            level = delayRisk,
                            label = if (delayRisk == RiskLevel.HIGH_RISK) "FINGERPRINT RISK" else "LONG DELAY",
                        )
                    }
                    Text(
                        text = "Wait time after screen-off. 15–30s lets AOD and fingerprint settle.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(delayHuman, style = AppTheme.text.metric, color = MaterialTheme.colorScheme.primary)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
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
                    text = "0s delay can break Pixel screen-off fingerprint unlock. Use 15–30s.",
                    level = RiskLevel.HIGH_RISK,
                )
            } else if (delaySec >= 300) {
                InlineNoteBanner(
                    text = "Delays of 5+ minutes reduce savings during short screen-off intervals.",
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
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Custom active periods", style = MaterialTheme.typography.bodyLargeEmphasized)
                    Text(
                        text = if (s.customDozePeriods.isEmpty()) {
                            "No schedule set — runs on every screen-off."
                        } else {
                            "Active only during the windows below."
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
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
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
