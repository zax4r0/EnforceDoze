package com.akylas.enforcedoze.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme

/** Fixed semantic safety/warning levels across all wallpaper themes. */
enum class RiskLevel(val defaultLabel: String) {
    SAFE("SAFE"),
    CAUTION("CAUTION"),
    HIGH_RISK("HIGH RISK"),
}

/** Returns `(container, onContainer, accent)` colors for [level]. */
@Composable
fun riskLevelColors(level: RiskLevel): Triple<Color, Color, Color> {
    val s = AppTheme.status
    return when (level) {
        RiskLevel.SAFE -> Triple(s.successContainer, s.onSuccessContainer, s.success)
        RiskLevel.CAUTION -> Triple(s.warningContainer, s.onWarningContainer, s.warning)
        RiskLevel.HIGH_RISK -> Triple(s.dangerContainer, s.onDangerContainer, s.danger)
    }
}

/** Returns the rounded icon corresponding to [level]. */
fun riskLevelIcon(level: RiskLevel): ImageVector = when (level) {
    RiskLevel.SAFE -> Icons.Rounded.CheckCircle
    RiskLevel.CAUTION -> Icons.Rounded.WarningAmber
    RiskLevel.HIGH_RISK -> Icons.Rounded.Error
}

/**
 * Compact borderless semantic status pill. Use sparingly for non-default or attention states
 * (`CAUTION`, `HIGH RISK`, `CUSTOM`, `ACTIVE`); do not spam green `SAFE` pills on normal rows.
 */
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

/** Compact borderless label pill for TopAppBar status or metadata tags. */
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
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** Legend explaining semantic attention levels shown on advanced settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiskLegendCard(modifier: Modifier = Modifier) {
    ExpressiveCard(modifier = modifier) {
        Text(
            text = "Warning Badges",
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
        ) {
            RiskLevelPill(RiskLevel.CAUTION, "CAUTION · Trade-offs")
            RiskLevelPill(RiskLevel.HIGH_RISK, "HIGH RISK · May Disrupt")
        }
        Text(
            text = "Unbadged rows are safe for daily use (including Pixel screen-off fingerprint). Yellow options trade convenience for extra savings; red options can block calls, sensors, biometrics, or apps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Inline semantic callout banner. Uses pure tonal fill for `SAFE`/`CAUTION`, and reserves a
 * subtle `1.dp` border strictly for standalone `HIGH_RISK` warning callouts (android.md § 1.2).
 */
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
        border = if (level == RiskLevel.HIGH_RISK) {
            BorderStroke(1.dp, accent.copy(alpha = 0.35f))
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
        ) {
            Icon(
                imageVector = riskLevelIcon(level),
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
