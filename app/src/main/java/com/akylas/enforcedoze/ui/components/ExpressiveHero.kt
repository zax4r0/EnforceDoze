package com.akylas.enforcedoze.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.akylas.enforcedoze.ui.theme.AppSpacing
import com.akylas.enforcedoze.ui.theme.AppTheme
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion
import com.akylas.enforcedoze.ui.theme.PolygonShape

/**
 * Borderless tonal hero card with decorative rolling hills, theme-harmonized scalloped badge,
 * single-line detail pill, and overlapping [FloatingTabs] capsule (my-designs/android.md § 8.5).
 * Drops the capsule overlap automatically when `fontScale >= 1.3f`.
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
    val statusColors = AppTheme.status
    val reducedMotion = LocalReducedMotion.current
    val useLargeTextLayout = LocalDensity.current.fontScale >= 1.3f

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
    // Derive decorative badge colors from semantic theme tokens so dark/AMOLED/dynamic stay cohesive.
    val badgeFill = badgeContainerColor ?: statusColors.warningContainer
    val badgeInk = badgeContentColor ?: statusColors.onWarningContainer
    val accentLine = if (isHeroHighlighted) badgeFill else colors.tertiaryContainer
    val heroTextColor = if (isHeroHighlighted) colors.onPrimaryContainer else colors.onSurface

    val badgeScale = remember { Animatable(1f) }
    val badgeRotation = remember { Animatable(0f) }
    LaunchedEffect(badgeAnimationKey, reducedMotion) {
        if (reducedMotion) {
            badgeScale.snapTo(1f)
            badgeRotation.snapTo(0f)
        } else {
            badgeScale.snapTo(0.76f)
            badgeRotation.snapTo(-24f)
            badgeScale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 360f))
        }
    }
    LaunchedEffect(badgeAnimationKey, reducedMotion) {
        if (!reducedMotion) {
            badgeRotation.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 320f))
        }
    }

    // Reserve 28dp in layout so the overlapping capsule never collides with the next card.
    val overlapDp = if (tabs.isNotEmpty() && !useLargeTextLayout) AppSpacing.FloatingTabOverlap else 0.dp
    val bottomPaddingReserve = if (tabs.isNotEmpty() && !useLargeTextLayout) {
        AppSpacing.HeroPaddingBottomWithTabs
    } else {
        AppSpacing.HeroPaddingBottomNoTabs
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = overlapDp),
                shape = RoundedCornerShape(30.dp),
                color = skyColor,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (useLargeTextLayout) 172.dp else 208.dp),
                ) {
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
                            sparkle = accentLine,
                        )
                    }

                    if (!useLargeTextLayout) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 20.dp, end = 20.dp)
                                .size(AppSpacing.HeroBadgeSize)
                                .graphicsLayer {
                                    scaleX = badgeScale.value
                                    scaleY = badgeScale.value
                                    rotationZ = badgeRotation.value
                                }
                                .clip(PolygonShape(badgePolygon))
                                .background(badgeFill)
                                .clearAndSetSemantics {},
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeInk,
                                modifier = Modifier.size(AppSpacing.HeroBadgeGlyph),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = AppSpacing.HeroPaddingHorizontal,
                                end = if (useLargeTextLayout) AppSpacing.HeroPaddingHorizontal else 108.dp,
                                top = AppSpacing.HeroPaddingTop,
                                bottom = bottomPaddingReserve,
                            ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.LabelToValue),
                    ) {
                        Text(
                            text = kicker,
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = heroTextColor.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                                    maxLines = 1,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = colors.surface.copy(alpha = 0.42f),
                        ) {
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = heroTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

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

        // Large-text accessibility fallback: never overlap or shrink text at >= 130% font scale.
        if (tabs.isNotEmpty() && useLargeTextLayout) {
            Spacer(modifier = Modifier.height(AppSpacing.ItemGap))
            FloatingTabs(
                labels = tabs,
                selected = selectedTab.coerceIn(0, tabs.lastIndex),
                onSelect = onSelectTab,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
