package ai.achaialabs.helios.heliosApp.ui.promptDetail.components

import ai.achaialabs.helios.personalai.ui.HeliosAiGlyph
import ai.achaialabs.helios.personalai.ui.HeliosAiGradient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Entry from a library prompt into Helios Personal AI.
 *
 * Built on theme surfaces (not tinted see-through colours), so it reads well
 * in both light and dark themes. A thin brand-gradient border ties it to the
 * Personal AI look.
 *
 * @param locked premium prompt and the user isn't Pro: the card says so and
 *               [onClick] should lead to the upgrade flow, never the AI.
 */
@Composable
fun PersonalizePromptCard(
    firstName: String? = null,
    locked: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val colors = MaterialTheme.colorScheme
    val brand = Brush.linearGradient(listOf(HeliosAiGradient.Amber, HeliosAiGradient.Coral, HeliosAiGradient.Violet))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, if (locked) Brush.linearGradient(listOf(colors.outlineVariant, colors.outlineVariant)) else brand, shape)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeliosAiGlyph(size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        locked -> "Personalise with Pro"
                        firstName != null -> "Make it yours, $firstName"
                        else -> "Make it yours"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (locked) "This is a premium prompt. Upgrade to unlock it and make it yours."
                    else "Helios rewrites this prompt with your name, look and style.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (locked) Brush.linearGradient(listOf(colors.surfaceVariant, colors.surfaceVariant)) else brand),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (locked) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = if (locked) "Premium" else "Personalise",
                    tint = if (locked) colors.onSurfaceVariant else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (!locked) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Hint(Icons.Rounded.TextFields, "Your name")
                Hint(Icons.Rounded.Face, "Your look")
                Hint(Icons.Rounded.Palette, "Your style")
            }
        }
    }
}

@Composable
private fun Hint(icon: ImageVector, text: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = HeliosAiGradient.Coral, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
