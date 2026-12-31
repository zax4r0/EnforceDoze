package com.akylas.enforcedoze.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.theme.AppSpacing

/**
 * Connected vertical surface corner geometry (my-designs/android.md § 8.2):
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
 * Connected horizontal strip corner geometry for mini stat tiles (my-designs/android.md § 8.2):
 * - Outer start/end edges: 24dp
 * - Inner divider edges: 6dp
 */
fun connectedHorizontalItemShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

/**
 * Connected vertical list container following my-designs/android.md § 8.2.
 * Uses pure tonal separation with [AppSpacing.ConnectedGap] gaps and zero outer borders.
 */
@Composable
fun ConnectedGroup(
    modifier: Modifier = Modifier,
    gap: Dp = AppSpacing.ConnectedGap,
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
 * Connected horizontal container for 2..4 sibling stat tiles with [AppSpacing.ConnectedGap] gaps
 * and zero outer borders.
 */
@Composable
fun ConnectedRow(
    modifier: Modifier = Modifier,
    gap: Dp = AppSpacing.ConnectedGap,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/** Category header optically aligned with 24dp connected card corners (android.md § 8.2). */
@Composable
fun ExpressiveSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = AppSpacing.SectionHeaderPaddingStart,
                end = AppSpacing.SectionHeaderPaddingStart,
                top = AppSpacing.InlineGap,
                bottom = AppSpacing.SectionHeaderPaddingBottom,
            ),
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
