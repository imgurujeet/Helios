package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.engine.SlotKind
import ai.achaialabs.helios.personalai.engine.KeyPoint
import ai.achaialabs.helios.personalai.engine.PointKind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.delay
import ai.achaialabs.helios.personalai.model.AiTool
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

// ---------------------------------------------------------------------------
// User message
// ---------------------------------------------------------------------------

@Composable
internal fun UserBubble(turn: UserTurn) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        turn.base?.let { base ->
            BaseCard(base, Modifier.widthIn(max = 280.dp))
            Spacer(Modifier.height(6.dp))
        }
        Text(
            turn.text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

/** A library prompt attached to a message or to the composer. */
@Composable
internal fun BaseCard(base: BaseRef, modifier: Modifier = Modifier, onRemove: (() -> Unit)? = null) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            if (base.imageUrl != null) {
                AsyncImage(
                    model = base.imageUrl, contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp)
                )
            } else {
                HeliosAiGlyph(size = 24.dp, rotate = false)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f, fill = false)) {
            Text("Library prompt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(base.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, "Remove library prompt", modifier = Modifier.size(16.dp))
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Assistant: shared avatar layout
// ---------------------------------------------------------------------------

@Composable
private fun AssistantRow(working: Boolean = false, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        HeliosAiGlyph(size = 30.dp, intensity = if (working) 1f else 0f)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).animateContentSize()) { content() }
    }
}

@Composable
internal fun TypingIndicator(label: String) {
    val t = rememberInfiniteTransition(label = "typing")
    val phase by t.animateFloat(0f, 3f, infiniteRepeatable(tween(1200), RepeatMode.Restart), label = "dots")
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        repeat(3) { i ->
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .size(6.dp)
                    .graphicsLayer { alpha = if (phase.toInt() == i) 1f else 0.3f }
                    .clip(CircleShape)
                    .background(HeliosAiGradient.Coral)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Assistant: short chat reply ("hi", "thanks")
// ---------------------------------------------------------------------------

@Composable
internal fun AssistantTextBubble(turn: AssistantText, speaking: Boolean = false, onSpeak: (() -> Unit)? = null) {
    AssistantRow {
        Text(turn.text, style = MaterialTheme.typography.bodyLarge)
        if (onSpeak != null) SpeakButton(speaking, onSpeak)
    }
}

/** Listen to a reply; tap again to stop. */
@Composable
internal fun SpeakButton(speaking: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            if (speaking) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
            if (speaking) "Stop reading" else "Read aloud",
            modifier = Modifier.size(20.dp),
            tint = if (speaking) HeliosColors.SunOrange else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------------------
// Assistant: the prompt's key points, keep or change each one
// ---------------------------------------------------------------------------

private fun PointKind.icon(): ImageVector = when (this) {
    PointKind.TEXT -> Icons.Rounded.TextFields
    PointKind.PERSON -> Icons.Rounded.Face
    PointKind.OUTFIT -> Icons.Rounded.Checkroom
    PointKind.BACKGROUND -> Icons.Rounded.Palette
    PointKind.SETTING -> Icons.Rounded.Place
    PointKind.STYLE -> Icons.Rounded.Brush
    PointKind.LIGHTING -> Icons.Rounded.WbSunny
    PointKind.ERA -> Icons.Rounded.History
    PointKind.RATIO -> Icons.Rounded.AspectRatio
}

@Composable
internal fun CustomizeCard(turn: CustomizeTurn, onSubmit: (Map<String, String>, Boolean) -> Unit) {
    AssistantRow {
        val onlyRequired = turn.points.all { it.required }
        Text(
            when {
                onlyRequired && turn.points.singleOrNull()?.slot?.kind == SlotKind.NAME -> "What name should it show?"
                onlyRequired -> "I need a bit of text from you"
                else -> "Make it yours"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (turn.answered) {
            Spacer(Modifier.height(4.dp))
            Text(turn.summary.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@AssistantRow
        }
        Text(
            if (onlyRequired) "It goes straight into your prompt." else if (turn.points.size == 1) "I found 1 thing you can change. Keep it or tweak it." else "I found ${turn.points.size} things you can change. Keep or tweak each one.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val values = remember(turn.id) { mutableStateMapOf<String, String>().apply { turn.points.forEach { put(it.key, it.value) } } }
        var rememberIt by remember(turn.id) { mutableStateOf(true) }
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
        ) {
            turn.points.forEachIndexed { index, point ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)))
                }
                PointRow(
                    point = point,
                    value = values[point.key].orEmpty(),
                    onChange = { values[point.key] = it }
                )
            }
        }

        if (turn.canRemember) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { rememberIt = !rememberIt }.padding(end = 8.dp)
            ) {
                Checkbox(
                    checked = rememberIt,
                    onCheckedChange = { rememberIt = it },
                    colors = CheckboxDefaults.colors(checkedColor = HeliosColors.SunOrange)
                )
                Text("Remember my details for next time", style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = { onSubmit(values.toMap(), rememberIt) },
            colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Create my prompt", fontWeight = FontWeight.SemiBold)
        }
        if (!onlyRequired) {
            TextButton(
                onClick = { onSubmit(turn.points.associate { it.key to it.value }, false) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Keep everything as is", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** One key point: icon + label, an inline field, and one-tap suggestions. */
@Composable
private fun PointRow(point: KeyPoint, value: String, onChange: (String) -> Unit) {
    val isDefault = value == point.value
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(HeliosColors.SunOrange.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(point.kind.icon(), null, tint = HeliosColors.SunOrange, modifier = Modifier.size(16.dp)) }
            Spacer(Modifier.width(10.dp))
            Text(point.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            when {
                !isDefault && point.value.isNotBlank() -> Text(
                    "Undo",
                    style = MaterialTheme.typography.labelMedium,
                    color = HeliosColors.Accent,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onChange(point.value) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                point.fromContext -> SmallTag("Saved")
            }
        }
        Spacer(Modifier.height(8.dp))
        TextField(
            value = value,
            onValueChange = onChange,
            placeholder = { Text(point.hint.ifBlank { "Type here" }, style = MaterialTheme.typography.bodyMedium) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = HeliosColors.SunOrange
            )
        )
        if (point.suggestions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                point.suggestions.take(5).forEach { option ->
                    val picked = value.equals(option, ignoreCase = true)
                    Text(
                        option,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (picked) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (picked) HeliosColors.SunOrange else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
                            .clickable { onChange(option) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// What the assistant is doing right now (changes while it works)
// ---------------------------------------------------------------------------

private val BUILD_STEPS = listOf("Reading your request", "Finding the key details", "Adding your personal touch", "Writing your prompt")
private val POLISH_STEPS = listOf("Waking up Gemma", "Reading your prompt", "Rewriting for clarity", "Checking every detail", "Almost there")

@Composable
internal fun WorkingStatus(steps: List<String>, stepMillis: Long = 900) {
    var step by remember(steps) { mutableStateOf(0) }
    LaunchedEffect(steps) {
        while (true) {
            delay(stepMillis)
            step = (step + 1).coerceAtMost(steps.lastIndex)
        }
    }
    Column(Modifier.padding(top = 4.dp)) {
        AnimatedContent(
            targetState = steps[step],
            transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 }) },
            label = "step"
        ) { label -> TypingIndicator(label) }
        Spacer(Modifier.height(8.dp))
        // Little progress dots, one per step.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            steps.indices.forEach { i ->
                Box(
                    Modifier.height(3.dp).width(if (i == step) 18.dp else 8.dp).clip(RoundedCornerShape(50))
                        .background(if (i <= step) HeliosColors.SunOrange else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Assistant reply with the personalised prompt
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReplyBubble(
    turn: ReplyTurn,
    onCopy: (String) -> Unit,
    onEdit: () -> Unit,
    onEditChange: (String) -> Unit,
    onSaveEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenInTool: (AiTool, String) -> Unit,
    canRegenerate: Boolean,
    onPolish: (() -> Unit)? = null,
    speaking: Boolean = false,
    onSpeak: (() -> Unit)? = null
) {
    AssistantRow(working = turn.working) {
        val result = turn.result
        if (turn.working || result == null) {
            WorkingStatus(if (turn.request.variation > 0) listOf("Trying another version", "Mixing it up", "Writing your prompt") else BUILD_STEPS, stepMillis = 350)
            return@AssistantRow
        }
        if (turn.polishing) {
            WorkingStatus(POLISH_STEPS, stepMillis = 6000)
            return@AssistantRow
        }

        Text(result.explanation, style = MaterialTheme.typography.bodyLarge)
        result.notice?.let {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Info, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))

        if (turn.editing) {
            OutlinedTextField(
                value = turn.edited,
                onValueChange = onEditChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 5,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HeliosColors.SunOrange,
                    cursorColor = HeliosColors.SunOrange
                )
            )
            Row(Modifier.padding(top = 6.dp)) {
                Button(
                    onClick = onSaveEdit,
                    colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White),
                    shape = RoundedCornerShape(50)
                ) { Text("Save") }
                TextButton(onClick = onCancelEdit) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            return@AssistantRow
        }

        // The prompt: compact and scrollable inside, so long prompts don't take over the chat.
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "YOUR PROMPT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                SmallTag(result.engine.short, highlighted = true)
                IconButton(onClick = { onCopy(result.prompt) }) {
                    Icon(Icons.Rounded.ContentCopy, "Copy", modifier = Modifier.size(18.dp), tint = HeliosColors.SunOrange)
                }
            }
            SelectionContainer {
                Text(
                    result.prompt,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                )
            }
        }

        // Actions
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
            IconButton(onClick = { onCopy(result.prompt) }) {
                Icon(Icons.Rounded.ContentCopy, "Copy", modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, "Edit", modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRegenerate, enabled = canRegenerate) {
                Icon(Icons.Rounded.Refresh, "Regenerate", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onSpeak != null) SpeakButton(speaking, onSpeak)
            if (onPolish != null) {
                Spacer(Modifier.width(4.dp))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(HeliosColors.SunOrange.copy(alpha = 0.12f))
                        .clickable(enabled = canRegenerate, onClick = onPolish)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = HeliosColors.SunOrange, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Polish with Gemma", style = MaterialTheme.typography.labelMedium, color = HeliosColors.SunOrange)
                }
            }
            Spacer(Modifier.weight(1f))
            result.usedContext.map { it.category.short }.distinct().take(2).forEach {
                Spacer(Modifier.width(4.dp)); SmallTag(it)
            }
        }

        // Open in: one tap copies the prompt and opens the AI app.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Open in", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AiTool.entries.forEach { tool -> ToolIcon(tool) { onOpenInTool(tool, result.prompt) } }
        }
    }
}

/** Round AI-tool button with the tool's logo. */
@Composable
internal fun ToolIcon(tool: AiTool, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = tool.logoUrl,
            contentDescription = "Open in ${tool.title}",
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Public site icon for each tool (no personal data is sent). */
internal val AiTool.logoUrl: String
    get() = "https://www.google.com/s2/favicons?sz=128&domain=" + when (this) {
        AiTool.GEMINI -> "gemini.google.com"
        AiTool.CHATGPT -> "chatgpt.com"
        AiTool.COPILOT -> "copilot.microsoft.com"
        AiTool.CLAUDE -> "claude.ai"
        AiTool.GROK -> "grok.com"
        AiTool.PERPLEXITY -> "perplexity.ai"
    }

@Composable
internal fun ErrorBubble(turn: ErrorTurn, onRetry: () -> Unit) {
    AssistantRow {
        Text(turn.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry) { Text("Try again", color = HeliosColors.Accent) }
    }
}

// ---------------------------------------------------------------------------
// Composer pinned to the bottom
// ---------------------------------------------------------------------------

@Composable
internal fun ChatComposer(
    input: String,
    onInputChange: (String) -> Unit,
    pendingBase: BaseRef?,
    onRemoveBase: () -> Unit,
    isWorking: Boolean,
    hasConversation: Boolean,
    onOpenLibrary: () -> Unit,
    onSend: () -> Unit,
    onVoice: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val canSend = !isWorking && (input.isNotBlank() || pendingBase != null)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    val brand = Brush.linearGradient(listOf(HeliosAiGradient.Amber, HeliosAiGradient.Coral, HeliosAiGradient.Violet))
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(
                width = if (focused) 1.5.dp else 1.dp,
                brush = if (focused) brand else Brush.linearGradient(listOf(colors.outlineVariant.copy(alpha = 0.6f), colors.outlineVariant.copy(alpha = 0.6f))),
                shape = shape
            )
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        pendingBase?.let {
            BaseCard(it, Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), onRemove = onRemoveBase)
        }
        TextField(
            value = input,
            onValueChange = onInputChange,
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            maxLines = 6,
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = {
                Text(
                    when {
                        pendingBase != null -> "Add details, or just send…"
                        hasConversation -> "Ask for a change…"
                        else -> "Describe what you want to create…"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant.copy(alpha = 0.7f)
                )
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = HeliosColors.SunOrange
            )
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Library: start from a Helios prompt.
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.surfaceContainerHighest)
                    .clickable(onClick = onOpenLibrary)
                    .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, null, tint = HeliosColors.SunOrange, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Prompts", style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
            }
            Spacer(Modifier.weight(1f))
            if (onVoice != null) {
                IconButton(onClick = onVoice, enabled = !isWorking) {
                    Icon(Icons.Rounded.Mic, "Speak your request", tint = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (canSend) Brush.linearGradient(listOf(HeliosAiGradient.Amber, HeliosAiGradient.Coral))
                        else Brush.linearGradient(listOf(colors.onSurface.copy(alpha = 0.1f), colors.onSurface.copy(alpha = 0.1f)))
                    )
                    .clickable(enabled = canSend, onClick = onSend),
                contentAlignment = Alignment.Center
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = HeliosColors.SunOrange
                    )
                } else {
                    Icon(
                        Icons.Rounded.ArrowUpward, "Send",
                        tint = if (canSend) Color.White else colors.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
