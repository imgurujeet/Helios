package ai.achaialabs.helios.personalai.ui

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Deep plum glass behind the Personal AI icon; pairs with the amber→violet icon gradient. */
private val ChipTop = Color(0xFF2E1F45)
private val ChipBottom = Color(0xFF1A1424)

/**
 * The Helios Personal AI icon: slowly rotating, with a soft breathing glow
 * behind it. All animation values are read in the draw phase.
 */
@Composable
fun HeliosAiGlyph(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    intensity: Float = 0f,
    rotate: Boolean = true,
    /** Solid colour instead of the gradient, for gradient backgrounds where it would vanish. */
    tint: Color? = null
) {
    val icon = remember { heliosAiIcon() }
    val transition = rememberInfiniteTransition(label = "aiGlow")
    val breath by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(if (intensity > 0f) 800 else 2200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "breath"
    )
    // One full turn every 36s (12s while working): a calm, barely-noticeable drift.
    val spin by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (intensity > 0f) 12000 else 36000, easing = LinearEasing)),
        label = "spin"
    )
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                val r = this.size.minDimension * (0.62f + 0.1f * breath + 0.08f * intensity)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            HeliosAiGradient.Coral.copy(alpha = 0.38f + 0.18f * breath + 0.2f * intensity),
                            HeliosAiGradient.Violet.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = r
                    ),
                    radius = r
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            icon,
            contentDescription = null,
            colorFilter = tint?.let { ColorFilter.tint(it) },
            modifier = Modifier
                .size(size * 0.86f)
                .graphicsLayer { if (rotate) rotationZ = spin }
        )
    }
}

/**
 * Personal AI button for the bottom navigation: a round plum chip, separate
 * from the tab bar, with the rotating gradient icon.
 *
 * @param floating adds the elevated shadow used by the floating nav style.
 */
@Composable
fun PersonalAiNavButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    floating: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.9f else 1f,
        spring(Spring.DampingRatioMediumBouncy),
        label = "press"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }
            .then(
                if (floating) Modifier.shadow(
                    20.dp, CircleShape, clip = false
                ) else Modifier
            )
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(ChipTop, ChipBottom)))
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        HeliosAiGradient.Amber.copy(alpha = 0.55f),
                        HeliosAiGradient.Violet.copy(alpha = 0.35f)
                    )
                ),
                CircleShape
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Helios Personal AI" },
        contentAlignment = Alignment.Center
    ) {
        HeliosAiGlyph(size = size * 0.56f)
    }
}

/** Compact variant for the side rail (landscape / tablets). */
@Composable
fun PersonalAiRailButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .size(width = 56.dp, height = 44.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(ChipTop, ChipBottom)))
            .border(
                1.dp,
                Brush.horizontalGradient(
                    listOf(HeliosAiGradient.Amber.copy(alpha = 0.5f), HeliosAiGradient.Violet.copy(alpha = 0.4f))
                ),
                shape
            )
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Helios Personal AI" },
        contentAlignment = Alignment.Center
    ) {
        HeliosAiGlyph(size = 28.dp)
    }
}
