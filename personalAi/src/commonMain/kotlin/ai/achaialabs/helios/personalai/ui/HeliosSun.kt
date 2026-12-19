package ai.achaialabs.helios.personalai.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Helios brand colours (same family as the launcher icon and splash). */
object HeliosColors {
    val SunCore = Color(0xFFFFE0B2)
    val SunGold = Color(0xFFFFB300)
    val SunOrange = Color(0xFFFF6D00)
    val SunDeep = Color(0xFFE64A19)
    val Accent = Color(0xF0D55900)

    // Soft tones for the Personal AI glow icon (no harsh saturated orange).
    internal val GlowCore = Color(0xFFFFF4E6)
    internal val GlowMid = Color(0xFFFFD6A8)
    internal val GlowEdge = Color(0xFFF2A866)
    internal val GlowHalo = Color(0xFFFFC58A)
}

/**
 * The Personal AI icon: a simple, softly glowing sun. A round warm orb with a
 * gentle breathing halo; no rays. All animation is read in the draw phase.
 *
 * @param intensity 0..1 extra glow (e.g. while personalising).
 */
@Composable
fun HeliosSun(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    intensity: Float = 0f
) {
    val transition = rememberInfiniteTransition(label = "heliosGlow")
    val breath by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(if (intensity > 0f) 900 else 2200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "breath"
    )

    Canvas(modifier.size(size)) {
        drawGlowSun(breath, intensity)
    }
}

private fun DrawScope.drawGlowSun(breath: Float, intensity: Float) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val half = size.minDimension / 2f
    val orb = half * 0.36f
    val energy = 0.6f + 0.25f * breath + 0.25f * intensity

    // Soft halo that breathes in and out.
    val haloRadius = half * (0.86f + 0.14f * breath + 0.1f * intensity)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                HeliosColors.GlowHalo.copy(alpha = 0.75f * energy),
                HeliosColors.GlowHalo.copy(alpha = 0.28f * energy),
                Color.Transparent
            ),
            center = c,
            radius = haloRadius
        ),
        radius = haloRadius,
        center = c
    )

    // The orb: light centre fading to a warm, muted edge.
    drawCircle(
        brush = Brush.radialGradient(
            listOf(HeliosColors.GlowCore, HeliosColors.GlowMid, HeliosColors.GlowEdge),
            center = Offset(c.x - orb * 0.25f, c.y - orb * 0.25f),
            radius = orb * 1.3f
        ),
        radius = orb,
        center = c
    )
}

/** Tappable Personal AI icon with a gentle press animation. */
@Composable
fun HeliosSunButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "sunPress"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = "Helios Personal AI" },
        contentAlignment = Alignment.Center
    ) {
        HeliosSun(size = size)
    }
}
