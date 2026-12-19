package ai.achaialabs.helios.heliosApp.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Brand colours (warm sun on a dark sky), matching the app theme.
private val Background = Color(0xFF000000) // same as the system splash, so the hand-off is seamless
private val Amber = Color(0xFFFFC46B)
private val Orange = Color(0xFFFF8A00)
private val Coral = Color(0xFFFF7A59)
private val Violet = Color(0xFFB07CFF)

/** How long the finished splash stays before handing off to the app. */
private const val SPLASH_HOLD_MS = 650L

/**
 * A short, confident splash that says what the app does, in three beats:
 * "Imagine it. Prompt it. Create it." The last word lands in the brand
 * gradient while a soft sunrise glow warms up behind it.
 */
@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    val glow = remember { Animatable(0f) }
    val lines = remember { List(3) { Animatable(0f) } }
    val caption = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Start-up work can block the first frames; wait until frames are drawn.
        repeat(3) { withFrameNanos { } }
        coroutineScope {
            launch { glow.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
            lines.forEachIndexed { i, line ->
                launch {
                    delay(120L + i * 260L)
                    line.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                }
            }
            launch {
                delay(900)
                caption.animateTo(1f, tween(500))
            }
        }
        delay(SPLASH_HOLD_MS)
        onSplashFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        // Sunrise glow behind the words.
        Canvas(
            Modifier
                .size(420.dp)
                .graphicsLayer {
                    alpha = glow.value
                    scaleX = 0.7f + 0.3f * glow.value
                    scaleY = 0.7f + 0.3f * glow.value
                }
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Orange.copy(alpha = 0.30f),
                        Coral.copy(alpha = 0.12f),
                        Violet.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2, size.height / 2),
                    radius = size.minDimension / 2
                )
            )
        }

        Column(Modifier.padding(horizontal = 40.dp)) {
            SplashLine("Imagine it.", lines[0].value, TextStyle(color = Color.White.copy(alpha = 0.55f)))
            SplashLine("Prompt it.", lines[1].value, TextStyle(color = Color.White.copy(alpha = 0.8f)))
            SplashLine(
                "Create it.",
                lines[2].value,
                TextStyle(brush = Brush.linearGradient(listOf(Amber, Orange, Coral, Violet)))
            )
        }

        Text(
            "Your ideas, turned into perfect AI prompts",
            color = Color.White.copy(alpha = 0.4f),
            fontSize = 13.sp,
            letterSpacing = 0.3.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
                .graphicsLayer { alpha = caption.value }
        )
    }
}

@Composable
private fun SplashLine(text: String, progress: Float, style: TextStyle) {
    Text(
        text,
        style = style.merge(
            TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Bold, lineHeight = 50.sp, letterSpacing = (-0.5).sp)
        ),
        modifier = Modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 36f
        }
    )
    Spacer(Modifier.height(2.dp))
}
