package ai.achaialabs.helios.heliosApp.ui.videos.components

import ai.achaialabs.helios.heliosApp.ui.media.VideoThumbnail
import ai.achaialabs.helios.heliosApp.ui.model.FeedMediaUi
import ai.achaialabs.helios.heliosApp.ui.model.PromptUi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import ai.achaialabs.helios.heliosApp.ui.components.ShimmerAsyncImage

private val Accent = Color(0xFFF59E0B)

/**
 * Grid tile for the Videos tab. Shows only the thumbnail (no autoplay) to keep data
 * and memory use low; playback starts in the reels player.
 */
@Composable
fun VideoCard(
    video: PromptUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val media = video.media as? FeedMediaUi.Video

    // Portrait by default; clamp extreme ratios so the staggered grid stays tidy.
    val ratio = media?.aspectRatio?.takeIf { it > 0f }?.coerceIn(0.56f, 1.2f) ?: (9f / 16f)

    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
        ) {
            val thumbnail = media?.thumbnailUrl
            when {
                thumbnail != null -> ShimmerAsyncImage(
                    model = thumbnail,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                media != null -> VideoThumbnail(
                    videoUrl = media.videoUrl,
                    modifier = Modifier.fillMaxSize()
                )

                else -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
            }

            // Readability gradient for the text at the bottom.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.75f)
                        )
                    )
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.4f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.padding(8.dp)
                )
            }

            if (video.isPremium) {
                Badge(
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    background = Accent
                ) {
                    Icon(
                        Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("PRO", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            media?.durationText?.let { duration ->
                Badge(
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    background = Color.Black.copy(alpha = 0.55f)
                ) {
                    Text(duration, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = video.title,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = if (video.isLiked) Accent else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = video.likesCount.toString(),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun Badge(
    modifier: Modifier,
    background: Color,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}
