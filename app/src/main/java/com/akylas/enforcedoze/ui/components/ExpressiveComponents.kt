package com.akylas.enforcedoze.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.theme.AppTheme
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion

/**
 * Material 3 semantic safety/warning levels (fixed Green / Yellow / Red across all wallpaper themes).
 */
enum class RiskLevel(val defaultLabel: String) {
    SAFE("SAFE"),
    CAUTION("CAUTION"),
    HIGH_RISK("HIGH RISK"),
}

@Composable
fun riskLevelColors(level: RiskLevel): Triple<Color, Color, Color> {
    val s = AppTheme.status
    return when (level) {
        RiskLevel.SAFE -> Triple(s.successContainer, s.onSuccessContainer, s.success)
        RiskLevel.CAUTION -> Triple(s.warningContainer, s.onWarningContainer, s.warning)
        RiskLevel.HIGH_RISK -> Triple(s.dangerContainer, s.onDangerContainer, s.danger)
    }
}

fun riskLevelIcon(level: RiskLevel): ImageVector = when (level) {
    RiskLevel.SAFE -> Icons.Rounded.CheckCircle
    RiskLevel.CAUTION -> Icons.Rounded.WarningAmber
    RiskLevel.HIGH_RISK -> Icons.Rounded.Error
}

@Composable
fun RiskLevelPill(
    level: RiskLevel,
    label: String = level.defaultLabel,
    modifier: Modifier = Modifier,
) {
    val (container, onContainer, accent) = riskLevelColors(level)
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = container,
        contentColor = onContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = riskLevelIcon(level),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmallEmphasized,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiskLegendCard(modifier: Modifier = Modifier) {
    ExpressiveCard(modifier = modifier) {
        Text(
            text = "Safety & Warning Levels",
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RiskLevelPill(RiskLevel.SAFE, "SAFE · Recommended")
            RiskLevelPill(RiskLevel.CAUTION, "CAUTION · Trade-offs")
            RiskLevelPill(RiskLevel.HIGH_RISK, "HIGH RISK · May Disrupt")
        }
        Text(
            text = "Green options are safe for daily use (including Pixel screen-off fingerprint). Yellow options trade convenience for extra battery savings. Red options can block calls, sensors, biometrics, or apps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AdaptiveContentBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
            content()
        }
    }
}

@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    containerColor: Color = if (highlighted) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    },
    borderColor: Color = if (highlighted) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    },
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
fun ExpressiveSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ExpressivePillBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmallEmphasized,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ExpressiveToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    enabled: Boolean = true,
    riskLevel: RiskLevel? = null,
    riskLabel: String? = null,
    badge: String? = null,
    warningNote: String? = null,
    noteLevel: RiskLevel = riskLevel ?: RiskLevel.CAUTION,
) {
    val reducedMotion = LocalReducedMotion.current
    val riskColors = riskLevel?.let { riskLevelColors(it) }
    val activeBorder = when {
        checked && enabled && riskColors != null -> riskColors.third.copy(alpha = 0.50f)
        checked && enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        riskLevel == RiskLevel.HIGH_RISK && enabled -> AppTheme.status.danger.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
    }
    val targetIconContainer = when {
        checked && enabled && riskColors != null -> riskColors.first
        checked && enabled -> MaterialTheme.colorScheme.primaryContainer
        riskColors != null -> riskColors.first.copy(alpha = 0.52f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val iconContainer by animateColorAsState(
        targetValue = targetIconContainer,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "toggleIconContainer",
    )
    val iconTint = when {
        checked && enabled && riskColors != null -> riskColors.second
        checked && enabled -> MaterialTheme.colorScheme.onPrimaryContainer
        riskColors != null -> riskColors.third
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    // my-designs § 8.7: 42dp icon well rounds into a full circle (21dp) when checked while glyph stays stationary
    val iconWellRadius by animateDpAsState(
        targetValue = if (checked && enabled) 21.dp else 15.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "toggleIconWellRadius",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.52f),
        shape = shape,
        color = if (checked && enabled) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(1.dp, activeBorder),
    ) {
        Column(
            modifier = Modifier
                .clip(shape)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(iconWellRadius))
                        .background(iconContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (riskLevel != null || badge != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (riskLevel != null) {
                                RiskLevelPill(
                                    level = riskLevel,
                                    label = riskLabel ?: riskLevel.defaultLabel,
                                )
                            }
                            if (badge != null) {
                                ExpressivePillBadge(
                                    text = badge,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Single toggle target on the parent row per my-designs § 8.7
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                )
            }

            if (!warningNote.isNullOrBlank()) {
                InlineNoteBanner(
                    text = warningNote,
                    level = noteLevel,
                )
            }
        }
    }
}

@Composable
fun ExpressiveActionRow(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    enabled: Boolean = true,
    riskLevel: RiskLevel? = null,
    riskLabel: String? = null,
    valueText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val riskColors = riskLevel?.let { riskLevelColors(it) }
    val iconContainer = riskColors?.first?.copy(alpha = 0.65f)
        ?: MaterialTheme.colorScheme.surfaceContainerHighest
    val iconTint = riskColors?.third ?: MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (riskLevel == RiskLevel.HIGH_RISK && enabled) {
        AppTheme.status.danger.copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.52f),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(iconContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (riskLevel != null) {
                    RiskLevelPill(
                        level = riskLevel,
                        label = riskLabel ?: riskLevel.defaultLabel,
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!valueText.isNullOrBlank()) {
                    Text(
                        text = valueText,
                        style = AppTheme.text.mono,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (trailing != null) {
                trailing()
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun InlineNoteBanner(
    text: String,
    level: RiskLevel = RiskLevel.CAUTION,
    modifier: Modifier = Modifier,
) {
    val (container, content, accent) = riskLevelColors(level)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = riskLevelIcon(level),
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(17.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun ExpressiveSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        singleLine = true,
        shape = CircleShape,
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
        ),
    )
}
