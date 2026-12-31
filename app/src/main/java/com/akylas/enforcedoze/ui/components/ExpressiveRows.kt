package com.akylas.enforcedoze.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion

/**
 * Uniform leading icon well across all list, toggle, action, and permission rows (android.md § 5.2).
 * Morphs from [AppSpacing.IconWellCornerInactive] (`14.dp`) when inactive to a circle (`20.dp`)
 * when [active].
 */
@Composable
fun IconWell(
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    inactiveContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    inactiveContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val reducedMotion = LocalReducedMotion.current
    val cornerRadius by animateDpAsState(
        targetValue = if (active && enabled) AppSpacing.IconWellSize / 2 else AppSpacing.IconWellCornerInactive,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "iconWellRadius",
    )
    val containerColor by animateColorAsState(
        targetValue = if (active && enabled) activeContainerColor else inactiveContainerColor,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "iconWellContainer",
    )
    val contentTint = if (active && enabled) activeContentColor else inactiveContentColor

    Box(
        modifier = modifier
            .size(AppSpacing.IconWellSize)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(AppSpacing.IconWellGlyph),
        )
    }
}

/** Borderless tonal card following my-designs/android.md § 8.2. */
@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    containerColor: Color = if (highlighted) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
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
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.ItemGap),
                content = content,
            )
        }
    }
}

/**
 * Borderless tonal switch row inside a [ConnectedGroup] (android.md § 8.2 / § 8.7).
 * Uses a single toggle target on the entire row and suppresses green `SAFE` pill spam.
 */
@Composable
fun ExpressiveToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    enabled: Boolean = true,
    riskLevel: RiskLevel? = null,
    riskLabel: String? = null,
    badge: String? = null,
    warningNote: String? = null,
    noteLevel: RiskLevel = riskLevel ?: RiskLevel.CAUTION,
) {
    val attentionLevel = riskLevel?.takeIf { it != RiskLevel.SAFE }
    val riskColors = attentionLevel?.let { riskLevelColors(it) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.52f),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                .padding(
                    horizontal = AppSpacing.RowPaddingHorizontal,
                    vertical = AppSpacing.RowPaddingVertical,
                ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = AppSpacing.RowMinHeight - AppSpacing.RowPaddingVertical * 2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconWell(
                    icon = icon,
                    active = checked,
                    enabled = enabled,
                    activeContainerColor = riskColors?.first ?: MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = riskColors?.second ?: MaterialTheme.colorScheme.onPrimaryContainer,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (attentionLevel != null || badge != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (attentionLevel != null) {
                                RiskLevelPill(
                                    level = attentionLevel,
                                    label = riskLabel ?: attentionLevel.defaultLabel,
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Single toggle target lives on the parent row (android.md § 8.7).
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

/**
 * Borderless tonal navigation/action row inside a [ConnectedGroup] (android.md § 8.2).
 * Suppresses green `SAFE` pills to keep lists calm and scannable.
 */
@Composable
fun ExpressiveActionRow(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    enabled: Boolean = true,
    riskLevel: RiskLevel? = null,
    riskLabel: String? = null,
    valueText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val attentionLevel = riskLevel?.takeIf { it != RiskLevel.SAFE }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.52f),
        shape = shape,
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
                icon = icon,
                active = false,
                enabled = enabled,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (attentionLevel != null) {
                    RiskLevelPill(
                        level = attentionLevel,
                        label = riskLabel ?: attentionLevel.defaultLabel,
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!valueText.isNullOrBlank()) {
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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

/**
 * Horizontal [ConnectedRow] mini stat strip (`3.dp` gap, zero border, `24dp/6dp` corners).
 */
@Composable
fun MetricStatStrip(
    stats: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    ConnectedRow(modifier = modifier) {
        stats.forEachIndexed { index, (label, value) ->
            Surface(
                modifier = Modifier.weight(1f),
                shape = connectedHorizontalItemShape(index, stats.size),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLargeEmphasized.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
