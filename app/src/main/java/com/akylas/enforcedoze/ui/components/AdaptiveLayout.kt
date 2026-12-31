package com.akylas.enforcedoze.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion

/** Centers single-pane screen content and caps reading width at [AppSpacing.SinglePaneMaxWidth]. */
@Composable
fun AdaptiveContentBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.widthIn(max = AppSpacing.SinglePaneMaxWidth).fillMaxWidth()) {
            content()
        }
    }
}

/**
 * Full-width [AppSpacing.PrimaryActionHeight] pill CTA paired with a secondary rounded-square icon
 * button (my-designs/android.md § 8.6). Tightens corners on press with spring feedback.
 */
@Composable
fun ExpressivePrimaryActionFooter(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    secondaryIcon: ImageVector,
    secondaryContentDescription: String,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    primaryEnabled: Boolean = true,
    primaryContainerColor: Color = MaterialTheme.colorScheme.primary,
    primaryContentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val reducedMotion = LocalReducedMotion.current
    val primaryInteraction = remember { MutableInteractionSource() }
    val primaryPressed by primaryInteraction.collectIsPressedAsState()
    val primaryRadius by animateDpAsState(
        targetValue = if (primaryPressed) 14.dp else 28.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "primaryActionRadius",
    )
    val primaryScale by animateFloatAsState(
        targetValue = if (primaryPressed && !reducedMotion) 0.97f else 1f,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "primaryActionScale",
    )

    val secondaryInteraction = remember { MutableInteractionSource() }
    val secondaryPressed by secondaryInteraction.collectIsPressedAsState()
    val secondaryRadius by animateDpAsState(
        targetValue = if (secondaryPressed) 28.dp else 20.dp,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "secondaryActionRadius",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.InlineGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onPrimaryClick,
            enabled = primaryEnabled,
            interactionSource = primaryInteraction,
            shape = RoundedCornerShape(primaryRadius),
            color = if (primaryEnabled) primaryContainerColor else MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = if (primaryEnabled) primaryContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .height(AppSpacing.PrimaryActionHeight)
                .graphicsLayer {
                    scaleX = primaryScale
                    scaleY = primaryScale
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = primaryIcon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(AppSpacing.InlineGap))
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Surface(
            onClick = onSecondaryClick,
            interactionSource = secondaryInteraction,
            shape = RoundedCornerShape(secondaryRadius),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(AppSpacing.PrimaryActionHeight),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = secondaryIcon,
                    contentDescription = secondaryContentDescription,
                    modifier = Modifier.size(AppSpacing.IconWellGlyph),
                )
            }
        }
    }
}
