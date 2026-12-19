package ai.achaialabs.helios.heliosApp.ui.promptDetail.components

import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.runtime.remember
import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.PromptSetType
import ai.achaialabs.helios.heliosApp.domain.model.PromptVariant
import ai.achaialabs.helios.heliosApp.ui.promptDetail.CosmicAccent
import ai.achaialabs.helios.personalai.ui.HeliosAiGlyph
import ai.achaialabs.helios.personalai.ui.HeliosAiGradient
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/**
 * The other prompts of this prompt's set, right under the image. A set is a group of
 * related prompts on one topic (e.g. every slide of a carousel). Tapping one swaps the
 * image and prompt in place: it's the same page, not a new prompt.
 */
@Composable
fun PromptSetStrip(
    title: String?,
    variants: List<PromptVariant>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    LaunchedEffect(selected) { listState.animateScrollToItem((selected - 1).coerceAtLeast(0)) }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ViewCarousel, contentDescription = null, tint = CosmicAccent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                buildString {
                    append("Set of ${variants.size}")
                    title?.let { append(" · ").append(it) }
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${selected + 1} of ${variants.size}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = CosmicAccent
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(variants, key = { _, v -> v.id }) { index, variant ->
                VariantThumb(
                    variant = variant,
                    number = index + 1,
                    showNumber = true,
                    isSelected = index == selected,
                    onClick = { onSelect(index) }
                )
            }
        }
    }
}

/**
 * The prompt while it's locked: the first few words of the real prompt fading out (enough
 * to make people curious, never the useful part), with the reveal button right on it.
 */
@Composable
fun LockedPromptPreview(
    text: String,
    needsPro: Boolean,
    isAdLoading: Boolean,
    onReveal: () -> Unit,
    onGetPro: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val teaser = remember(text) { promptTeaser(text) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceContainerHigh)
            .padding(16.dp)
    ) {
        Text(
            "PROMPT",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = CosmicAccent
        )
        Spacer(Modifier.height(8.dp))
        Box {
            Text(
                "$teaser …",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Clip
            )
            // Fade the end of the teaser into the card.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.35f to colors.surfaceContainerHigh.copy(alpha = 0.25f),
                            1f to colors.surfaceContainerHigh
                        )
                    )
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = if (needsPro) onGetPro else onReveal,
                enabled = needsPro || !isAdLoading,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CosmicAccent, contentColor = Color.Black)
            ) {
                when {
                    !needsPro && isAdLoading -> {
                        CircularProgressIndicator(Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Loading…", fontWeight = FontWeight.Bold)
                    }
                    needsPro -> {
                        Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with Pro", fontWeight = FontWeight.Bold)
                    }
                    else -> {
                        Icon(Icons.Rounded.LockOpen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reveal prompt", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                if (needsPro) "Premium prompt" else "Free · short video",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

/** About the first quarter of the prompt, at most ~110 characters, cut at a word. */
internal fun promptTeaser(text: String): String {
    val clean = text.replace(Regex("\\s+"), " ").trim()
    val limit = (clean.length / 4).coerceIn(24, 110)
    if (clean.length <= limit) return clean.take((clean.length / 2).coerceAtLeast(1))
    val cut = clean.lastIndexOf(' ', limit).takeIf { it > limit / 2 } ?: limit
    return clean.take(cut).trimEnd(',', '.', ';', ':', ' ')
}

@Composable
private fun VariantThumb(
    variant: PromptVariant,
    number: Int,
    showNumber: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(if (isSelected) 1f else 0.94f, label = "thumbScale")
    val border by animateColorAsState(if (isSelected) CosmicAccent else Color.Transparent, label = "thumbBorder")
    val shape = RoundedCornerShape(14.dp)
    val thumbUrl = when (val m = variant.media) {
        is FeedMedia.Image -> m.imageUrl
        is FeedMedia.Video -> m.thumbnailUrl
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(76.dp).scale(scale)
    ) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 95.dp)
                .clip(shape)
                .border(2.dp, border, shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick)
        ) {
            if (thumbUrl != null) {
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = variant.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (variant.media is FeedMedia.Video) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.Center).size(22.dp)
                )
            }
            if (showNumber) {
                Text(
                    number.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Color.Black else Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) CosmicAccent else Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            variant.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
