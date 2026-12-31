package com.akylas.enforcedoze.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.DozeTunableSpec
import com.akylas.enforcedoze.DozeTunablesCatalog
import com.akylas.enforcedoze.TunableCategory
import com.akylas.enforcedoze.TunableUnit
import com.akylas.enforcedoze.ui.EnforceDozeUiState
import com.akylas.enforcedoze.ui.components.AdaptiveContentBox
import com.akylas.enforcedoze.ui.components.ConnectedGroup
import com.akylas.enforcedoze.ui.components.ExpressiveHeroWithFloatingTabs
import com.akylas.enforcedoze.ui.components.ExpressivePrimaryActionFooter
import com.akylas.enforcedoze.ui.components.ExpressiveSectionHeader
import com.akylas.enforcedoze.ui.components.HeroSceneStyle
import com.akylas.enforcedoze.ui.components.InlineNoteBanner
import com.akylas.enforcedoze.ui.components.RiskLevel
import com.akylas.enforcedoze.ui.components.RiskLevelPill
import com.akylas.enforcedoze.ui.components.connectedItemShape
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme

/** Editor for Android Light and Deep Doze `device_config device_idle` constants. */
@Composable
fun DozeTunablesScreen(
    uiState: EnforceDozeUiState,
    listState: LazyListState,
    onUpdateTunable: (String, String) -> Unit,
    onApplyTunables: () -> Unit,
    onResetDefaults: () -> Unit,
    buildAdbCommand: () -> String,
    onCopied: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var editingSpec by remember { mutableStateOf<DozeTunableSpec?>(null) }

    val modifiedCount = remember(uiState.tunablesValues) {
        DozeTunablesCatalog.all.count { spec ->
            (uiState.tunablesValues[spec.key] ?: spec.defaultValue) != spec.defaultValue
        }
    }

    val lightSpecs = remember { DozeTunablesCatalog.all.filter { it.category == TunableCategory.LIGHT } }
    val deepSpecs = remember { DozeTunablesCatalog.all.filter { it.category == TunableCategory.DEEP } }

    AdaptiveContentBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = AppSpacing.ScreenTop,
                bottom = AppSpacing.ScreenBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
        ) {
            item(key = "tunables_hero") {
                ExpressiveHeroWithFloatingTabs(
                    kicker = "Custom Doze timers",
                    metric = modifiedCount.toString(),
                    unit = "of ${DozeTunablesCatalog.all.size}",
                    detail = when (selectedTab) {
                        1 -> "Light Doze · ${lightSpecs.size} keys"
                        2 -> "Deep Doze · ${deepSpecs.size} keys"
                        else -> "device_config device_idle"
                    },
                    badgeIcon = Icons.Rounded.Tune,
                    badgePolygon = MaterialShapes.SoftBurst,
                    sceneStyle = HeroSceneStyle.TUNABLE_RIDGE,
                    isHeroHighlighted = true,
                    tabs = listOf("All", "Light", "Deep"),
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    modifier = Modifier.padding(bottom = AppSpacing.HeroToContent - AppSpacing.ItemGap),
                )
            }

            if (!uiState.hasPrivilegedAccess) {
                item(key = "tunables_priv_banner") {
                    InlineNoteBanner(
                        text = "Porter or Root is not connected. Edit values here and copy the ADB command to apply them.",
                        level = RiskLevel.CAUTION,
                    )
                }
            }

            item(key = "tunables_footer") {
                ExpressivePrimaryActionFooter(
                    primaryLabel = if (uiState.hasPrivilegedAccess) "Apply Tunables Now" else "Copy ADB Command",
                    primaryIcon = if (uiState.hasPrivilegedAccess) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    onPrimaryClick = {
                        if (uiState.hasPrivilegedAccess) {
                            onApplyTunables()
                        } else {
                            val cmd = buildAdbCommand()
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Doze tunables ADB command", cmd))
                            onCopied("ADB tunables command copied")
                        }
                    },
                    secondaryIcon = Icons.Rounded.RestartAlt,
                    secondaryContentDescription = "Reset tunables to Android defaults",
                    onSecondaryClick = onResetDefaults,
                )
            }

            if (selectedTab == 0 || selectedTab == 1) {
                item(key = "cat_light") {
                    ExpressiveSectionHeader(
                        title = "Light Doze Tunables",
                        subtitle = "Quick light-sleep cycles and brief sync maintenance budgets.",
                    )
                }
                item(key = "group_light") {
                    ConnectedGroup {
                        lightSpecs.forEachIndexed { idx, spec ->
                            TunableRow(
                                spec = spec,
                                shape = connectedItemShape(idx, lightSpecs.size),
                                currentValue = uiState.tunablesValues[spec.key] ?: spec.defaultValue,
                                onClick = { editingSpec = spec },
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0 || selectedTab == 2) {
                item(key = "cat_deep") {
                    ExpressiveSectionHeader(
                        title = "Deep Doze Tunables",
                        subtitle = "Stationary sensing, deep sleep intervals, and app wake windows.",
                    )
                }
                item(key = "group_deep") {
                    ConnectedGroup {
                        deepSpecs.forEachIndexed { idx, spec ->
                            TunableRow(
                                spec = spec,
                                shape = connectedItemShape(idx, deepSpecs.size),
                                currentValue = uiState.tunablesValues[spec.key] ?: spec.defaultValue,
                                onClick = { editingSpec = spec },
                            )
                        }
                    }
                }
            }
        }
    }

    val activeSpec = editingSpec
    if (activeSpec != null) {
        val initial = uiState.tunablesValues[activeSpec.key] ?: activeSpec.defaultValue
        var input by remember(activeSpec.key) { mutableStateOf(initial) }
        val unitPrompt = when (activeSpec.unit) {
            TunableUnit.MILLISECONDS -> "Value in milliseconds (e.g. 60000 = 1 min)"
            TunableUnit.MULTIPLIER -> "Multiplier (e.g. 2.0)"
            TunableUnit.METERS -> "Distance in meters (e.g. 20)"
        }
        AlertDialog(
            onDismissRequest = { editingSpec = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(activeSpec.humanTitle, style = MaterialTheme.typography.titleLargeEmphasized) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = activeSpec.humanDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Key: ${activeSpec.key} · Default: ${activeSpec.formatHumanValue(activeSpec.defaultValue)}",
                        style = AppTheme.text.packageId,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text(unitPrompt) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (activeSpec.unit == TunableUnit.MULTIPLIER) {
                                KeyboardType.Decimal
                            } else {
                                KeyboardType.Number
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateTunable(activeSpec.key, input)
                        editingSpec = null
                    },
                    shape = CircleShape,
                ) {
                    Text("Save", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSpec = null }, shape = CircleShape) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun TunableRow(
    spec: DozeTunableSpec,
    shape: RoundedCornerShape,
    currentValue: String,
    onClick: () -> Unit,
) {
    val isModified = currentValue != spec.defaultValue
    val numericCurrent = currentValue.toDoubleOrNull()
    val numericDefault = spec.defaultValue.toDoubleOrNull()
    val isAggressive = isModified && numericCurrent != null && numericDefault != null &&
        (numericCurrent <= 0.0 || (numericDefault > 0.0 && numericCurrent < numericDefault * 0.25))

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = AppSpacing.RowPaddingHorizontal,
                vertical = AppSpacing.RowPaddingVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            ) {
                Text(
                    text = spec.humanTitle,
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isModified) {
                    RiskLevelPill(
                        level = if (isAggressive) RiskLevel.HIGH_RISK else RiskLevel.CAUTION,
                        label = if (isAggressive) "AGGRESSIVE" else "CUSTOM",
                    )
                }
            }
            Text(
                text = spec.humanDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = spec.key,
                    style = AppTheme.text.packageId,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = spec.formatHumanValue(currentValue),
                    style = AppTheme.text.mono,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
