package com.akylas.enforcedoze.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Decorative rolling-hill landscape variant rendered inside the hero card canvas. */
enum class HeroSceneStyle {
    FOCUS_NIGHT,
    SIGNAL_WAVES,
    BATTERY_PEAKS,
    TUNABLE_RIDGE,
}

internal fun DrawScope.drawHeroLandscape(
    style: HeroSceneStyle,
    farHill: Color,
    nearHill: Color,
    frontHill: Color,
    sparkle: Color,
) {
    val w = size.width
    val h = size.height

    val back = Path().apply {
        moveTo(0f, h * 0.78f)
        cubicTo(w * 0.22f, h * 0.56f, w * 0.48f, h * 0.72f, w * 0.68f, h * 0.58f)
        cubicTo(w * 0.84f, h * 0.48f, w * 0.94f, h * 0.52f, w, h * 0.48f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(back, color = farHill.copy(alpha = 0.72f))

    val mid = Path().apply {
        moveTo(0f, h * 0.68f)
        cubicTo(w * 0.24f, h * 0.74f, w * 0.36f, h * 0.86f, w * 0.56f, h * 0.72f)
        cubicTo(w * 0.76f, h * 0.56f, w * 0.88f, h * 0.62f, w, h * 0.64f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(mid, color = nearHill.copy(alpha = 0.76f))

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
                color = sparkle.copy(alpha = 0.68f),
                style = Stroke(
                    width = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 14f)),
                ),
            )
        }
    }

    val front = Path().apply {
        moveTo(0f, h * 0.81f)
        cubicTo(w * 0.20f, h * 0.92f, w * 0.38f, h * 0.82f, w * 0.62f, h * 0.80f)
        cubicTo(w * 0.80f, h * 0.78f, w * 0.92f, h * 0.72f, w, h * 0.70f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(front, color = frontHill.copy(alpha = 0.86f))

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
