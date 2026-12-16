package ai.achaialabs.helios.heliosApp.ui.home.components

import ai.achaialabs.helios.heliosApp.utils.Haptics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp


enum class HomeTab {
    POPULAR,
    LATEST,
    REMIX
}

private val FilterAccent = Color(0xFFF59E0B)

private data class TabSpec(val tab: HomeTab, val label: String, val icon: ImageVector)

private val Tabs = listOf(
    TabSpec(HomeTab.POPULAR, "Popular", Icons.Rounded.LocalFireDepartment),
    TabSpec(HomeTab.LATEST, "Latest", Icons.Rounded.Schedule),
    TabSpec(HomeTab.REMIX, "Remix", Icons.Rounded.AutoAwesome),
)

/**
 * Segmented filter with a pill that slides (spring) to the selected tab, stretching slightly
 * while it moves; labels cross-fade colour and the pressed tab squishes.
 */
@Composable
fun PromptButtonGroup(
    selected: HomeTab,
    onSelected: (HomeTab) -> Unit,
) {
    val selectedIndex = Tabs.indexOfFirst { it.tab == selected }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(4.dp)
    ) {
        val segment = maxWidth / Tabs.size
        val pillOffset by animateDpAsState(
            targetValue = segment * selectedIndex,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "pillOffset"
        )
        // Stretch while travelling, settle when it lands.
        val travel = ((pillOffset - segment * selectedIndex).value / segment.value).let { if (it < 0) -it else it }
        val stretch = 1f + (travel.coerceAtMost(1f) * 0.18f)

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segment)
                .fillMaxHeight()
                .graphicsLayer { scaleX = stretch; scaleY = 1f - (stretch - 1f) * 0.4f }
                .shadow(6.dp, RoundedCornerShape(50), ambientColor = FilterAccent, spotColor = FilterAccent)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(Color(0xFFFFB020), FilterAccent, Color(0xFFF08A00))))
        )

        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            Tabs.forEach { spec ->
                FilterSegment(
                    spec = spec,
                    isSelected = spec.tab == selected,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = {
                        if (spec.tab != selected) {
                            Haptics.vibrateClick()
                            onSelected(spec.tab)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun FilterSegment(
    spec: TabSpec,
    isSelected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed) 0.9f else 1f, spring(dampingRatio = 0.5f), label = "segScale")
    val content by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.background
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        label = "segColor"
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (isSelected) 0f else -12f,
        animationSpec = spring(dampingRatio = 0.4f),
        label = "segIcon"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            spec.icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = iconRotation }
        )
        Spacer(Modifier.width(6.dp))
        Text(
            spec.label,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
