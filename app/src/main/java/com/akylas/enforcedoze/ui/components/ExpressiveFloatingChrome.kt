package com.akylas.enforcedoze.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion

enum class HeroSceneStyle {
    FOCUS_NIGHT,
    SIGNAL_WAVES,
    BATTERY_PEAKS,
    TUNABLE_RIDGE,
}

/**
 * Material 3 Expressive connected surface corner geometry (my-designs § 8.7):
 * - Single item: 24dp all corners
 * - First item: 24dp top, 6dp bottom
 * - Middle items: 6dp all corners
 * - Last item: 6dp top, 24dp bottom
 */
fun connectedItemShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

/**
 * Vertical stack of connected preference/action cards with the spec'd 3dp internal gap.
 */
@Composable
fun ConnectedGroup(
    modifier: Modifier = Modifier,
    gap: Dp = 3.dp,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        content()
    }
}

/**
 * Expressive hero card with decorative layered rolling hills, warm scalloped badge,
 * tabular headline metric, and an overlapping floating tab capsule (my-designs §§ 8.5, 8.7).
 */
@Composable
fun ExpressiveHeroWithFloatingTabs(
    kicker: String,
    metric: String,
    unit: String = "",
    detail: String,
    badgeIcon: ImageVector,
    badgePolygon: RoundedPolygon = MaterialShapes.Cookie12Sided,
    sceneStyle: HeroSceneStyle = HeroSceneStyle.FOCUS_NIGHT,
    isHeroHighlighted: Boolean = true,
    tabs: List<String>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    badgeAnimationKey: Any = selectedTab,
    badgeContainerColor: Color? = null,
    badgeContentColor: Color? = null,
) {
    val colors = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val fontScale = LocalDensity.current.fontScale
    val useLargeTextLayout = fontScale >= 1.3f

    // Rich tonal sky & layered hill ramp harmonized with Material You + dark/AMOLED themes
    val skyColor = if (isHeroHighlighted) {
        lerp(colors.primaryContainer, colors.surfaceContainerHigh, 0.12f)
    } else {
        colors.surfaceContainerHigh
    }
    val farHill = if (isHeroHighlighted) {
        lerp(colors.primaryContainer, colors.primary, 0.24f)
    } else {
        lerp(colors.surfaceContainerHigh, colors.outline, 0.20f)
    }
    val nearHill = if (isHeroHighlighted) {
        lerp(colors.primaryContainer, colors.primary, 0.44f)
    } else {
        lerp(colors.surfaceContainerHigh, colors.outline, 0.34f)
    }
    val frontHill = if (isHeroHighlighted) {
        lerp(colors.primaryContainer, colors.primary, 0.68f)
    } else {
        lerp(colors.surfaceContainerHighest, colors.outline, 0.48f)
    }
    val sparkleColor = badgeContainerColor ?: Color(0xFFFFE096)
    val badgeInk = badgeContentColor ?: Color(0xFF332610)
    val heroTextColor = if (isHeroHighlighted) colors.onPrimaryContainer else colors.onSurface

    // One-shot spring pop when switching tabs or toggling key state (disabled under reduced motion)
    val badgeScale = remember { Animatable(1f) }
    val badgeRotation = remember { Animatable(0f) }
    LaunchedEffect(badgeAnimationKey, reducedMotion) {
        if (reducedMotion) {
            badgeScale.snapTo(1f)
            badgeRotation.snapTo(0f)
        } else {
            badgeScale.snapTo(0.76f)
            badgeRotation.snapTo(-24f)
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 360f),
            )
            badgeRotation.snapTo(0f)
        }
    }
    LaunchedEffect(badgeAnimationKey, reducedMotion) {
        if (!reducedMotion) {
            badgeRotation.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 320f),
            )
        }
    }

    val overlapDp = if (tabs.isNotEmpty() && !useLargeTextLayout) 28.dp else 0.dp
    val bottomPaddingReserve = if (tabs.isNotEmpty() && !useLargeTextLayout) 40.dp else 22.dp

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Hero card (reserves overlap space in layout via padding(bottom = overlapDp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = overlapDp),
                shape = RoundedCornerShape(30.dp),
                color = skyColor,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isHeroHighlighted) {
                        colors.primary.copy(alpha = 0.18f)
                    } else {
                        colors.outlineVariant.copy(alpha = 0.35f)
                    },
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (useLargeTextLayout) 172.dp else 206.dp),
                ) {
                    // Decorative landscape strictly outside the accessibility tree (my-designs § 8.7)
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                            .clearAndSetSemantics {},
                    ) {
                        drawHeroLandscape(
                            style = sceneStyle,
                            farHill = farHill,
                            nearHill = nearHill,
                            frontHill = frontHill,
                            sparkle = sparkleColor,
                        )
                    }

                    // Foreground content
                    if (!useLargeTextLayout) {
                        // Decorative scalloped badge in upper-end corner
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 18.dp, end = 20.dp)
                                .size(76.dp)
                                .graphicsLayer {
                                    scaleX = badgeScale.value
                                    scaleY = badgeScale.value
                                    rotationZ = badgeRotation.value
                                }
                                .clip(PolygonShape(badgePolygon))
                                .background(sparkleColor)
                                .clearAndSetSemantics {},
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeInk,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 22.dp,
                                end = if (useLargeTextLayout) 22.dp else 108.dp,
                                top = 22.dp,
                                bottom = bottomPaddingReserve,
                            ),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = kicker,
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = heroTextColor.copy(alpha = 0.88f),
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = metric,
                                style = MaterialTheme.typography.displayMediumEmphasized.copy(
                                    fontFeatureSettings = "tnum",
                                    letterSpacing = (-1.5).sp,
                                ),
                                color = heroTextColor,
                                maxLines = 1,
                            )
                            if (unit.isNotBlank()) {
                                Text(
                                    text = unit,
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = heroTextColor.copy(alpha = 0.86f),
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = colors.surface.copy(alpha = 0.38f),
                        ) {
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = heroTextColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Overlapping Floating Tab Capsule (my-designs § 8.5)
            if (tabs.isNotEmpty() && !useLargeTextLayout) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    contentAlignment = Alignment.Center,
                ) {
                    val widthFraction = if (maxWidth < 340.dp) 0.96f else 0.92f
                    FloatingTabs(
                        labels = tabs,
                        selected = selectedTab.coerceIn(0, tabs.lastIndex),
                        onSelect = onSelectTab,
                        modifier = Modifier.fillMaxWidth(widthFraction),
                    )
                }
            }
        }

        // Large-text accessibility fallback: never overlap or shrink text at >= 130% font scale
        if (tabs.isNotEmpty() && useLargeTextLayout) {
            Spacer(modifier = Modifier.height(10.dp))
            FloatingTabs(
                labels = tabs,
                selected = selectedTab.coerceIn(0, tabs.lastIndex),
                onSelect = onSelectTab,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Floating capsule segmented tab switcher with a single sliding primary indicator pill
 * (my-designs § 8.5). Uses start-relative offsets so RTL follows tab order automatically.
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

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.surfaceContainerLow,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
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
                                .heightIn(min = 48.dp)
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

                // Track-bounded sliding indicator pill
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
                                .heightIn(min = 48.dp)
                                .clip(CircleShape),
                            selectedContentColor = labelColor,
                            unselectedContentColor = labelColor,
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLargeEmphasized.copy(fontSize = 13.5.sp),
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

/**
 * Full-width 56dp expressive primary action pill + separate 56dp rounded-square icon button
 * matching my-designs § 8.6 and examples/focus.html footer.
 * Tightens corners on press with spring feedback.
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
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                .height(56.dp)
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
                Spacer(modifier = Modifier.width(10.dp))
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
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = secondaryIcon,
                    contentDescription = secondaryContentDescription,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

private fun DrawScope.drawHeroLandscape(
    style: HeroSceneStyle,
    farHill: Color,
    nearHill: Color,
    frontHill: Color,
    sparkle: Color,
) {
    val w = size.width
    val h = size.height

    // Back ridge
    val back = Path().apply {
        moveTo(0f, h * 0.78f)
        cubicTo(w * 0.22f, h * 0.56f, w * 0.48f, h * 0.72f, w * 0.68f, h * 0.58f)
        cubicTo(w * 0.84f, h * 0.48f, w * 0.94f, h * 0.52f, w, h * 0.48f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(back, color = farHill.copy(alpha = 0.72f))

    // Middle ridge
    val mid = Path().apply {
        moveTo(0f, h * 0.68f)
        cubicTo(w * 0.24f, h * 0.74f, w * 0.36f, h * 0.86f, w * 0.56f, h * 0.72f)
        cubicTo(w * 0.76f, h * 0.56f, w * 0.88f, h * 0.62f, w, h * 0.64f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(mid, color = nearHill.copy(alpha = 0.76f))

    // Style-specific accents
    when (style) {
        HeroSceneStyle.FOCUS_NIGHT, HeroSceneStyle.BATTERY_PEAKS -> {
            val treeXs = listOf(0.64f, 0.69f, 0.75f, 0.81f, 0.87f, 0.93f)
            treeXs.forEachIndexed { idx, fx ->
                val tx = w * fx
                val ty = h * (0.76f - ((idx * 3) % 5) * 0.032f)
                val tree = Path().apply {
                    moveTo(tx, ty - h * 0.11f)
                    lineTo(tx - w * 0.026f, ty)
                    lineTo(tx - w * 0.011f, ty)
                    lineTo(tx - w * 0.030f, ty + h * 0.09f)
                    lineTo(tx + w * 0.030f, ty + h * 0.09f)
                    lineTo(tx + w * 0.011f, ty)
                    lineTo(tx + w * 0.026f, ty)
                    close()
                }
                drawPath(tree, color = frontHill.copy(alpha = 0.82f))
            }
        }

        HeroSceneStyle.SIGNAL_WAVES, HeroSceneStyle.TUNABLE_RIDGE -> {
            val wave = Path().apply {
                moveTo(0f, h * 0.80f)
                cubicTo(w * 0.22f, h * 0.64f, w * 0.36f, h * 0.85f, w * 0.56f, h * 0.72f)
                cubicTo(w * 0.76f, h * 0.58f, w * 0.88f, h * 0.72f, w, h * 0.68f)
            }
            drawPath(
                path = wave,
                color = sparkle.copy(alpha = 0.72f),
                style = Stroke(
                    width = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 14f)),
                ),
            )
        }
    }

    // Front ridge
    val front = Path().apply {
        moveTo(0f, h * 0.81f)
        cubicTo(w * 0.20f, h * 0.92f, w * 0.38f, h * 0.82f, w * 0.62f, h * 0.80f)
        cubicTo(w * 0.80f, h * 0.78f, w * 0.92f, h * 0.72f, w, h * 0.70f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(front, color = frontHill.copy(alpha = 0.86f))

    // 4-point star sparkles
    drawSparkle(Offset(w * 0.58f, h * 0.16f), 7.dp.toPx(), sparkle.copy(alpha = 0.9f))
    drawSparkle(Offset(w * 0.66f, h * 0.36f), 5.dp.toPx(), sparkle.copy(alpha = 0.8f))
    drawSparkle(Offset(w * 0.93f, h * 0.48f), 6.dp.toPx(), sparkle.copy(alpha = 0.82f))
}

private fun DrawScope.drawSparkle(center: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x, center.y, center.x + r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + r)
        quadraticTo(center.x, center.y, center.x - r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(p, color = color)
}
