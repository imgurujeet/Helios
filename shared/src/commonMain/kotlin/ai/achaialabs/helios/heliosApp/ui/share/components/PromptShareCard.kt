@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package ai.achaialabs.helios.heliosApp.ui.share.components

import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import ai.achaialabs.helios.heliosApp.ui.share.model.SharePromptUi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import helios.shared.generated.resources.Res
import helios.shared.generated.resources.ic_logo
import org.jetbrains.compose.resources.painterResource

@Composable
fun PromptShareCard(
    data: SharePromptUi,
    onImageLoaded: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // .aspectRatio(1f) guarantees the card is ALWAYS a perfect square,
    // no matter the screen size.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF12141D),
                        Color(0xFF08090D)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            // =========================
            // CENTER: The Main Image
            // =========================
            AsyncImage(
                model = data.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { onImageLoaded() },
                modifier = Modifier
                    // Takes up exactly 75% of the card, leaving beautiful empty space around it
                    .fillMaxWidth(0.75f)
                    // Keeps the inner image a perfect square as well
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
            )

            Spacer(modifier = Modifier.height(16.dp))

            // =========================
            // BOTTOM: Minimal Typography
            // =========================
            // We use the same 0.75f width so the text perfectly aligns
            // with the left and right edges of the image above it.
            Row(
                modifier = Modifier.fillMaxWidth(0.75f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Title and Brand
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = data.promptTitle,
                        color = Color.White,
                        fontSize = 20.sp, // Adjusted for phone screen
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "HELIOS AI",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp, // Adjusted for phone screen
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 4.sp
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Right: Minimal Icon/Logo inside a subtle circle
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_logo), // Replace with your logo
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}


@Composable
fun PreparingShareDialog() {
    Dialog(
        onDismissRequest = { /* Prevent dismiss while preparing */ }
    ) {
        val appear = remember { androidx.compose.animation.core.Animatable(0f) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            appear.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 400f))
        }
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "share")
        val orbit by transition.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(1600, easing = androidx.compose.animation.core.LinearEasing)
            ),
            label = "orbit"
        )
        val pulse by transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(1200, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            ),
            label = "pulse"
        )
        val dots by transition.animateFloat(
            initialValue = 0f, targetValue = 4f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(1200, easing = androidx.compose.animation.core.LinearEasing)
            ),
            label = "dots"
        )
        val accent = Color(0xFFF59E0B)

        Surface(
            modifier = Modifier.graphicsLayer {
                scaleX = 0.8f + 0.2f * appear.value
                scaleY = 0.8f + 0.2f * appear.value
                alpha = appear.value.coerceIn(0f, 1f)
            },
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2)
                        val r = size.minDimension / 2
                        // Expanding pulse ring.
                        drawCircle(
                            color = accent.copy(alpha = (1f - pulse) * 0.35f),
                            radius = r * (0.5f + 0.5f * pulse),
                            center = c
                        )
                        // Rotating arc + orbiting spark.
                        drawArc(
                            brush = androidx.compose.ui.graphics.Brush.sweepGradient(
                                listOf(Color.Transparent, accent, Color.Transparent), center = c
                            ),
                            startAngle = orbit, sweepAngle = 220f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(c.x - r * 0.78f, c.y - r * 0.78f),
                            size = androidx.compose.ui.geometry.Size(r * 1.56f, r * 1.56f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        )
                        val a = (orbit + 220f) * kotlin.math.PI.toFloat() / 180f
                        drawCircle(
                            color = accent,
                            radius = 5f,
                            center = androidx.compose.ui.geometry.Offset(
                                c.x + kotlin.math.cos(a) * r * 0.78f,
                                c.y + kotlin.math.sin(a) * r * 0.78f
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                val s = 1f + 0.06f * kotlin.math.sin(pulse * kotlin.math.PI.toFloat())
                                scaleX = s; scaleY = s
                            }
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = -12f + 24f * pulse }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Creating your share card" + ".".repeat(dots.toInt().coerceIn(0, 3)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Packing the image and prompt for you",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


