package com.akylas.enforcedoze.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akylas.enforcedoze.ui.theme.LocalReducedMotion
import com.akylas.enforcedoze.ui.theme.PolygonShape

/** Indeterminate wavy progress bar that flattens under reduced motion. */
@Composable
fun WavyBusyProgress(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primaryContainer,
) {
    val reduced = LocalReducedMotion.current
    LinearWavyProgressIndicator(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        color = color,
        trackColor = trackColor,
        amplitude = if (reduced) 0f else 1f,
    )
}

/** Morphing loading spinner that degrades to a static cookie polygon under reduced motion. */
@Composable
fun ExpressiveLoadingSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    if (LocalReducedMotion.current) {
        Box(
            modifier
                .size(size)
                .clip(PolygonShape(MaterialShapes.Cookie9Sided))
                .background(color)
        )
    } else {
        LoadingIndicator(
            modifier = modifier.size(size),
            color = color,
        )
    }
}
