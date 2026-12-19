package ai.achaialabs.helios.heliosApp.ui.promptDetail.components

import ai.achaialabs.helios.heliosApp.domain.model.Tool
import ai.achaialabs.helios.heliosApp.ui.promptDetail.CosmicAccent
import ai.achaialabs.helios.personalai.ui.HeliosAiGlyph
import ai.achaialabs.helios.personalai.ui.HeliosAiGradient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** What the one main button does right now. */
enum class PromptAccess { UNLOCKED, NEEDS_AD, NEEDS_PRO }

/**
 * The single place to act on a prompt, built so anyone can get it done in one tap:
 * one big button (unlock, or copy & open the best app), then the other apps it works in.
 * Personalising lives in the floating Helios AI button.
 */
@Composable
fun PromptActionPanel(
    access: PromptAccess,
    isAdLoading: Boolean,
    adFreeMinutes: Int,
    bestTool: Tool?,
    otherTools: List<Tool>,
    onUnlockWithAd: () -> Unit,
    onGetPro: () -> Unit,
    onOpenTool: (Tool) -> Unit,
    onCopy: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Locked: the reveal button sits on the prompt itself, so no second big button here.
        if (access == PromptAccess.UNLOCKED) MainButton(
            access = access,
            isAdLoading = isAdLoading,
            bestTool = bestTool,
            onUnlockWithAd = onUnlockWithAd,
            onGetPro = onGetPro,
            onOpenTool = onOpenTool,
            onCopy = onCopy
        )
        if (otherTools.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (access == PromptAccess.UNLOCKED) "Also works in" else "Works in",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    otherTools.forEach { tool ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { if (access == PromptAccess.UNLOCKED) onOpenTool(tool) else if (access == PromptAccess.NEEDS_AD) onUnlockWithAd() else onGetPro() },
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(model = tool.iconUrl, contentDescription = tool.name, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainButton(
    access: PromptAccess,
    isAdLoading: Boolean,
    bestTool: Tool?,
    onUnlockWithAd: () -> Unit,
    onGetPro: () -> Unit,
    onOpenTool: (Tool) -> Unit,
    onCopy: () -> Unit
) {
    Button(
        onClick = {
            when (access) {
                PromptAccess.NEEDS_AD -> onUnlockWithAd()
                PromptAccess.NEEDS_PRO -> onGetPro()
                PromptAccess.UNLOCKED -> if (bestTool != null) onOpenTool(bestTool) else onCopy()
            }
        },
        enabled = !(access == PromptAccess.NEEDS_AD && isAdLoading),
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CosmicAccent, contentColor = Color.Black)
    ) {
        when {
            access == PromptAccess.NEEDS_AD && isAdLoading -> {
                CircularProgressIndicator(Modifier.size(20.dp), color = Color.Black, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Loading ad…", fontWeight = FontWeight.Bold)
            }

            access == PromptAccess.NEEDS_AD -> {
                Icon(Icons.Rounded.LockOpen, null, Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text("Unlock prompt", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Free · watch a short video",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black.copy(alpha = 0.65f)
                    )
                }
            }

            access == PromptAccess.NEEDS_PRO -> {
                Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text("Unlock with Pro", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Premium prompt",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black.copy(alpha = 0.65f)
                    )
                }
            }

            bestTool != null -> {
                AsyncImage(
                    model = bestTool.iconUrl,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(Color.White)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Copy & open in ${bestTool.name}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
            }

            else -> {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Copy prompt", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}
