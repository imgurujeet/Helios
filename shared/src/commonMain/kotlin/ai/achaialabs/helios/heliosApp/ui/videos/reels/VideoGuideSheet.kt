package ai.achaialabs.helios.heliosApp.ui.videos.reels

import ai.achaialabs.helios.heliosApp.domain.model.GuideMode
import ai.achaialabs.helios.heliosApp.domain.model.GuideStep
import ai.achaialabs.helios.heliosApp.domain.model.Prompt
import ai.achaialabs.helios.heliosApp.domain.model.Tool
import ai.achaialabs.helios.heliosApp.editor.EditorFeature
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import helios.shared.generated.resources.Res
import helios.shared.generated.resources.ic_star_orbit
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource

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
 * "Instructions" for a video prompt. The guide (summary, best tool, steps, tools, tips) is
 * open to everyone; only the prompt text is locked. Free videos: one rewarded ad reveals every
 * prompt of the video (and grants the ad-free minutes). Premium videos: Pro only.
 *
 * Two layouts, picked by the admin panel:
 *  - steps: numbered steps, each one can carry its own prompt (no single video-wide prompt);
 *  - prompt: just the prompt, no steps.
 * Guides without step prompts keep the old layout: one prompt card, then the steps.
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
    onDismiss: () -> Unit,
    /** "Edit my video like this": open to every user, outside the prompt lock. Null hides it. */
    onEditMyVideo: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val guide = prompt.videoGuide
    val toolsById = remember(tools) { tools.associateBy { it.id } }

    val resolved = remember(prompt, toolsById) { resolveTools(prompt, toolsById) }
    val bestTool = resolved.firstOrNull()
    val otherTools = resolved.drop(1)

    val promptOnly = guide?.mode == GuideMode.PROMPT
    val stepPrompts = guide?.hasStepPrompts == true && !promptOnly
    val steps = remember(prompt, bestTool) {
        when {
            promptOnly -> emptyList()
            else -> guide?.steps?.takeIf { it.isNotEmpty() } ?: fallbackSteps(prompt, bestTool)
        }
    }
    val mainPrompt = prompt.content.promptText.takeIf { it.isNotBlank() && !stepPrompts }
    val promptCount = if (stepPrompts) steps.count { !it.prompt.isNullOrBlank() } else if (mainPrompt != null) 1 else 0

    // Ad-free time doesn't unlock video prompts: each new video needs its own ad (or Pro).
    val unlocked = isPro || (!prompt.isPremium && isRevealed)
    val lock = PromptLock(
        unlocked = unlocked,
        isPremium = prompt.isPremium,
        isAdLoading = isAdLoading,
        adFreeMinutes = adFreeMinutes,
        promptCount = promptCount,
        onReveal = onReveal,
        onSubscribe = onSubscribe
    )

    val launcher = rememberExternalAppLauncher()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current

    // Opens a tool; when the prompt is unlocked it is copied (so a manual paste works too)
    // and handed to the app. A locked prompt is never copied.
    val openTool: (ResolvedTool, String?) -> Unit = { tool, text ->
        val shared = text?.takeIf { unlocked && it.isNotBlank() }
        shared?.let { clipboard.setText(AnnotatedString(it)) }
        val webUrl = tool.url ?: "https://www.google.com/search?q=${tool.name.trim().replace(' ', '+')}"
        if (tool.packageId.isNullOrBlank()) {
            uriHandler.openUri(webUrl)
        } else {
            launcher.launch(packageId = tool.packageId, fallbackUrl = webUrl, promptText = shared.orEmpty())
        }
    }
    val firstPrompt = mainPrompt ?: steps.firstNotNullOfOrNull { it.prompt?.takeIf(String::isNotBlank) }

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
                text = "HOW TO MAKE THIS VIDEO",
                style = MaterialTheme.typography.labelMedium,
                color = Accent,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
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
                if (steps.isNotEmpty()) InfoChip(Icons.Rounded.FormatListNumbered, "${steps.size} steps")
                if (promptCount > 0) {
                    InfoChip(Icons.Rounded.AutoAwesome, if (promptCount == 1) "1 prompt" else "$promptCount prompts")
                }
                if (prompt.isPremium) InfoChip(Icons.Rounded.WorkspacePremium, "Pro")
            }

            Spacer(Modifier.height(16.dp))

            if (onEditMyVideo != null) {
                EditMyVideoCard(onClick = onEditMyVideo)
                Spacer(Modifier.height(20.dp))
            } else if (!EditorFeature.RELEASED) {
                EditComingSoonCard()
                Spacer(Modifier.height(20.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                guide?.summary?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                bestTool?.let { tool ->
                    BestToolCard(
                        tool = tool,
                        reason = guide?.bestToolReason ?: tool.reason,
                        copiesPrompt = unlocked && firstPrompt != null,
                        onOpen = { openTool(tool, firstPrompt) }
                    )
                }

                if (!unlocked && promptCount > 0) UnlockBanner(lock)

                mainPrompt?.let {
                    SectionTitle("The prompt")
                    GuidePrompt(text = it, lock = lock)
                }

                if (steps.isNotEmpty()) {
                    SectionTitle("Step by step")
                    Column {
                        steps.forEachIndexed { index, step ->
                            StepRow(
                                number = index + 1,
                                isLast = index == steps.lastIndex,
                                step = step,
                                lock = lock,
                                stepTool = step.toolId?.let { id -> resolved.firstOrNull { it.packageId == id } },
                                onOpenTool = { tool -> openTool(tool, step.prompt ?: firstPrompt) }
                            )
                        }
                    }
                }

                if (otherTools.isNotEmpty()) {
                    SectionTitle("Other tools that work")
                    otherTools.forEach { tool ->
                        ToolRow(tool = tool, onClick = { openTool(tool, firstPrompt) })
                    }
                }

                guide?.tips?.takeIf { it.isNotEmpty() }?.let { tips ->
                    SectionTitle("Pro tips")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Accent.copy(alpha = 0.07f))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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

/** Everything a prompt card needs to know about the lock. */
private class PromptLock(
    val unlocked: Boolean,
    val isPremium: Boolean,
    val isAdLoading: Boolean,
    val adFreeMinutes: Int,
    val promptCount: Int,
    val onReveal: () -> Unit,
    val onSubscribe: () -> Unit
)

/** One line above the prompts: what is hidden and how one action reveals all of it. */
@Composable
private fun UnlockBanner(lock: PromptLock) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        val what = if (lock.promptCount == 1) "The prompt is hidden." else "${lock.promptCount} prompts are hidden."
        val how = if (lock.isPremium) "Pro unlocks them." else "Watch one short ad to reveal them all."
        Text("$what $how", style = MaterialTheme.typography.bodySmall)
    }
}

/** A prompt: copyable when unlocked, a masked card with the reveal action when locked. */
@Composable
private fun GuidePrompt(text: String, lock: PromptLock) {
    AnimatedContent(targetState = lock.unlocked, label = "prompt-lock") { unlocked ->
        if (unlocked) PromptCard(text) else LockedPromptCard(lock)
    }
}

@Composable
private fun PromptCard(text: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "PROMPT",
                style = MaterialTheme.typography.labelSmall,
                color = Accent,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(text))
                copied = true
            }) {
                Icon(
                    if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Accent
                )
                Spacer(Modifier.width(6.dp))
                Text(if (copied) "Copied" else "Copy", color = Accent, fontWeight = FontWeight.SemiBold)
            }
        }
        SelectionContainer {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

/** Masked prompt: fake lines (the real text is never drawn) under a reveal button. */
@Composable
private fun LockedPromptCard(lock: PromptLock) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(1f, 0.92f, 0.97f, 0.6f).forEach { fraction ->
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                )
            }
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = if (lock.isPremium) lock.onSubscribe else lock.onReveal,
                enabled = !lock.isAdLoading,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black)
            ) {
                if (lock.isAdLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                    Spacer(Modifier.width(8.dp))
                    Text("Loading ad…", fontWeight = FontWeight.SemiBold)
                } else if (lock.isPremium) {
                    Icon(painterResource(Res.drawable.ic_star_orbit), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with Pro", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (lock.promptCount > 1) "Watch ad to reveal all" else "Watch ad to reveal", fontWeight = FontWeight.SemiBold)
                }
            }
            if (!lock.isPremium) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Free · short video · ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "or Get Pro",
                        style = MaterialTheme.typography.labelSmall,
                        color = Accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = lock.onSubscribe)
                    )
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
@Composable
private fun EditMyVideoCard(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Accent, Color(0xFFFF6B6B), Color(0xFF8B5CF6))))
            .padding(16.dp)
    ) {
        Text(
            text = "Skip the steps",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Send your own video and Helios AI edits it like this one: cuts, captions and music.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f)
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Edit my video like this", fontWeight = FontWeight.Bold)
        }
    }
}

/** Teaser for AI video editing until [EditorFeature.RELEASED]. */
@Composable
private fun EditComingSoonCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Accent.copy(alpha = 0.10f), Color(0xFF8B5CF6).copy(alpha = 0.10f))))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(Accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("AI edit my video", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(
                    "SOON",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Accent.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Text(
                "Send your own clip and Helios AI edits it like this one. Coming in the next update.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun fallbackSteps(prompt: Prompt, bestTool: ResolvedTool?): List<GuideStep> = buildList {
    add(GuideStep("Copy the prompt", "Tap Copy on the prompt above."))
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
private fun BestToolCard(tool: ResolvedTool, reason: String?, copiesPrompt: Boolean, onOpen: () -> Unit) {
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
            Text(if (copiesPrompt) "Copy prompt & open ${tool.name}" else "Open ${tool.name}", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun StepRow(
    number: Int,
    isLast: Boolean,
    step: GuideStep,
    lock: PromptLock,
    stepTool: ResolvedTool?,
    onOpenTool: (ResolvedTool) -> Unit
) {
    val lineColor = Accent.copy(alpha = 0.3f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Number + the line down to the next step.
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(30.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Accent),
                contentAlignment = Alignment.Center
            ) {
                Text(number.toString(), color = Color.Black, fontWeight = FontWeight.Bold)
            }
            if (!isLast) {
                Box(
                    Modifier
                        .padding(vertical = 4.dp)
                        .width(2.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(lineColor)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 4.dp, bottom = if (isLast) 0.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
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
            step.prompt?.takeIf { it.isNotBlank() }?.let {
                Spacer(Modifier.height(2.dp))
                GuidePrompt(text = it, lock = lock)
            }
            stepTool?.let { tool ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenTool(tool) }
                        .background(Accent.copy(alpha = 0.12f))
                        .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolIcon(tool, size = 22)
                    Spacer(Modifier.width(8.dp))
                    Text("Open ${tool.name}", color = Accent, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
                }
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
