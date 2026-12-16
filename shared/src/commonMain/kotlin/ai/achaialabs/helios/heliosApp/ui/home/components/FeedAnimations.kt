package ai.achaialabs.helios.heliosApp.ui.home.components

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.LinearEasing
import ai.achaialabs.helios.heliosApp.utils.Haptics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LikeColor = Color(0xFFF59E0B)
private val BurstColors = listOf(Color(0xFFF59E0B), Color(0xFFFF6B6B), Color(0xFFFFD166), Color(0xFFFF8FAB))

/**
 * Heart that pops (spring overshoot), throws a ring + 8 sparks when liked, and rolls the
 * counter up/down. The burst only plays on a user-triggered like, not on first composition.
 */
@Composable
fun AnimatedLikeButton(
    isLiked: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    inactiveTint: Color = Color.White,
    textColor: Color = Color.White,
) {
    val scale = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) } // 0 -> 1 while the burst plays; 1 = hidden
    var burstKey by remember { mutableIntStateOf(0) }
    var previousLiked by remember { mutableStateOf(isLiked) }

    LaunchedEffect(isLiked) {
        if (isLiked == previousLiked) return@LaunchedEffect
        previousLiked = isLiked
        if (isLiked) {
            burstKey++
            launch {
                burst.snapTo(0f)
                burst.animateTo(1f, tween(550, easing = LinearOutSlowInEasing))
            }
            scale.snapTo(0.6f)
            scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
        } else {
            scale.animateTo(0.8f, tween(90))
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(iconSize + 8.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    Haptics.vibrateClick()
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            if (burst.value < 1f) {
                Canvas(Modifier.size(iconSize * 2.4f)) {
                    val p = burst.value
                    val center = Offset(size.width / 2, size.height / 2)
                    val maxR = size.minDimension / 2
                    // Expanding ring.
                    drawCircle(
                        color = LikeColor.copy(alpha = (1f - p) * 0.8f),
                        radius = maxR * (0.3f + 0.6f * p),
                        center = center,
                        style = Stroke(width = (1f - p) * 6f + 1f)
                    )
                }
            }
            // Fountain of little hearts rising from the button.
            FloatingHeartsBurst(
                trigger = burstKey,
                style = HeartBurstStyle.Fountain,
                modifier = Modifier.size(iconSize)
            )
            Icon(
                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike" else "Like",
                tint = if (isLiked) LikeColor else inactiveTint,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            )
        }

        Spacer(Modifier.width(4.dp))

        AnimatedContent(
            targetState = count,
            transitionSpec = {
                val up = targetState > initialState
                (slideInVertically { h -> if (up) h else -h } + fadeIn()) togetherWith
                    (slideOutVertically { h -> if (up) -h else h } + fadeOut())
            },
            label = "likeCount"
        ) { value ->
            Text(text = value.toString(), color = textColor, fontSize = 12.sp)
        }
    }
}

/** Share icon that tilts, lifts off like a paper plane and springs back before sharing. */
@Composable
fun AnimatedShareButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    tint: Color = Color.White,
) {
    val scope = rememberCoroutineScope()
    val rotation = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }

    Box(
        modifier = modifier
            .size(iconSize + 8.dp)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                Haptics.vibrateClick()
                scope.launch {
                    launch { scale.animateTo(0.75f, tween(80)); scale.animateTo(1f, spring(0.4f)) }
                    launch {
                        rotation.animateTo(-28f, tween(140, easing = FastOutSlowInEasing))
                        rotation.animateTo(0f, spring(dampingRatio = 0.45f))
                    }
                    lift.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                    onClick()
                    lift.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Share,
            contentDescription = "Share",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    rotationZ = rotation.value
                    translationX = lift.value * 10.dp.toPx()
                    translationY = -lift.value * 10.dp.toPx()
                    scaleX = scale.value
                    scaleY = scale.value
                    alpha = 1f - lift.value * 0.35f
                }
        )
    }
}

/** Big heart that pops in the middle of a card on double-tap. Re-triggers on every [trigger] change. */
@Composable
fun DoubleTapHeart(trigger: Int, modifier: Modifier = Modifier, size: Dp = 84.dp) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(750))
    }
    FloatingHeartsBurst(
        trigger = trigger,
        style = HeartBurstStyle.Radial,
        count = 10,
        heartSize = 22.dp,
        modifier = modifier.size(size)
    )
    val p = progress.value
    if (p >= 1f) return
    // 0..0.3 pop in with overshoot, 0.3..0.7 hold, 0.7..1 float up and fade.
    val scale = when {
        p < 0.15f -> p / 0.15f * 1.25f
        p < 0.3f -> 1.25f - (p - 0.15f) / 0.15f * 0.25f
        else -> 1f
    }
    val alpha = if (p < 0.7f) 1f else 1f - (p - 0.7f) / 0.3f
    Icon(
        imageVector = Icons.Default.Favorite,
        contentDescription = null,
        tint = LikeColor,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                translationY = if (p > 0.7f) -(p - 0.7f) / 0.3f * 30.dp.toPx() else 0f
            }
    )
}

enum class HeartBurstStyle {
    /** Hearts float upward with a side-to-side wobble (like button). */
    Fountain,
    /** Hearts fly outwards in a ring, then drift up (double-tap). */
    Radial
}

private class FloatingHeart(
    val angle: Float,
    val distance: Float,
    val drift: Float,
    val delay: Float,
    val scale: Float,
    val spin: Float,
    val wobblePhase: Float,
    val color: Color,
)

/**
 * Several small hearts that pop out, float and fade. Everything is drawn on one Canvas from a
 * single animated value read in the draw phase, so the burst never recomposes anything.
 * Drawing intentionally overflows the [modifier] bounds (it's centred on them).
 */
@Composable
fun FloatingHeartsBurst(
    trigger: Int,
    modifier: Modifier = Modifier,
    style: HeartBurstStyle = HeartBurstStyle.Fountain,
    count: Int = 7,
    heartSize: Dp = 14.dp,
    travel: Dp = if (style == HeartBurstStyle.Fountain) 70.dp else 90.dp,
    durationMillis: Int = 1100,
) {
    val progress = remember { Animatable(1f) }
    val hearts = remember(trigger) {
        val random = kotlin.random.Random(trigger * 7919 + count)
        List(count) { i ->
            FloatingHeart(
                angle = when (style) {
                    HeartBurstStyle.Fountain -> -90f + (random.nextFloat() - 0.5f) * 70f
                    HeartBurstStyle.Radial -> i * (360f / count) + (random.nextFloat() - 0.5f) * 20f
                },
                distance = 0.6f + random.nextFloat() * 0.4f,
                drift = (random.nextFloat() - 0.5f) * 2f,
                delay = if (style == HeartBurstStyle.Fountain) i * 0.06f else random.nextFloat() * 0.08f,
                scale = 0.65f + random.nextFloat() * 0.6f,
                spin = (random.nextFloat() - 0.5f) * 50f,
                wobblePhase = random.nextFloat() * 6.28f,
                color = BurstColors[random.nextInt(BurstColors.size)],
            )
        }
    }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis, easing = LinearEasing))
    }

    val painter = rememberVectorPainter(Icons.Default.Favorite)
    Canvas(modifier) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val center = Offset(size.width / 2f, size.height / 2f)
        val travelPx = travel.toPx()
        val baseSize = heartSize.toPx()

        hearts.forEach { h ->
            val t = ((p - h.delay) / (1f - h.delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEach
            val ease = 1f - (1f - t) * (1f - t) // ease-out
            val rad = h.angle * PI.toFloat() / 180f
            val dist = travelPx * h.distance * ease
            val wobble = sin(t * 9f + h.wobblePhase) * baseSize * 0.35f
            val x = center.x + cos(rad) * dist + h.drift * baseSize * t + wobble
            val y = center.y + sin(rad) * dist - (if (style == HeartBurstStyle.Radial) travelPx * 0.35f * t * t else 0f)
            // Pop in with overshoot, hold, fade out over the last 40%.
            val pop = when {
                t < 0.15f -> t / 0.15f * 1.3f
                t < 0.3f -> 1.3f - (t - 0.15f) / 0.15f * 0.3f
                else -> 1f
            }
            val alpha = if (t < 0.6f) 1f else 1f - (t - 0.6f) / 0.4f
            val s = baseSize * h.scale * pop
            if (s <= 0f) return@forEach
            withTransform({
                translate(x - s / 2f, y - s / 2f)
                rotate(h.spin * t, pivot = Offset(s / 2f, s / 2f))
            }) {
                with(painter) {
                    draw(
                        size = Size(s, s),
                        alpha = alpha.coerceIn(0f, 1f),
                        colorFilter = ColorFilter.tint(h.color)
                    )
                }
            }
        }
    }
}
