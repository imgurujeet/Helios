package ai.achaialabs.helios.heliosApp.ui.videos.reels

import ai.achaialabs.helios.heliosApp.domain.model.GuideStep
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import ai.achaialabs.helios.heliosApp.domain.model.Tool
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.CosmicGate
import ai.achaialabs.helios.heliosApp.ui.promptDetail.components.PromptContentCard
import ai.achaialabs.helios.heliosApp.utils.rememberExternalAppLauncher
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

private val Accent = Color(0xFFF59E0B)

/** A tool the user can open from the guide, resolved against the synced `tool` table. */
private data class ResolvedTool(
    val packageId: String?,
    val name: String,
    val iconUrl: String?,
    val reason: String?,
    val url: String?
)

/**
 * "Instructions" for a video prompt: best tool, the prompt to copy, step-by-step guide,
 * other tools and tips. Locked behind [CosmicGate] exactly like the prompt detail screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoGuideSheet(
    prompt: Prompt,
    tools: List<Tool>,
    isPro: Boolean,
    isRevealed: Boolean,
    isAdFreeActive: Boolean,
    adFreeMinutes: Int,
    isAdLoading: Boolean,
    onReveal: () -> Unit,
    onSubscribe: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val guide = prompt.videoGuide
    val toolsById = remember(tools) { tools.associateBy { it.id } }

    val resolved = remember(prompt, toolsById) { resolveTools(prompt, toolsById) }
    val bestTool = resolved.firstOrNull()
    val otherTools = resolved.drop(1)
    val steps = remember(prompt, bestTool) { guide?.steps?.takeIf { it.isNotEmpty() } ?: fallbackSteps(prompt, bestTool) }

    val launcher = rememberExternalAppLauncher()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current

    // Copies the prompt (so a manual paste works too) and opens the tool with it.
    val openTool: (ResolvedTool) -> Unit = { tool ->
        clipboard.setText(AnnotatedString(prompt.content.promptText))
        val webUrl = tool.url ?: "https://www.google.com/search?q=${tool.name.trim().replace(' ', '+')}"
        if (tool.packageId.isNullOrBlank()) {
            uriHandler.openUri(webUrl)
        } else {
            launcher.launch(
                packageId = tool.packageId,
                fallbackUrl = webUrl,
                promptText = prompt.content.promptText
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "How to make this video",
                style = MaterialTheme.typography.labelLarge,
                color = Accent,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = prompt.content.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                guide?.difficulty?.let { InfoChip(Icons.Rounded.SignalCellularAlt, it.replaceFirstChar(Char::uppercase)) }
                guide?.estimatedMinutes?.let { InfoChip(Icons.Rounded.Schedule, "~$it min") }
                InfoChip(Icons.Rounded.AutoAwesome, "${steps.size} steps")
                if (prompt.isPremium) InfoChip(Icons.Rounded.WorkspacePremium, "Pro")
            }

            Spacer(Modifier.height(16.dp))

            CosmicGate(
                isPremium = prompt.isPremium,
                isPro = isPro,
                isRevealed = isRevealed,
                isAdFreeActive = isAdFreeActive,
                isAdLoading = isAdLoading,
                adFreeMinutes = adFreeMinutes,
                onRevealClick = onReveal,
                onSubscribeClick = onSubscribe
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

                    guide?.summary?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }

                    bestTool?.let { tool ->
                        BestToolCard(
                            tool = tool,
                            reason = guide?.bestToolReason ?: tool.reason,
                            onOpen = { openTool(tool) }
                        )
                    }

                    SectionTitle("The prompt")
                    PromptContentCard(prompt = prompt.content.promptText)

                    SectionTitle("Step by step")
                    steps.forEachIndexed { index, step ->
                        StepRow(
                            number = index + 1,
                            step = step,
                            stepTool = step.toolId?.let { id -> resolved.firstOrNull { it.packageId == id } },
                            onOpenTool = openTool
                        )
                    }

                    if (otherTools.isNotEmpty()) {
                        SectionTitle("Other tools that work")
                        otherTools.forEach { tool ->
                            ToolRow(tool = tool, onClick = { openTool(tool) })
                        }
                    }

                    guide?.tips?.takeIf { it.isNotEmpty() }?.let { tips ->
                        SectionTitle("Pro tips")
                        tips.forEach { tip ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = Accent,
                                    modifier = Modifier.size(18.dp).padding(top = 2.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(tip, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Best tool first, then the others, without duplicates.
 * Order of trust: guide.best_tool_id -> guide.tools -> the prompt's recommended tool.
 */
private fun resolveTools(prompt: Prompt, toolsById: Map<String, Tool>): List<ResolvedTool> {
    val guide = prompt.videoGuide
    val result = mutableListOf<ResolvedTool>()

    fun add(id: String?, name: String?, reason: String?, url: String?) {
        val known = id?.let { toolsById[it] }
        val displayName = known?.name ?: name?.takeIf { it.isNotBlank() } ?: return
        if (result.any { (id != null && it.packageId == id) || it.name.equals(displayName, true) }) return
        result += ResolvedTool(
            packageId = id ?: known?.id,
            name = displayName,
            iconUrl = known?.iconUrl?.takeIf { it.isNotBlank() },
            reason = reason,
            url = url
        )
    }

    guide?.bestToolId?.let { bestId ->
        val fromList = guide.tools.firstOrNull { it.toolId == bestId }
        add(bestId, fromList?.name, fromList?.reason, fromList?.url)
    }
    guide?.tools?.forEach { add(it.toolId, it.name, it.reason, it.url) }
    prompt.recommendedTools?.takeIf { it.id.isNotBlank() }?.let { add(it.id, it.name, null, null) }
    return result
}

/** Used until the backend has a guide for this video. */
private fun fallbackSteps(prompt: Prompt, bestTool: ResolvedTool?): List<GuideStep> = buildList {
    add(GuideStep("Copy the prompt", "Tap the copy icon on the prompt above."))
    add(
        GuideStep(
            title = "Open ${bestTool?.name ?: "your AI video tool"}",
            description = "Paste the prompt into the text box.",
            toolId = bestTool?.packageId
        )
    )
    prompt.content.description?.takeIf { it.isNotBlank() }?.let {
        add(GuideStep("Follow the instructions", it))
    }
    add(GuideStep("Generate and refine", "Generate, compare the result with this video and tweak the prompt if needed."))
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun InfoChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ToolIcon(tool: ResolvedTool, size: Int) {
    if (tool.iconUrl != null) {
        AsyncImage(
            model = tool.iconUrl,
            contentDescription = tool.name,
            modifier = Modifier.size(size.dp).clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Text(tool.name.take(1).uppercase(), color = Accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BestToolCard(tool: ResolvedTool, reason: String?, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, Accent.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .background(Accent.copy(alpha = 0.08f))
            .padding(16.dp)
    ) {
        Text("BEST TOOL", style = MaterialTheme.typography.labelSmall, color = Accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolIcon(tool, size = 40)
            Spacer(Modifier.width(12.dp))
            Text(
                text = tool.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
        reason?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black)
        ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Copy prompt & open ${tool.name}", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StepRow(
    number: Int,
    step: GuideStep,
    stepTool: ResolvedTool?,
    onOpenTool: (ResolvedTool) -> Unit
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Accent),
            contentAlignment = Alignment.Center
        ) {
            Text(number.toString(), color = Color.Black, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (step.title.isNotBlank()) {
                Text(step.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            if (step.description.isNotBlank()) {
                Text(
                    step.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            stepTool?.let { tool ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Open ${tool.name} →",
                    color = Accent,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clickable { onOpenTool(tool) }
                )
            }
        }
    }
}

@Composable
private fun ToolRow(tool: ResolvedTool, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolIcon(tool, size = 32)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(tool.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            tool.reason?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open ${tool.name}", tint = Accent)
    }
}
