package ai.achaialabs.helios.heliosApp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter

private val ShimmerAccent = Color(0xFFF59E0B)

/**
 * Diagonal light sweep used while media loads. The animation is read in the draw phase only,
 * so it never recomposes the content underneath.
 *
 * @param tint optional colour to warm the sweep (e.g. the prompt's ambient colour).
 */
@Composable
fun Modifier.shimmer(tint: Color? = null): Modifier {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1300, easing = LinearEasing)),
        label = "shimmerProgress"
    )
    val onSurface = MaterialTheme.colorScheme.onSurface
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = (tint ?: ShimmerAccent).copy(alpha = 0.10f).compositeOver(onSurface.copy(alpha = 0.10f))

    return this.drawBehind {
        drawRect(base)
        val band = size.width * 0.9f
        val x = -band + progress * (size.width + band * 2)
        drawRect(
            Brush.linearGradient(
                colors = listOf(Color.Transparent, highlight, Color.Transparent),
                start = Offset(x, 0f),
                end = Offset(x + band, size.height)
            )
        )
    }
}

/** [AsyncImage] that shows a [shimmer] until the image is drawn, then fades it out. */
@Composable
fun ShimmerAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    shimmerTint: Color? = null,
) {
    // Driven only by Coil state events, so a rebuilt-but-equal request never re-shows the shimmer.
    var isLoading by remember { mutableStateOf(true) }
    Box(modifier) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
            onState = { state ->
                isLoading = state is AsyncImagePainter.State.Loading || state is AsyncImagePainter.State.Empty
            }
        )
        AnimatedVisibility(
            visible = isLoading,
            modifier = Modifier.matchParentSize(),
            enter = androidx.compose.animation.EnterTransition.None,
            exit = fadeOut()
        ) {
            Box(Modifier.fillMaxSize().shimmer(shimmerTint))
        }
    }
}
