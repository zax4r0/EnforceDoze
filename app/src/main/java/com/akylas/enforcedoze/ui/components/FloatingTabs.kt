package com.akylas.enforcedoze.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion

/**
 * Overlapping Material 3 Expressive floating tab capsule (my-designs/android.md § 8.5).
 * Uses `surfaceContainerHigh` in dark mode (`surface` in light mode) with shadow and tonal
 * elevation so it floats cleanly above AMOLED/dark backgrounds without a boxy border.
 */
@Composable
fun FloatingTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (labels.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val fontScale = LocalDensity.current.fontScale
    val capsuleColor = if (AppTheme.isDarkTheme) colors.surfaceContainerHigh else colors.surface

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = capsuleColor,
        shadowElevation = 4.dp,
        tonalElevation = 3.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.FloatingTabInset),
        ) {
            val tightSpace = fontScale >= 1.3f || (labels.size >= 4 && maxWidth < 300.dp)
            if (tightSpace) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = selected.coerceIn(0, labels.lastIndex),
                    containerColor = Color.Transparent,
                    edgePadding = 4.dp,
                    divider = {},
                ) {
                    labels.forEachIndexed { index, title ->
                        val isSelected = index == selected
                        Tab(
                            selected = isSelected,
                            onClick = { if (!isSelected) onSelect(index) },
                            modifier = Modifier
                                .heightIn(min = AppSpacing.TouchTargetMin)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.primary else Color.Transparent),
                            selectedContentColor = colors.onPrimary,
                            unselectedContentColor = colors.onSurface,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                modifier = Modifier.padding(horizontal = 14.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                val slotWidth = maxWidth / labels.size
                val targetX = slotWidth * selected.coerceIn(0, labels.lastIndex)
                val indicatorX by animateDpAsState(
                    targetValue = targetX,
                    animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "floatingTabIndicatorX",
                )

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape),
                ) {
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorX)
                            .width(slotWidth)
                            .fillMaxHeight()
                            .background(colors.primary, CircleShape),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                ) {
                    labels.forEachIndexed { index, title ->
                        val isSelected = index == selected
                        val labelColor by animateColorAsState(
                            targetValue = if (isSelected) colors.onPrimary else colors.onSurface,
                            animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "floatingTabTextColor",
                        )
                        Tab(
                            selected = isSelected,
                            onClick = { if (!isSelected) onSelect(index) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = AppSpacing.TouchTargetMin)
                                .clip(CircleShape),
                            selectedContentColor = labelColor,
                            unselectedContentColor = labelColor,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
