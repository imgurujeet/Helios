package ai.achaialabs.helios.personalai.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Gradient used for the Personal AI icon: warm amber → coral → soft violet. */
object HeliosAiGradient {
    val Amber = Color(0xFFFFC46B)
    val Coral = Color(0xFFFF7A59)
    val Violet = Color(0xFFB07CFF)
    val colors = listOf(Amber, Coral, Violet)
}

/**
 * The Helios Personal AI icon (scalloped badge with sparkles), drawn as a
 * vector so it stays crisp and can be painted with a gradient.
 * Redrawn from `heliosai.png` on a 24×24 grid.
 */
fun heliosAiIcon(colors: List<Color> = HeliosAiGradient.colors): ImageVector {
    val brush = Brush.linearGradient(colors, start = Offset(3f, 3f), end = Offset(21f, 21f))
    val stroke = 1.9f
    return ImageVector.Builder(
        name = "HeliosAi",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Scalloped outline: 10 soft lobes around the centre.
        path(stroke = brush, strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            scallop(cx = 12f, cy = 12f, valley = 7.7f, bulge = 10.5f, lobes = 10)
        }
        // Plus sparkle, top-left.
        path(stroke = brush, strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round) {
            moveTo(9f, 7.6f); lineTo(9f, 10.4f)
            moveTo(7.6f, 9f); lineTo(10.4f, 9f)
        }
        // Plus sparkle, bottom-right.
        path(stroke = brush, strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round) {
            moveTo(15f, 13.6f); lineTo(15f, 16.4f)
            moveTo(13.6f, 15f); lineTo(16.4f, 15f)
        }
        // Arc, top-right.
        path(stroke = brush, strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round) {
            moveTo(14.2f, 7.3f)
            quadTo(16.2f, 8.0f, 16.6f, 10.0f)
        }
        // Arc, bottom-left.
        path(stroke = brush, strokeLineWidth = stroke, strokeLineCap = StrokeCap.Round) {
            moveTo(7.4f, 14.0f)
            quadTo(7.8f, 16.0f, 9.8f, 16.7f)
        }
        // Two dots.
        path(fill = brush) { dot(13.6f, 10.1f, 0.95f) }
        path(fill = brush) { dot(10.5f, 13.4f, 0.95f) }
    }.build()
}

private fun PathBuilder.scallop(cx: Float, cy: Float, valley: Float, bulge: Float, lobes: Int) {
    val step = (2 * PI / lobes).toFloat()
    val start = -PI.toFloat() / 2f
    moveTo(cx + cos(start) * valley, cy + sin(start) * valley)
    for (i in 0 until lobes) {
        val a1 = start + step * (i + 1)
        val mid = start + step * (i + 0.5f)
        quadTo(
            cx + cos(mid) * bulge, cy + sin(mid) * bulge,
            cx + cos(a1) * valley, cy + sin(a1) * valley
        )
    }
    close()
}

private fun PathBuilder.dot(x: Float, y: Float, r: Float) {
    moveTo(x - r, y)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = x + r, y1 = y)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = x - r, y1 = y)
    close()
}
