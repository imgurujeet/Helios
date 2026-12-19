package ai.achaialabs.helios.heliosApp.ui.promptDetail.components

import ai.achaialabs.helios.personalai.ui.HeliosAiGlyph
import ai.achaialabs.helios.personalai.ui.HeliosAiGradient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Floating Helios AI button: "Make it mine". Expanded with its label at the top of the page,
 * just the glyph while scrolling. On a set it asks: this one, or the whole set.
 *
 * @param locked premium prompt and the user isn't Pro: tapping leads to Pro.
 */
/** Near-black plum for the icon on the amber→violet button. */
private val GlyphInk = Color(0xFF1E0F2E)

@Composable
fun MakeItMineFab(
    expanded: Boolean,
    setSize: Int,
    locked: Boolean,
    onMakeItMine: () -> Unit,
    onMakeSetMine: () -> Unit,
    onLocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    val brand = remember { Brush.linearGradient(HeliosAiGradient.colors) }

    Box(modifier) {
        Row(
            modifier = Modifier
                .shadow(12.dp, RoundedCornerShape(50), ambientColor = HeliosAiGradient.Coral, spotColor = HeliosAiGradient.Coral)
                .clip(RoundedCornerShape(50))
                .background(brand)
                .clickable {
                    when {
                        locked -> onLocked()
                        setSize > 1 -> menuOpen = true
                        else -> onMakeItMine()
                    }
                }
                .height(56.dp)
                .padding(start = 10.dp, end = if (expanded) 18.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Deep plum glyph: readable on the bright gradient, still slowly rotating.
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                if (locked) Icon(Icons.Rounded.Lock, null, tint = GlyphInk, modifier = Modifier.size(20.dp))
                else HeliosAiGlyph(size = 32.dp, rotate = true, tint = GlyphInk)
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Make it mine",
                        color = GlyphInk,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            shape = RoundedCornerShape(16.dp)
        ) {
            DropdownMenuItem(
                text = { Text("Just this one") },
                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = HeliosAiGradient.Coral) },
                onClick = {
                    menuOpen = false
                    onMakeItMine()
                }
            )
            DropdownMenuItem(
                text = { Text("All $setSize in this set") },
                leadingIcon = { Icon(Icons.Rounded.ViewCarousel, null, tint = HeliosAiGradient.Coral) },
                onClick = {
                    menuOpen = false
                    onMakeSetMine()
                }
            )
        }
    }
}
