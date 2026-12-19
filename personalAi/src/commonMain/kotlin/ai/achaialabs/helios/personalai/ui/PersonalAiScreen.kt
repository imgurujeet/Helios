package ai.achaialabs.helios.personalai.ui

import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import ai.achaialabs.helios.personalai.model.ContextCategory
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.lazy.LazyRow
import ai.achaialabs.helios.personalai.engine.GEMMA_FILE_NAME
import ai.achaialabs.helios.personalai.engine.GEMMA_DOWNLOAD_PAGE
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import ai.achaialabs.helios.personalai.engine.OnDeviceModelStatus
import ai.achaialabs.helios.personalai.library.LibraryPrompt
import ai.achaialabs.helios.personalai.model.AiEngineMode
import ai.achaialabs.helios.personalai.model.AiTool
import ai.achaialabs.helios.personalai.model.EngineKind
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/**
 * Helios Personal AI as a chat: describe what you want (or start from a
 * library prompt) and Helios answers with a prompt personalised to you.
 *
 * @param seedTitle / seedPrompt / seedImageUrl  set when opened from a library prompt.
 * @param onOpenInTool         host app launches the AI app with the text.
 * @param onOpenLibraryPrompt  opens a premium library prompt in the app (unlock flow).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalAiScreen(
    onBack: () -> Unit,
    onOpenMyContext: () -> Unit,
    onOpenInTool: (AiTool, String) -> Unit,
    seedTitle: String? = null,
    seedPrompt: String? = null,
    seedImageUrl: String? = null,
    onOpenLibraryPrompt: (promptId: String) -> Unit = {},
    /** Host-provided ad shown under the latest reply (free users only; null = no ads). */
    replyAd: (@Composable () -> Unit)? = null,
    /** Called once for each finished reply, so the host can pace a video ad. */
    onReplyReady: () -> Unit = {},
    viewModel: PersonalAiViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val items by viewModel.contextItems.collectAsStateWithLifecycle()
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }
    var showEngine by remember { mutableStateOf(false) }
    var autoDownload by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val speaker = rememberSpeaker()
    val keyboard = LocalSoftwareKeyboardController.current
    val autoSpeak by viewModel.autoSpeak.collectAsState()
    val startVoice = rememberVoiceInput { heard ->
        val current = viewModel.state.value.input
        viewModel.onInputChange(if (current.isBlank()) heard else "$current $heard")
    }
    // Read each new reply aloud when the user chose that.
    var lastSpoken by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(state.messages, autoSpeak) {
        if (!autoSpeak || !speaker.available) return@LaunchedEffect
        val last = state.messages.lastOrNull() ?: return@LaunchedEffect
        if (last.id == lastSpoken) return@LaunchedEffect
        val text = spokenText(last) ?: return@LaunchedEffect
        lastSpoken = last.id
        speaker.speak(last.id, text)
    }
    DisposableEffect(Unit) { onDispose { speaker.stop() } }
    // Tell the host about each finished reply (it paces video ads for free users).
    var lastReported by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(state.messages) {
        val reply = state.messages.lastOrNull() as? ReplyTurn ?: return@LaunchedEffect
        if (reply.working || reply.result == null || reply.id == lastReported) return@LaunchedEffect
        lastReported = reply.id
        onReplyReady()
    }
    val pickModelFile = rememberModelFilePicker { viewModel.importModel(it) }

    // Premium prompts open in the library (its unlock flow); free ones are used right here.
    val pickLibrary: (LibraryPrompt) -> Unit = { p ->
        if (p.isPremium) onOpenLibraryPrompt(p.id) else viewModel.useLibraryPrompt(p)
    }

    LaunchedEffect(seedTitle, seedPrompt) { viewModel.seed(seedTitle, seedPrompt, seedImageUrl) }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }
    // Keep the newest message in view, like a chat.
    val lastKey = state.messages.lastOrNull()?.let { it.id to (it as? ReplyTurn)?.working }
    LaunchedEffect(state.messages.size, lastKey) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.size - 1)
    }

    val usable = items.filter { it.isUsable && it.category !in settingsState.settings.disabledCategories }
    val pendingCount = items.count { it.pendingReview }
    val mode = settingsState.settings.engineMode

    fun copy(text: String) {
        clipboard.setText(AnnotatedString(text))
        viewModel.showMessage("Prompt copied")
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                title = {
                    EnginePickerButton(
                        mode = mode,
                        offlineEngine = state.offlineEngine,
                        modelName = settingsState.model.info?.name,
                        onClick = { showEngine = true }
                    )
                },
                actions = {
                    // One clean action. My Context and settings live in the engine sheet and on the home screen.
                    if (state.messages.isNotEmpty()) NewChatButton(onClick = { speaker.stop(); viewModel.newChat() })
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp)
            ) {
                ChatComposer(
                    input = state.input,
                    onInputChange = viewModel::onInputChange,
                    pendingBase = state.pendingBase,
                    onRemoveBase = viewModel::clearPendingBase,
                    isWorking = state.isWorking,
                    hasConversation = state.messages.isNotEmpty(),
                    onOpenLibrary = { showLibrary = true },
                    onSend = { speaker.stop(); keyboard?.hide(); viewModel.send() },
                    onVoice = startVoice,
                    modifier = Modifier.wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 760.dp)
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        if (state.messages.isEmpty()) {
            EmptyChat(
                firstName = usable.firstOrNull { it.category == ContextCategory.PERSONAL && it.label.contains("name", ignoreCase = true) }
                    ?.value?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() },
                usableCount = usable.size,
                pendingCount = pendingCount,
                mode = mode,
                model = settingsState.model,
                library = state.librarySuggestions,
                ideas = state.ideas,
                noLibraryMatch = state.noLibraryMatch,
                typing = state.input.isNotBlank(),
                onIdea = { card ->
                    val p = card.prompt
                    // Premium prompts stay premium: they open in the library's unlock flow.
                    if (p != null && p.isPremium) onOpenLibraryPrompt(p.id) else viewModel.startIdea(card)
                },
                onOpenModel = { showEngine = true },
                onDownloadModel = { autoDownload = true; showEngine = true },
                onManageContext = onOpenMyContext,
                onPickLibrary = pickLibrary,
                onSearchLibrary = { showLibrary = true },
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(state.messages, key = { it.id }) { turn ->
                    when (turn) {
                        is UserTurn -> UserBubble(turn)
                        is AssistantText -> AssistantTextBubble(
                            turn,
                            speaking = speaker.speakingId == turn.id,
                            onSpeak = if (speaker.available) ({ toggleSpeak(speaker, turn) }) else null
                        )
                        is CustomizeTurn -> CustomizeCard(turn) { values, remember ->
                            viewModel.submitCustomize(turn.id, values, remember)
                        }
                        is ReplyTurn -> ReplyBubble(
                            turn = turn,
                            onCopy = ::copy,
                            onEdit = { viewModel.startEditing(turn.id) },
                            onEditChange = { viewModel.onEditChange(turn.id, it) },
                            onSaveEdit = { viewModel.saveEdit(turn.id) },
                            onCancelEdit = { viewModel.cancelEdit(turn.id) },
                            onRegenerate = { viewModel.regenerate(turn.id) },
                            onOpenInTool = { tool, text ->
                                // Copy too: some apps open without accepting shared text.
                                clipboard.setText(AnnotatedString(text))
                                onOpenInTool(tool, text)
                            },
                            canRegenerate = !state.isWorking,
                            // Gemma is optional and slow: offered on demand when it's installed.
                            onPolish = if (state.offlineEngine == EngineKind.ON_DEVICE_MODEL &&
                                turn.result?.engine != EngineKind.ON_DEVICE_MODEL &&
                                mode == AiEngineMode.OFFLINE
                            ) ({ viewModel.polish(turn.id) }) else null,
                            speaking = speaker.speakingId == turn.id,
                            onSpeak = if (speaker.available) ({ toggleSpeak(speaker, turn) }) else null
                        )
                        is ErrorTurn -> ErrorBubble(turn) { viewModel.retry(turn.id) }
                    }
                }
                // One quiet ad at the end of the chat, only once a reply is ready.
                val last = state.messages.lastOrNull()
                if (replyAd != null && last is ReplyTurn && !last.working && last.result != null) {
                    item(key = "reply-ad") {
                        Box(Modifier.padding(start = 40.dp).fillMaxWidth()) { replyAd() }
                    }
                }
            }
        }
    }

    if (state.showOnlineConsent) {
        OnlineConsentDialog(onAccept = viewModel::acceptOnlineConsent, onDismiss = viewModel::dismissOnlineConsent)
    }

    if (showEngine) {
        EngineSheet(
            autoDownload = autoDownload,
            onAutoDownloadHandled = { autoDownload = false },
            mode = mode,
            model = settingsState.model,
            onSelect = {
                viewModel.selectEngine(it)
                if (it == AiEngineMode.ONLINE) showEngine = false
            },
            onDownload = viewModel::downloadModel,
            onCheck = viewModel::checkModel,
            onImport = pickModelFile,
            onDelete = { viewModel.deleteModel() },
            autoSpeak = autoSpeak,
            canSpeak = speaker.available,
            onAutoSpeak = viewModel::setAutoSpeak,
            onOpenMyContext = { showEngine = false; onOpenMyContext() },
            onOpenSettings = { showEngine = false; showSettings = true },
            onDismiss = { showEngine = false }
        )
    }

    if (showLibrary) {
        LibrarySearchSheet(
            query = state.libraryQuery,
            results = state.libraryResults,
            searching = state.librarySearching,
            onQueryChange = viewModel::searchLibrary,
            onPick = {
                showLibrary = false
                pickLibrary(it)
            },
            onDismiss = { showLibrary = false }
        )
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            PersonalAiSettingsContent(
                state = settingsState,
                onEngineMode = viewModel::selectEngine,
                onAutoUpdate = viewModel::setAutoUpdate,
                onCloudBackup = viewModel::setCloudBackup,
                onCategoryUsed = viewModel::setCategoryUsed,
                onDownloadModel = viewModel::downloadModel,
                onDeleteModel = { viewModel.deleteModel() },
                onOpenMyContext = {
                    showSettings = false
                    onOpenMyContext()
                }
            )
        }
    }
}

/** What to read aloud for a chat item (null = nothing to read). */
private fun spokenText(item: ChatItem): String? = when (item) {
    is AssistantText -> item.text
    is ReplyTurn -> item.result?.takeIf { !item.working && !item.polishing }?.let { "${it.explanation} Here's your prompt. ${it.prompt}" }
    else -> null
}

private fun toggleSpeak(speaker: Speaker, item: ChatItem) {
    if (speaker.speakingId == item.id) speaker.stop()
    else spokenText(item)?.let { speaker.speak(item.id, it) }
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = HeliosColors.SunOrange, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/** New chat: a round button with a gradient "compose" mark (square + pen), like modern chat apps. */
@Composable
private fun NewChatButton(onClick: () -> Unit) {
    Box(
        Modifier
            .padding(end = 10.dp)
            .size(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .border(
                1.dp,
                Brush.linearGradient(listOf(HeliosAiGradient.Amber, HeliosAiGradient.Coral, HeliosAiGradient.Violet)),
                CircleShape
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = "New chat" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(20.dp)) {
            val w = size.width
            val h = size.height
            val brush = Brush.linearGradient(
                listOf(HeliosAiGradient.Amber, HeliosAiGradient.Coral, HeliosAiGradient.Violet),
                start = Offset.Zero, end = Offset(w, h)
            )
            val stroke = w * 0.1f
            // Rounded square, open at the top right where the pen sits.
            val frame = Path().apply {
                moveTo(w * 0.48f, h * 0.12f)
                lineTo(w * 0.27f, h * 0.12f)
                quadraticTo(w * 0.1f, h * 0.12f, w * 0.1f, h * 0.29f)
                lineTo(w * 0.1f, h * 0.73f)
                quadraticTo(w * 0.1f, h * 0.9f, w * 0.27f, h * 0.9f)
                lineTo(w * 0.71f, h * 0.9f)
                quadraticTo(w * 0.88f, h * 0.9f, w * 0.88f, h * 0.73f)
                lineTo(w * 0.88f, h * 0.52f)
            }
            drawPath(frame, brush, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            // Pen.
            drawLine(brush, Offset(w * 0.4f, h * 0.6f), Offset(w * 0.88f, h * 0.12f), strokeWidth = stroke * 1.35f, cap = StrokeCap.Round)
        }
    }
}

// ---------------------------------------------------------------------------
// Top bar engine picker (like a chat app's model picker)
// ---------------------------------------------------------------------------

@Composable
private fun EnginePickerButton(mode: AiEngineMode, offlineEngine: EngineKind, modelName: String?, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Personal AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    mode == AiEngineMode.ONLINE -> "Online · Gemini"
                    else -> "Offline · private"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.Rounded.KeyboardArrowDown, "Choose engine", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EngineSheet(
    autoDownload: Boolean,
    onAutoDownloadHandled: () -> Unit,
    mode: AiEngineMode,
    model: ModelUiState,
    onSelect: (AiEngineMode) -> Unit,
    onDownload: () -> Unit,
    onCheck: () -> Unit,
    onImport: () -> Unit,
    onDelete: () -> Unit,
    autoSpeak: Boolean,
    canSpeak: Boolean,
    onAutoSpeak: (Boolean) -> Unit,
    onOpenMyContext: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmDownload by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    // Not hosted on our server yet: download from Hugging Face, then import.
    var confirmExternal by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val startDownload = {
        if (model.status == OnDeviceModelStatus.DOWNLOADABLE) confirmDownload = true else confirmExternal = true
    }
    LaunchedEffect(autoDownload) {
        if (autoDownload) {
            onAutoDownloadHandled()
            if (!model.installed && !model.downloading) startDownload()
        }
    }
    val name = model.info?.name ?: "Offline AI model"
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            Text("Choose how Helios thinks", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))

            EngineOptionCard(
                selected = mode == AiEngineMode.OFFLINE,
                icon = Icons.Rounded.Lock,
                title = "Offline · private",
                subtitle = "Runs on your phone. Your details never leave it.",
                onClick = { onSelect(AiEngineMode.OFFLINE) }
            ) {
                Spacer(Modifier.height(12.dp))
                OfflineModelPanel(
                    model = model,
                    onDownload = startDownload,
                    onImport = onImport,
                    onCheck = onCheck,
                    onClear = { confirmClear = true }
                )
            }

            Spacer(Modifier.height(10.dp))
            EngineOptionCard(
                selected = mode == AiEngineMode.ONLINE,
                icon = Icons.Rounded.CloudQueue,
                title = "Online · smarter",
                subtitle = "Uses Google Gemini through Helios. Sends your request and only the details it needs.",
                onClick = { onSelect(AiEngineMode.ONLINE) }
            )

            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                if (canSpeak) {
                    SheetRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Read replies aloud",
                        subtitle = "Helios speaks each answer. Uses your phone's voice, offline.",
                        onClick = { onAutoSpeak(!autoSpeak) }
                    ) { Switch(checked = autoSpeak, onCheckedChange = onAutoSpeak, colors = SwitchDefaults.colors(checkedTrackColor = HeliosColors.SunOrange)) }
                }
                SheetRow(Icons.Rounded.Person, "My Context", "What Helios knows about you", onOpenMyContext) {
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SheetRow(Icons.Rounded.Tune, "Personal AI settings", "Sources, backup and privacy", onOpenSettings) {
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear offline model?") },
            text = {
                Text(
                    "This removes $name from your phone" +
                        (if (model.storageMb > 0) " and frees about ${model.storageMb} MB" else "") +
                        ". Offline mode keeps working with Helios' built-in engine, and you can add the model again any time."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onDelete() }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (confirmExternal) {
        AlertDialog(
            onDismissRequest = { confirmExternal = false },
            title = { Text("Download $name") },
            text = {
                Text(
                    "The model (about 584 MB) downloads from Hugging Face in your browser.\n\n" +
                        "1. Log in (free account) and accept Google's Gemma terms.\n" +
                        "2. Open Files and versions, then download $GEMMA_FILE_NAME.\n" +
                        "3. Come back here and tap Import file to add it."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmExternal = false
                    runCatching { uriHandler.openUri(GEMMA_DOWNLOAD_PAGE) }
                }) { Text("Open download", color = HeliosColors.Accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExternal = false }) {
                    Text("Not now", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (confirmDownload) {
        AlertDialog(
            onDismissRequest = { confirmDownload = false },
            title = { Text("Download $name?") },
            text = {
                Text(
                    "A one-time download" + (model.info?.sizeMb?.let { " of about $it MB" } ?: "") +
                        ". Wi-Fi is recommended. It stays on your phone and works without internet."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDownload = false; onDownload() }) {
                    Text("Download", color = HeliosColors.Accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDownload = false }) {
                    Text("Not now", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun EngineOptionCard(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    extra: @Composable () -> Unit = {}
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (selected) 0.7f else 0.35f))
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) HeliosColors.SunOrange else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (selected) HeliosColors.SunOrange else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Icon(Icons.Rounded.CheckCircle, "Selected", tint = HeliosColors.SunOrange)
        }
        // Extra content (like the offline model panel) stays visible either way,
        // so the model can be downloaded, imported or cleared from Online too.
        extra()
    }
}

// ---------------------------------------------------------------------------
// Empty chat: greeting, suggestions, library
// ---------------------------------------------------------------------------

@Composable
private fun EmptyChat(
    firstName: String?,
    usableCount: Int,
    pendingCount: Int,
    mode: AiEngineMode,
    model: ModelUiState,
    library: List<LibraryPrompt>,
    ideas: List<IdeaCardModel>,
    noLibraryMatch: Boolean,
    typing: Boolean,
    onIdea: (IdeaCardModel) -> Unit,
    onOpenModel: () -> Unit,
    onDownloadModel: () -> Unit,
    onManageContext: () -> Unit,
    onPickLibrary: (LibraryPrompt) -> Unit,
    onSearchLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxSize()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = 760.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(28.dp))
        Column(Modifier.padding(horizontal = 24.dp)) {
            HeliosAiGlyph(size = 44.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                if (firstName != null) "Hey $firstName," else "Hey there,",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                buildAnnotatedString {
                    append("what are we ")
                    withStyle(SpanStyle(brush = Brush.linearGradient(listOf(HeliosAiGradient.Amber, HeliosAiGradient.Coral, HeliosAiGradient.Violet)))) {
                        append("creating")
                    }
                    append(" today?")
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!typing) {
            Spacer(Modifier.height(28.dp))
            Text(
                "Ideas for you",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(ideas, key = { it.idea.key }) { card -> IdeaCard(card) { onIdea(card) } }
            }
            Spacer(Modifier.height(24.dp))
            StatusStrip(
                mode = mode,
                model = model,
                usableCount = usableCount,
                pendingCount = pendingCount,
                onOpenModel = onOpenModel,
                onDownloadModel = onDownloadModel,
                onManageContext = onManageContext,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }

        if (typing && noLibraryMatch) {
            Spacer(Modifier.height(24.dp))
            Text(
                "No library prompt matches this yet. Send it and Helios will write one for you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (library.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            LibrarySection(
                title = if (typing) "Matching prompts in Helios" else "Start from a Helios prompt",
                prompts = library,
                onPick = onPickLibrary,
                onSearchAll = onSearchLibrary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun IdeaCard(card: IdeaCardModel, onClick: () -> Unit) {
    val idea = card.idea
    val tint = Color(idea.tint)
    val shape = RoundedCornerShape(24.dp)
    val prompt = card.prompt
    Box(
        Modifier
            .width(if (prompt != null) 172.dp else 156.dp)
            .height(208.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.08f))))
            .border(1.dp, tint.copy(alpha = 0.28f), shape)
            .clickable(onClick = onClick)
    ) {
        if (prompt?.imageUrl != null) {
            // A real Helios prompt behind the idea: show what you'll get.
            AsyncImage(
                model = prompt.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.05f),
                        0.45f to Color.Black.copy(alpha = 0.15f),
                        1f to Color.Black.copy(alpha = 0.85f)
                    )
                )
            )
        }
        Column(Modifier.matchParentSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (prompt != null) Color.Black.copy(alpha = 0.35f) else tint.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) { Text(idea.emoji, fontSize = 18.sp) }
                Spacer(Modifier.weight(1f))
                if (prompt?.isPremium == true) {
                    Text(
                        "PRO",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(HeliosAiGradient.Amber)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                idea.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (prompt != null) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (prompt != null) "Tap to make it yours" else "Tap to start",
                style = MaterialTheme.typography.labelSmall,
                color = if (prompt != null) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Small shared pieces
// ---------------------------------------------------------------------------

@Composable
internal fun SmallTag(text: String, highlighted: Boolean = false) {
    Text(
        text = text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontSize = 12.sp,
        fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
        color = if (highlighted) HeliosColors.Accent else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .widthIn(max = 240.dp)
            .clip(RoundedCornerShape(50))
            .background(
                if (highlighted) HeliosColors.SunOrange.copy(alpha = 0.12f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun OnlineConsentDialog(onAccept: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.CloudQueue, null, tint = HeliosColors.Accent) },
        title = { Text("Use Helios online?") },
        text = {
            Text(
                "Online mode sends your request, and only the details Helios picks for it, securely to " +
                    "Helios servers, where Google Gemini creates a smarter prompt. Nothing is kept on our servers " +
                    "after your prompt is ready.\n\nOffline mode never sends your personal information anywhere. " +
                    "You can switch back at any time."
            )
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White)
            ) { Text("Use online") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay offline", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
