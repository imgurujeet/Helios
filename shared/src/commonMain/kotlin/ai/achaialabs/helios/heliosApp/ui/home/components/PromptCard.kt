package ai.achaialabs.helios.heliosApp.ui.home.components

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.Icons
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import ai.achaialabs.helios.heliosApp.ui.media.MediaRenderer
import ai.achaialabs.helios.heliosApp.ui.model.FeedMediaUi
import ai.achaialabs.helios.heliosApp.ui.model.PromptUi
import ai.achaialabs.helios.heliosApp.utils.Haptics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Feed card.
 * - Tap opens, double-tap likes (big heart pop), press shrinks the card slightly.
 * - [animateEntrance] slides + fades the card in the first time it appears.
 */
@Composable
fun PromptCard(
    prompt: PromptUi,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    animateEntrance: Boolean = false,
    onCardClick: () -> Unit = {},
    onPlayClick: () -> Unit = {},
    onLikeClick: () -> Unit = {},
    onShareClick: () -> Unit = {}
) {
    val entrance = remember { Animatable(if (animateEntrance) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (entrance.value < 1f) entrance.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }

    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.55f),
        label = "pressScale"
    )
    var heartTrigger by remember { mutableIntStateOf(0) }

    val currentPrompt by rememberUpdatedState(prompt)
    val currentOnClick by rememberUpdatedState(onCardClick)
    val currentOnLike by rememberUpdatedState(onLikeClick)

    Card(
        modifier = modifier
            .graphicsLayer {
                val e = entrance.value
                alpha = e
                translationY = (1f - e) * 48.dp.toPx()
                scaleX = (0.94f + 0.06f * e) * pressScale
                scaleY = (0.94f + 0.06f * e) * pressScale
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { currentOnClick() },
                    onDoubleTap = {
                        Haptics.vibrateClick()
                        heartTrigger++
                        if (!currentPrompt.isLiked) currentOnLike()
                    }
                )
            },
        shape = RoundedCornerShape(18.dp)
    ) {
        Box {
            MediaRenderer(
                media = prompt.media,
                modifier = Modifier.fillMaxWidth(),
                isPlaying = isPlaying,
                // Video cards open the reels player on tap; the corner button still previews inline.
                onPlayClick = if (prompt.media is FeedMediaUi.Video) onPlayClick else null
            )

            // Soft bottom scrim so the actions stay readable on bright images.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.45f)
                        )
                    )
            )

            // Set: how many related prompts are inside.
            if (prompt.setSize > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ViewCarousel,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${prompt.setSize}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            DoubleTapHeart(
                trigger = heartTrigger,
                modifier = Modifier.align(Alignment.Center)
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedLikeButton(
                    isLiked = prompt.isLiked,
                    count = prompt.likesCount,
                    onClick = onLikeClick
                )
                Spacer(Modifier.weight(1f))
                AnimatedShareButton(onClick = onShareClick)
            }
        }
    }
}
