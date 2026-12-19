package ai.achaialabs.helios.heliosApp.ui.promptDetail.components

import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.PromptVariant
import ai.achaialabs.helios.heliosApp.ui.promptDetail.CosmicAccent
import ai.achaialabs.helios.heliosApp.utils.rememberExternalAppLauncher
import ai.achaialabs.helios.personalai.engine.PersonalAiEngineRouter
import ai.achaialabs.helios.personalai.model.AiTool
import ai.achaialabs.helios.personalai.model.PersonalizationRequest
import ai.achaialabs.helios.personalai.ui.HeliosAiGlyph
import ai.achaialabs.helios.personalai.ui.HeliosAiGradient
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private data class SlideResult(val variant: PromptVariant, val prompt: String)

private sealed interface SetStage {
    data object Topic : SetStage
    data class Working(val done: Int) : SetStage
    data object Ready : SetStage
}

/** Tools offered for a set: the image-capable chat apps first. */
private val SetTools = listOf(AiTool.CHATGPT, AiTool.GEMINI, AiTool.COPILOT, AiTool.GROK)

/**
 * "Personalise all N slides": asks for one topic, rewrites every slide's prompt with Helios
 * Personal AI (same engine and privacy rules as single prompts), then hands them out one by
 * one: copy + open ChatGPT (or another tool), mark it done, move to the next slide.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalizeSetSheet(
    setTitle: String,
    variants: List<PromptVariant>,
    onDismiss: () -> Unit
) {
    val router = koinInject<PersonalAiEngineRouter>()
    val scope = rememberCoroutineScope()
    val launcher = rememberExternalAppLauncher()
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var topic by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf<SetStage>(SetStage.Topic) }
    var tool by remember { mutableStateOf(AiTool.CHATGPT) }
    var notice by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val results = remember { mutableStateListOf<SlideResult>() }
    val opened = remember { mutableStateListOf<Int>() }
    var next by remember { mutableIntStateOf(0) }

    fun generate() {
        val t = topic.trim()
        if (t.isEmpty()) return
        results.clear(); opened.clear(); next = 0; notice = null
        stage = SetStage.Working(0)
        job = scope.launch {
            variants.forEachIndexed { i, v ->
                val text = try {
                    router.personalize(
                        PersonalizationRequest(
                            task = "Topic: $t. This is part ${i + 1} of ${variants.size} (${v.label}) of one set; " +
                                "keep the same look as the other parts",
                            basePrompt = v.promptText,
                            baseTitle = "$setTitle · ${v.label}",
                            targetTool = tool
                        )
                    ).also { r -> if (notice == null) notice = r.notice }.prompt
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Never block the set on one slide: keep the original prompt for it.
                    notice = "One prompt couldn't be personalised, so it keeps the original."
                    v.promptText
                }
                results += SlideResult(v, text)
                stage = SetStage.Working(i + 1)
            }
            stage = SetStage.Ready
        }
    }

    fun open(index: Int) {
        val r = results.getOrNull(index) ?: return
        clipboard.setText(AnnotatedString(r.prompt))
        launcher.launch(packageId = tool.packageId, fallbackUrl = tool.webUrl, promptText = r.prompt)
        if (index !in opened) opened += index
        next = (0 until results.size).firstOrNull { it !in opened } ?: results.size
    }

    ModalBottomSheet(
        onDismissRequest = {
            job?.cancel()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeliosAiGlyph(size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Make the whole set yours", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "$setTitle · ${variants.size} prompts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            SlideStrip(variants = variants, opened = opened, highlight = if (stage == SetStage.Ready) next else -1)
            Spacer(Modifier.height(18.dp))

            AnimatedContent(targetState = stage::class, label = "setStage") { _ ->
                when (val s = stage) {
                    SetStage.Topic -> TopicStep(
                        topic = topic,
                        onTopic = { topic = it },
                        tool = tool,
                        onTool = { tool = it },
                        count = variants.size,
                        onGenerate = ::generate
                    )

                    is SetStage.Working -> Column {
                        Text(
                            "Writing ${(s.done + 1).coerceAtMost(variants.size)} of ${variants.size}…",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { s.done / variants.size.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                            color = CosmicAccent
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "About “${topic.trim()}”, using your Personal AI context.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    SetStage.Ready -> ReadyStep(
                        results = results,
                        opened = opened,
                        next = next,
                        tool = tool,
                        onTool = { tool = it },
                        notice = notice,
                        onOpen = ::open,
                        onCopy = { i -> results.getOrNull(i)?.let { clipboard.setText(AnnotatedString(it.prompt)) } },
                        onCopyAll = {
                            clipboard.setText(AnnotatedString(results.mapIndexed { i, r ->
                                "${i + 1}. ${r.variant.label}\n${r.prompt}"
                            }.joinToString("\n\n")))
                        },
                        onChangeTopic = { stage = SetStage.Topic }
                    )
                }
            }
        }
    }
}

@Composable
private fun SlideStrip(variants: List<PromptVariant>, opened: List<Int>, highlight: Int) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        variants.forEachIndexed { i, v ->
            val url = when (val m = v.media) {
                is FeedMedia.Image -> m.imageUrl
                is FeedMedia.Video -> m.thumbnailUrl
            }
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .size(width = 52.dp, height = 65.dp)
                    .clip(shape)
                    .border(2.dp, if (i == highlight) CosmicAccent else Color.Transparent, shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (url != null) {
                    AsyncImage(url, contentDescription = v.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                val done = i in opened
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (done) Color(0xFF22C55E) else Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(12.dp))
                    else Text("${i + 1}", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun TopicStep(
    topic: String,
    onTopic: (String) -> Unit,
    tool: AiTool,
    onTool: (AiTool) -> Unit,
    count: Int,
    onGenerate: () -> Unit
) {
    Column {
        Text("What topic is this for?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Helios rewrites all $count prompts for your topic and keeps the same style across the set.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = topic,
            onValueChange = { if (it.length <= 200) onTopic(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("e.g. 5 morning habits for founders") },
            shape = RoundedCornerShape(16.dp),
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Tips for my niche", "Product launch", "Behind the scenes", "Myth vs fact").forEach { idea ->
                Text(
                    idea,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onTopic(idea) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        ToolPicker(tool, onTool)
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onGenerate,
            enabled = topic.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CosmicAccent, contentColor = Color.Black)
        ) {
            Text("Make all $count mine", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ToolPicker(tool: AiTool, onTool: (AiTool) -> Unit) {
    Text("Open in", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SetTools.forEach { t ->
            FilterChip(
                selected = t == tool,
                onClick = { onTool(t) },
                label = { Text(t.title) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CosmicAccent.copy(alpha = 0.18f),
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    }
}

@Composable
private fun ReadyStep(
    results: List<SlideResult>,
    opened: List<Int>,
    next: Int,
    tool: AiTool,
    onTool: (AiTool) -> Unit,
    notice: String?,
    onOpen: (Int) -> Unit,
    onCopy: (Int) -> Unit,
    onCopyAll: () -> Unit,
    onChangeTopic: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        notice?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(10.dp)
            )
        }

        // The one-by-one flow: always one clear next action.
        val brand = Brush.linearGradient(HeliosAiGradient.colors)
        if (next < results.size) {
            val r = results[next]
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(brand)
                    .padding(16.dp)
            ) {
                Text(
                    "NEXT · ${next + 1} OF ${results.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Text(r.variant.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onOpen(next) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy & open in ${tool.title}", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Tip: paste each one into the same chat so the look stays consistent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF22C55E).copy(alpha = 0.12f))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Check, null, tint = Color(0xFF22C55E))
                Spacer(Modifier.width(10.dp))
                Text("All ${results.size} done. Your set is ready!", style = MaterialTheme.typography.bodyMedium)
            }
        }

        ToolPicker(tool, onTool)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("All prompts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = onChangeTopic) {
                Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Topic")
            }
            TextButton(onClick = onCopyAll) {
                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy all")
            }
        }

        results.forEachIndexed { i, r -> SlideCard(i, r, done = i in opened, onOpen = { onOpen(i) }, onCopy = { onCopy(i) }) }
    }
}

@Composable
private fun SlideCard(index: Int, result: SlideResult, done: Boolean, onOpen: () -> Unit, onCopy: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { expanded = !expanded }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (done) Color(0xFF22C55E) else CosmicAccent),
                contentAlignment = Alignment.Center
            ) {
                if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                else Text("${index + 1}", color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(10.dp))
            Text(
                result.variant.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = "Copy ${index + 1}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onCopy).padding(8.dp)
            )
            Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Open ${index + 1}",
                tint = CosmicAccent,
                modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onOpen).padding(8.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            result.prompt,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}
